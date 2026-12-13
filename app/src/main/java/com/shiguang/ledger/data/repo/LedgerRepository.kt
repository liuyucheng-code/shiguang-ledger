package com.shiguang.ledger.data.repo

import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.AccountType
import com.shiguang.ledger.data.AppDatabase
import com.shiguang.ledger.data.RecordSource
import com.shiguang.ledger.data.RecordType
import com.shiguang.ledger.data.SeedData
import com.shiguang.ledger.data.dao.AccountStat
import com.shiguang.ledger.data.dao.CategoryRank
import com.shiguang.ledger.data.dao.CategoryStat
import com.shiguang.ledger.data.dao.DayTotal
import com.shiguang.ledger.data.dao.RangeSummary
import com.shiguang.ledger.data.dao.RecordItem
import com.shiguang.ledger.data.entity.AccountEntity
import com.shiguang.ledger.data.entity.CategoryEntity
import com.shiguang.ledger.data.entity.RecordEntity
import com.shiguang.ledger.data.io.BackupAccount
import com.shiguang.ledger.data.io.BackupCategory
import com.shiguang.ledger.data.io.BackupRecord
import com.shiguang.ledger.data.io.LedgerBackup
import com.shiguang.ledger.data.io.LedgerBackupCodec
import com.shiguang.ledger.data.io.LedgerCsv
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** 一次导入的结果，给界面报账用 */
data class ImportReport(
    /** 真正写进库的账单数 */
    val recordsAdded: Int = 0,
    /** 库里已经有同一笔，跳过 */
    val duplicates: Int = 0,
    /** 文件里读不出日期/金额的行 */
    val failed: Int = 0,
    /** 顺带新建的账户 / 分类 */
    val accountsAdded: Int = 0,
    val categoriesAdded: Int = 0
)

class LedgerRepository(private val db: AppDatabase) {

    private val recordDao = db.recordDao()
    private val categoryDao = db.categoryDao()
    private val accountDao = db.accountDao()

    // ---------- 观察 ----------

    fun observeCategories(): Flow<List<CategoryEntity>> = categoryDao.observeAll()

    fun observeCategories(type: Int): Flow<List<CategoryEntity>> = categoryDao.observeByType(type)

    fun observeAccounts(): Flow<List<AccountEntity>> = accountDao.observeAll()

    fun observeAccountStats(): Flow<List<AccountStat>> = accountDao.observeStats()

    fun observeCategoryStats(type: Int): Flow<List<CategoryStat>> = categoryDao.observeStats(type)

    fun observeRecent(limit: Int = 30): Flow<List<RecordItem>> = recordDao.observeRecent(limit)

    fun observeBetween(from: Long, to: Long): Flow<List<RecordItem>> =
        recordDao.observeBetween(from, to)

    fun observeSummary(from: Long, to: Long): Flow<RangeSummary> =
        recordDao.observeSummary(from, to)

    fun observeExpenseSum(from: Long, to: Long): Flow<Long> =
        recordDao.observeExpenseSum(from, to)

    fun observeExpenseByCategory(from: Long, to: Long): Flow<List<CategoryRank>> =
        recordDao.observeExpenseByCategory(from, to)

    fun observeDailyExpense(from: Long, to: Long): Flow<List<DayTotal>> =
        recordDao.observeDailyExpense(from, to)

    fun observeTotalCount(): Flow<Int> = recordDao.observeTotalCount()

    fun observeDistinctDays(): Flow<List<String>> = recordDao.observeDistinctDays()

    // ---------- 写入 ----------

    /**
     * 记一笔。返回新记录的 id。
     * 金额传正数，方向由 type 决定。
     */
    suspend fun addRecord(
        amountCents: Long,
        type: Int,
        categoryId: Long,
        accountId: Long,
        note: String = "",
        occurredAt: Long = System.currentTimeMillis(),
        source: Int = RecordSource.MANUAL,
        merchant: String? = null,
        externalId: String? = null
    ): Long {
        require(amountCents > 0) { "金额必须大于 0" }
        require(occurredAt > 0) { "发生时间不合法" }
        require(type == RecordType.EXPENSE || type == RecordType.INCOME || type == RecordType.TRANSFER)
        return recordDao.insert(
            RecordEntity(
                amountCents = amountCents,
                type = type,
                categoryId = categoryId,
                accountId = accountId,
                note = note.trim(),
                occurredAt = occurredAt,
                source = source,
                merchant = merchant,
                externalId = externalId
            )
        )
    }

    suspend fun updateRecord(record: RecordEntity) = recordDao.update(record)

    suspend fun deleteRecord(id: Long) = recordDao.deleteById(id)

    suspend fun findRecord(id: Long): RecordEntity? = recordDao.findById(id)

    /** 撤消最近一笔，返回被删掉的那条，便于提示「已撤消」 */
    suspend fun undoLatest(): RecordItem? {
        val latest = recordDao.observeRecent(1).first().firstOrNull() ?: return null
        recordDao.deleteById(latest.id)
        return latest
    }

    // ---------- 账户 ----------

    /**
     * 新增（id = 0）或修改账户。
     * 名字不允许和别的在用账户重复——导入、统计、识别都靠名字对齐，重名会乱。
     */
    suspend fun saveAccount(
        id: Long,
        name: String,
        emoji: String,
        type: Int,
        initialCents: Long
    ): Long {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "账户名不能为空" }
        require(clean.length <= 12) { "账户名最多 12 个字" }
        val dup = accountDao.all().firstOrNull { it.id != id && !it.archived && it.name == clean }
        require(dup == null) { "已经有同名账户「$clean」了" }

        if (id == 0L) {
            val order = (accountDao.maxSortOrder() ?: -1) + 1
            val newId = accountDao.insert(
                AccountEntity(
                    name = clean,
                    emoji = emoji.ifBlank { "💳" },
                    type = type,
                    initialCents = initialCents,
                    sortOrder = order
                )
            )
            require(newId > 0) { "保存失败，换个名字再试" }
            return newId
        }

        val old = accountDao.findById(id) ?: throw IllegalStateException("账户已不存在")
        accountDao.update(
            old.copy(
                name = clean,
                emoji = emoji.ifBlank { old.emoji },
                type = type,
                initialCents = initialCents
            )
        )
        return id
    }

    /** 归档账户：历史账单还查得到名字，只是不再出现在记账页 */
    suspend fun deleteAccount(id: Long) {
        require(accountDao.activeCount() > 1) { "至少得留一个支付方式，不然记不了账" }
        accountDao.archive(id)
    }

    // ---------- 分类 ----------

    suspend fun saveCategory(id: Long, name: String, emoji: String, type: Int): Long {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "分类名不能为空" }
        require(clean.length <= 8) { "分类名最多 8 个字" }

        val existing = categoryDao.findByName(clean, type)

        if (id == 0L) {
            if (existing != null && !existing.archived) {
                throw IllegalArgumentException("「$clean」已经存在了")
            }
            // 之前删过同名分类：复活它，不新建。省得撞 (name, type) 唯一索引
            if (existing != null) {
                categoryDao.update(
                    existing.copy(emoji = emoji.ifBlank { existing.emoji }, archived = false)
                )
                return existing.id
            }
            val order = (categoryDao.maxSortOrder(type) ?: -1) + 1
            val newId = categoryDao.insert(
                CategoryEntity(
                    name = clean,
                    emoji = emoji.ifBlank { "🏷️" },
                    type = type,
                    sortOrder = order
                )
            )
            require(newId > 0) { "保存失败，换个名字再试" }
            return newId
        }

        val old = categoryDao.findById(id) ?: throw IllegalStateException("分类已不存在")
        if (existing != null && existing.id != id) {
            throw IllegalArgumentException("「$clean」已经存在了")
        }
        categoryDao.update(old.copy(name = clean, emoji = emoji.ifBlank { old.emoji }))
        return id
    }

    suspend fun deleteCategory(id: Long) {
        val old = categoryDao.findById(id) ?: return
        require(categoryDao.activeCount(old.type) > 1) {
            "这一类至少留一个分类，不然记不了账"
        }
        categoryDao.archive(id)
    }

    // ---------- 首次播种 / 升级补种 ----------

    suspend fun seedIfEmpty() {
        if (categoryDao.count() == 0) {
            categoryDao.insertAll(SeedData.categories())
        }
        if (accountDao.count() == 0) {
            accountDao.insertAll(SeedData.accountEntities())
        }
    }

    /**
     * 老库补上 M1.8 的默认分类。
     * 只加「名字+类型都还没出现过」的，原有分类一个字段都不动；
     * 补过的名字即使以后被用户删掉，也不会再回来（调用方只跑一次）。
     */
    suspend fun addExtraDefaultCategories(): Int {
        var added = 0
        SeedData.extraExpenseCategories.forEach { (name, emoji) ->
            if (categoryDao.findByName(name, RecordType.EXPENSE) == null) {
                val order = (categoryDao.maxSortOrder(RecordType.EXPENSE) ?: -1) + 1
                val id = categoryDao.insert(
                    CategoryEntity(
                        name = name,
                        emoji = emoji,
                        type = RecordType.EXPENSE,
                        sortOrder = order
                    )
                )
                if (id > 0) added++
            }
        }
        SeedData.extraIncomeCategories.forEach { (name, emoji) ->
            if (categoryDao.findByName(name, RecordType.INCOME) == null) {
                val order = (categoryDao.maxSortOrder(RecordType.INCOME) ?: -1) + 1
                val id = categoryDao.insert(
                    CategoryEntity(
                        name = name,
                        emoji = emoji,
                        type = RecordType.INCOME,
                        sortOrder = order
                    )
                )
                if (id > 0) added++
            }
        }
        return added
    }

    suspend fun defaultAccountId(): Long =
        accountDao.firstAccount()?.id ?: run {
            accountDao.insertAll(SeedData.accountEntities())
            accountDao.firstAccount()?.id ?: 0L
        }

    suspend fun defaultCategoryId(type: Int): Long =
        categoryDao.observeByType(type).first().firstOrNull()?.id ?: 0L

    // ---------- 导出 ----------

    suspend fun recordCount(): Int = recordDao.count()

    suspend fun exportCsv(): String = LedgerCsv.encode(recordDao.allForExport())

    /** 完整备份：账户初始余额 + 分类图标 + 全部账单 */
    suspend fun exportBackupJson(): String = LedgerBackupCodec.encode(exportBackup())

    suspend fun exportBackup(): LedgerBackup {
        val accounts = accountDao.all()
            .filter { !it.archived }
            .map { BackupAccount(it.name, it.emoji, it.type, it.initialCents) }
        val categories = categoryDao.all()
            .filter { !it.archived }
            .map { BackupCategory(it.name, it.emoji, it.type) }
        val records = recordDao.allForExport().map { row ->
            BackupRecord(
                occurredAt = row.occurredAt,
                type = row.type,
                amountCents = row.amountCents,
                note = row.note,
                merchant = row.merchant,
                source = row.source,
                categoryName = row.categoryName,
                accountName = row.accountName
            )
        }
        return LedgerBackup(
            accounts = accounts,
            categories = categories,
            records = records,
            exportedAt = System.currentTimeMillis()
        )
    }

    // ---------- 导入 ----------

    suspend fun importBackupJson(text: String): ImportReport =
        importBackup(LedgerBackupCodec.decode(text))

    suspend fun importCsvText(text: String): ImportReport {
        val parsed = LedgerCsv.decode(text)
        val report = importBackup(LedgerBackup(records = parsed.records))
        return report.copy(failed = report.failed + parsed.skipped)
    }

    /**
     * 合并导入。
     *
     * 账户和分类按名字对齐（没有的新建、归档了的复活），账单按
     * 「发生时间+金额+分类+账户+备注+商户」算指纹去重：同一个文件导两次，
     * 第二次全是「重复跳过」。所以这个操作天然幂等，不会把账翻倍。
     */
    suspend fun importBackup(backup: LedgerBackup): ImportReport {
        if (backup.records.isEmpty() && backup.accounts.isEmpty() && backup.categories.isEmpty()) {
            throw IllegalArgumentException("文件里没有可导入的数据")
        }

        var accountsAdded = 0
        var categoriesAdded = 0

        val accountIds = HashMap<String, Long>()
        val categoryIds = HashMap<String, Long>()
        val existingAccounts = accountDao.all().associateBy { it.name.trim() }.toMutableMap()
        val existingCategories = categoryDao.all()
            .associateBy { it.name.trim() + "|" + it.type }
            .toMutableMap()

        suspend fun ensureAccount(
            rawName: String,
            emoji: String,
            type: Int,
            initialCents: Long
        ): Long {
            val name = rawName.trim().ifBlank { "默认" }
            accountIds[name]?.let { return it }

            val hit = existingAccounts[name]
            val id = if (hit != null) {
                if (hit.archived) accountDao.restore(hit.id)
                hit.id
            } else {
                val order = (accountDao.maxSortOrder() ?: -1) + 1
                val newId = accountDao.insert(
                    AccountEntity(
                        name = name,
                        emoji = emoji.ifBlank { "💳" },
                        type = if (type in 0..3) type else AccountType.DEBIT,
                        initialCents = initialCents,
                        sortOrder = order
                    )
                )
                if (newId > 0) {
                    accountsAdded++
                    existingAccounts[name] = AccountEntity(id = newId, name = name, emoji = emoji)
                }
                newId
            }
            accountIds[name] = id
            return id
        }

        suspend fun ensureCategory(rawName: String, emoji: String, type: Int): Long {
            val bucket = if (type == RecordType.INCOME) RecordType.INCOME else RecordType.EXPENSE
            val name = rawName.trim().ifBlank { "未分类" }
            val key = "$name|$bucket"
            categoryIds[key]?.let { return it }

            val hit = existingCategories[key]
            val id = if (hit != null) {
                if (hit.archived) categoryDao.restore(hit.id)
                hit.id
            } else {
                val order = (categoryDao.maxSortOrder(bucket) ?: -1) + 1
                val newId = categoryDao.insert(
                    CategoryEntity(
                        name = name,
                        emoji = emoji.ifBlank { "🏷️" },
                        type = bucket,
                        sortOrder = order
                    )
                )
                if (newId > 0) {
                    categoriesAdded++
                    existingCategories[key] = CategoryEntity(id = newId, name = name, emoji = emoji, type = bucket)
                }
                newId
            }
            categoryIds[key] = id
            return id
        }

        backup.accounts.forEach { ensureAccount(it.name, it.emoji, it.type, it.initialCents) }
        backup.categories.forEach { ensureCategory(it.name, it.emoji, it.type) }

        val seen = HashSet<String>(recordDao.count() * 2)
        recordDao.all().forEach {
            seen.add(
                fingerprint(
                    it.occurredAt, it.type, it.amountCents,
                    it.categoryId, it.accountId, it.note, it.merchant
                )
            )
        }

        var added = 0
        var dup = 0
        var failed = 0
        val pending = ArrayList<RecordEntity>(backup.records.size)

        backup.records.forEach { r ->
            if (r.occurredAt <= 0L || r.amountCents <= 0L) {
                failed++
                return@forEach
            }
            val catType = if (r.type == RecordType.INCOME) RecordType.INCOME else RecordType.EXPENSE
            val categoryId = ensureCategory(r.categoryName, "🏷️", catType)
            val accountId = ensureAccount(r.accountName, "💳", AccountType.DEBIT, 0L)

            val fp = fingerprint(
                r.occurredAt, r.type, r.amountCents,
                categoryId, accountId, r.note, r.merchant
            )
            if (!seen.add(fp)) {
                dup++
                return@forEach
            }

            pending.add(
                RecordEntity(
                    amountCents = r.amountCents,
                    type = r.type,
                    categoryId = categoryId,
                    accountId = accountId,
                    note = r.note.trim(),
                    occurredAt = r.occurredAt,
                    source = r.source,
                    merchant = r.merchant?.trim()?.takeIf { it.isNotEmpty() },
                    // 导入的记录不带 externalId，避免和自动记账的去重键打架
                    externalId = null
                )
            )
            added++
        }

        if (pending.isNotEmpty()) recordDao.insertAll(pending)

        return ImportReport(
            recordsAdded = added,
            duplicates = dup,
            failed = failed,
            accountsAdded = accountsAdded,
            categoriesAdded = categoriesAdded
        )
    }

    /**
     * 判重指纹。
     *
     * 时间只精确到「秒」：CSV 那一列是给人看的 "13:10:35"，毫秒必然丢，
     * 若按毫秒比，把自己导出的 CSV 再导回来就会多出一笔。同一秒、同金额、
     * 同分类、同账户、同备注的账在个人账本里几乎不可能出现两次，按秒比足够。
     */
    private fun fingerprint(
        occurredAt: Long,
        type: Int,
        amountCents: Long,
        categoryId: Long,
        accountId: Long,
        note: String,
        merchant: String?
    ): String = "${occurredAt / 1000}|$type|$amountCents|$categoryId|$accountId|${note.trim()}|${merchant?.trim().orEmpty()}"

    /** 本月时间窗，UI 每次进首页重算，跨零点能自动翻页 */
    fun currentMonthRange(now: Long = System.currentTimeMillis()): LongRange {
        val from = ATime.startOfMonth(now)
        val to = ATime.endOfMonthExclusive(now)
        return from until to
    }

    /** 供导出文件命名用 */
    fun exportFileStamp(now: Long = System.currentTimeMillis()): String =
        ATime.localDate(now).toString()
}
