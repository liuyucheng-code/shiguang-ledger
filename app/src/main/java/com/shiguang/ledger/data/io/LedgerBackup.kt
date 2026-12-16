package com.shiguang.ledger.data.io

import org.json.JSONArray
import org.json.JSONObject

/**
 * 备份文件的中间结构。
 *
 * 账户和分类都按「名字」引用，不写本机自增 id：换机、重装、跨版本导入时 id 一定会变，
 * 只有名字能对上。金额一律「分」，时间为毫秒时间戳，和库里的口径完全一致。
 */
data class BackupAccount(
    val name: String,
    val emoji: String,
    val type: Int,
    val initialCents: Long
)

data class BackupCategory(
    val name: String,
    val emoji: String,
    val type: Int
)

/** 账本本身（名字 + 图标）。空账本也能跟着备份走 */
data class BackupLedger(
    val name: String,
    val emoji: String = "📒"
)

data class BackupRecord(
    val occurredAt: Long,
    val type: Int,
    val amountCents: Long,
    val note: String = "",
    val merchant: String? = null,
    val source: Int = 0,
    val categoryName: String = "未分类",
    val accountName: String = "默认",
    /** 所属账本名；老备份没有这个字段，导入时落到当前账本 */
    val ledgerName: String = ""
)

data class LedgerBackup(
    val accounts: List<BackupAccount> = emptyList(),
    val categories: List<BackupCategory> = emptyList(),
    val ledgers: List<BackupLedger> = emptyList(),
    val records: List<BackupRecord> = emptyList(),
    val exportedAt: Long = 0L
)

/** JSON 备份。自己读自己写，字段名固定；解析失败一律抛带中文说明的 IllegalArgumentException */
object LedgerBackupCodec {

    const val APP_TAG = "shiguang-ledger"
    const val FORMAT = 1

    fun encode(backup: LedgerBackup): String {
        val root = JSONObject()
        root.put("app", APP_TAG)
        root.put("format", FORMAT)
        root.put("exportedAt", backup.exportedAt)

        val accounts = JSONArray()
        backup.accounts.forEach { a ->
            accounts.put(
                JSONObject()
                    .put("name", a.name)
                    .put("emoji", a.emoji)
                    .put("type", a.type)
                    .put("initialCents", a.initialCents)
            )
        }
        root.put("accounts", accounts)

        val categories = JSONArray()
        backup.categories.forEach { c ->
            categories.put(
                JSONObject()
                    .put("name", c.name)
                    .put("emoji", c.emoji)
                    .put("type", c.type)
            )
        }
        root.put("categories", categories)

        val ledgers = JSONArray()
        backup.ledgers.forEach { l ->
            ledgers.put(
                JSONObject()
                    .put("name", l.name)
                    .put("emoji", l.emoji)
            )
        }
        root.put("ledgers", ledgers)

        val records = JSONArray()
        backup.records.forEach { r ->
            records.put(
                JSONObject()
                    .put("occurredAt", r.occurredAt)
                    .put("type", r.type)
                    .put("amountCents", r.amountCents)
                    .put("note", r.note)
                    .put("merchant", r.merchant ?: "")
                    .put("source", r.source)
                    .put("category", r.categoryName)
                    .put("account", r.accountName)
                    .put("ledger", r.ledgerName)
            )
        }
        root.put("records", records)

        return root.toString(2)
    }

    fun decode(text: String): LedgerBackup {
        val trimmed = text.trim().removePrefix("\uFEFF").trim()
        if (trimmed.isEmpty()) throw IllegalArgumentException("文件是空的")
        if (!trimmed.startsWith("{")) {
            throw IllegalArgumentException("这不是 JSON 备份，CSV 请走「导入 CSV」")
        }

        val root = try {
            JSONObject(trimmed)
        } catch (e: Exception) {
            throw IllegalArgumentException("JSON 格式损坏，读不出来")
        }

        val tag = root.optString("app", "")
        // 只校验「看起来是不是账本数据」，不卡死版本号，方便以后向前兼容
        if (tag.isNotEmpty() && tag != APP_TAG) {
            throw IllegalArgumentException("这不是拾光账本的备份文件")
        }
        if (!root.has("records")) {
            throw IllegalArgumentException("备份里没有 records 字段，不像账本备份")
        }

        val accounts = root.optJSONArray("accounts").mapObjects { o ->
            BackupAccount(
                name = o.optString("name").trim(),
                emoji = o.optString("emoji").ifBlank { "💳" },
                type = o.optInt("type", 1),
                initialCents = o.optLong("initialCents", 0L)
            )
        }.filter { it.name.isNotEmpty() }

        val categories = root.optJSONArray("categories").mapObjects { o ->
            BackupCategory(
                name = o.optString("name").trim(),
                emoji = o.optString("emoji").ifBlank { "🏷️" },
                type = o.optInt("type", 0)
            )
        }.filter { it.name.isNotEmpty() }

        val ledgers = root.optJSONArray("ledgers").mapObjects { o ->
            BackupLedger(
                name = o.optString("name").trim(),
                emoji = o.optString("emoji").ifBlank { "📒" }
            )
        }.filter { it.name.isNotEmpty() }

        val records = root.optJSONArray("records").mapObjects { o ->
            BackupRecord(
                occurredAt = o.optLong("occurredAt", 0L),
                type = o.optInt("type", 0),
                amountCents = o.optLong("amountCents", 0L),
                note = o.optString("note", ""),
                merchant = o.optString("merchant", "").takeIf { it.isNotBlank() },
                source = o.optInt("source", 0),
                categoryName = o.optString("category", "未分类").ifBlank { "未分类" },
                accountName = o.optString("account", "默认").ifBlank { "默认" },
                ledgerName = o.optString("ledger", "").trim()
            )
        }.filter { it.occurredAt > 0L && it.amountCents > 0L }

        return LedgerBackup(
            accounts = accounts,
            categories = categories,
            ledgers = ledgers,
            records = records,
            exportedAt = root.optLong("exportedAt", 0L)
        )
    }

    private fun <T> JSONArray?.mapObjects(block: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        val out = ArrayList<T>(length())
        for (i in 0 until length()) {
            val o = optJSONObject(i) ?: continue
            try {
                out.add(block(o))
            } catch (e: Exception) {
                // 单条脏数据不连坐整个文件
            }
        }
        return out
    }
}
