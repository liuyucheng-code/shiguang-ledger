package com.shiguang.ledger.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.shiguang.ledger.data.entity.RecordEntity
import kotlinx.coroutines.flow.Flow

/** 列表展示用的联表结果，避免 UI 层再查一遍分类和账户 */
data class RecordItem(
    val id: Long,
    val amountCents: Long,
    val type: Int,
    val note: String,
    val occurredAt: Long,
    val source: Int,
    val merchant: String?,
    val categoryId: Long,
    val categoryName: String,
    val categoryEmoji: String,
    val accountName: String
)

/** 区间汇总 */
data class RangeSummary(
    val expense: Long,
    val income: Long,
    val count: Int
)

/** 分类排行 */
data class CategoryRank(
    val categoryId: Long,
    val name: String,
    val emoji: String,
    val total: Long,
    val cnt: Int
)

/** 某天的合计，日历页画点用 */
data class DayTotal(
    val day: String,
    val total: Long
)

/** 某月的支出合计（YYYY-MM），统计页近 6 个月用 */
data class MonthTotal(
    val month: String,
    val total: Long
)

/**
 * 导出用的一行：分类/账户/账本存名字，导出的文件能直接看懂，也不依赖本机 id。
 * CSV 只用当前账本（ledgerName 用不上），JSON 备份会带上账本名。
 */
data class RecordExportRow(
    val occurredAt: Long,
    val type: Int,
    val amountCents: Long,
    val note: String,
    val merchant: String?,
    val source: Int,
    val categoryName: String,
    val categoryEmoji: String,
    val accountName: String,
    val ledgerName: String
)

@Dao
interface RecordDao {

    @Insert
    suspend fun insert(record: RecordEntity): Long

    @Insert
    suspend fun insertAll(records: List<RecordEntity>)

    @Update
    suspend fun update(record: RecordEntity)

    @Delete
    suspend fun delete(record: RecordEntity)

    @Query("DELETE FROM records WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** 删除账本时把里面的账单一起清掉（在事务里调） */
    @Query("DELETE FROM records WHERE ledgerId = :ledgerId")
    suspend fun deleteByLedger(ledgerId: Long)

    @Query("SELECT * FROM records WHERE id = :id")
    suspend fun findById(id: Long): RecordEntity?

    @Query("SELECT * FROM records WHERE externalId = :externalId LIMIT 1")
    suspend fun findByExternalId(externalId: String): RecordEntity?

    @Query(
        """
        SELECT r.id AS id, r.amountCents AS amountCents, r.type AS type, r.note AS note,
               r.occurredAt AS occurredAt, r.source AS source, r.merchant AS merchant,
               r.categoryId AS categoryId,
               COALESCE(c.name, '未分类') AS categoryName,
               COALESCE(c.emoji, '❓') AS categoryEmoji,
               COALESCE(a.name, '默认') AS accountName
        FROM records r
        LEFT JOIN categories c ON c.id = r.categoryId
        LEFT JOIN accounts a ON a.id = r.accountId
        WHERE r.ledgerId = :ledgerId
        ORDER BY r.occurredAt DESC, r.id DESC
        LIMIT :limit
        """
    )
    fun observeRecent(ledgerId: Long, limit: Int): Flow<List<RecordItem>>

    @Query(
        """
        SELECT r.id AS id, r.amountCents AS amountCents, r.type AS type, r.note AS note,
               r.occurredAt AS occurredAt, r.source AS source, r.merchant AS merchant,
               r.categoryId AS categoryId,
               COALESCE(c.name, '未分类') AS categoryName,
               COALESCE(c.emoji, '❓') AS categoryEmoji,
               COALESCE(a.name, '默认') AS accountName
        FROM records r
        LEFT JOIN categories c ON c.id = r.categoryId
        LEFT JOIN accounts a ON a.id = r.accountId
        WHERE r.ledgerId = :ledgerId AND r.occurredAt >= :from AND r.occurredAt < :to
        ORDER BY r.occurredAt DESC, r.id DESC
        """
    )
    fun observeBetween(ledgerId: Long, from: Long, to: Long): Flow<List<RecordItem>>

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN type = 0 THEN amountCents ELSE 0 END), 0) AS expense,
               COALESCE(SUM(CASE WHEN type = 1 THEN amountCents ELSE 0 END), 0) AS income,
               COUNT(*) AS count
        FROM records
        WHERE ledgerId = :ledgerId AND occurredAt >= :from AND occurredAt < :to
        """
    )
    fun observeSummary(ledgerId: Long, from: Long, to: Long): Flow<RangeSummary>

    @Query(
        """
        SELECT COALESCE(SUM(amountCents), 0)
        FROM records
        WHERE ledgerId = :ledgerId AND type = 0 AND occurredAt >= :from AND occurredAt < :to
        """
    )
    fun observeExpenseSum(ledgerId: Long, from: Long, to: Long): Flow<Long>

    @Query(
        """
        SELECT categoryId AS categoryId, COALESCE(c.name, '未分类') AS name,
               COALESCE(c.emoji, '❓') AS emoji,
               SUM(amountCents) AS total, COUNT(*) AS cnt
        FROM records r
        LEFT JOIN categories c ON c.id = r.categoryId
        WHERE r.ledgerId = :ledgerId AND r.type = 0
          AND r.occurredAt >= :from AND r.occurredAt < :to
        GROUP BY categoryId
        ORDER BY total DESC
        """
    )
    fun observeExpenseByCategory(ledgerId: Long, from: Long, to: Long): Flow<List<CategoryRank>>

    @Query(
        """
        SELECT strftime('%Y-%m-%d', occurredAt / 1000, 'unixepoch', 'localtime') AS day,
               SUM(amountCents) AS total
        FROM records
        WHERE ledgerId = :ledgerId AND type = 0
          AND occurredAt >= :from AND occurredAt < :to
        GROUP BY day ORDER BY day
        """
    )
    fun observeDailyExpense(ledgerId: Long, from: Long, to: Long): Flow<List<DayTotal>>

    @Query(
        """
        SELECT strftime('%Y-%m', occurredAt / 1000, 'unixepoch', 'localtime') AS month,
               SUM(amountCents) AS total
        FROM records
        WHERE ledgerId = :ledgerId AND type = 0
          AND occurredAt >= :from AND occurredAt < :to
        GROUP BY month ORDER BY month
        """
    )
    fun observeMonthlyExpense(ledgerId: Long, from: Long, to: Long): Flow<List<MonthTotal>>

    @Query("SELECT COUNT(*) FROM records WHERE ledgerId = :ledgerId")
    fun observeTotalCount(ledgerId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM records")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM records WHERE ledgerId = :ledgerId")
    suspend fun countInLedger(ledgerId: Long): Int

    /** 导入去重：把所有账本的已有记录读进内存算指纹（个人账本量级，几千条以内） */
    @Query("SELECT * FROM records ORDER BY id")
    suspend fun all(): List<RecordEntity>

    /** CSV 导出：只导当前账本 */
    @Query(
        """
        SELECT r.occurredAt AS occurredAt, r.type AS type, r.amountCents AS amountCents,
               r.note AS note, r.merchant AS merchant, r.source AS source,
               COALESCE(c.name, '未分类') AS categoryName,
               COALESCE(c.emoji, '❓') AS categoryEmoji,
               COALESCE(a.name, '默认') AS accountName,
               COALESCE(l.name, '') AS ledgerName
        FROM records r
        LEFT JOIN categories c ON c.id = r.categoryId
        LEFT JOIN accounts a ON a.id = r.accountId
        LEFT JOIN ledgers l ON l.id = r.ledgerId
        WHERE r.ledgerId = :ledgerId
        ORDER BY r.occurredAt ASC, r.id ASC
        """
    )
    suspend fun allForExport(ledgerId: Long): List<RecordExportRow>

    /** JSON 完整备份：所有账本的账单，带上账本名 */
    @Query(
        """
        SELECT r.occurredAt AS occurredAt, r.type AS type, r.amountCents AS amountCents,
               r.note AS note, r.merchant AS merchant, r.source AS source,
               COALESCE(c.name, '未分类') AS categoryName,
               COALESCE(c.emoji, '❓') AS categoryEmoji,
               COALESCE(a.name, '默认') AS accountName,
               COALESCE(l.name, '') AS ledgerName
        FROM records r
        LEFT JOIN categories c ON c.id = r.categoryId
        LEFT JOIN accounts a ON a.id = r.accountId
        LEFT JOIN ledgers l ON l.id = r.ledgerId
        ORDER BY r.occurredAt ASC, r.id ASC
        """
    )
    suspend fun allForExportAll(): List<RecordExportRow>

    /** 连续记账天数用：取当前账本里有记录的日期，倒序 */
    @Query(
        """
        SELECT DISTINCT strftime('%Y-%m-%d', occurredAt / 1000, 'unixepoch', 'localtime') AS day
        FROM records WHERE ledgerId = :ledgerId ORDER BY day DESC
        """
    )
    fun observeDistinctDays(ledgerId: Long): Flow<List<String>>
}
