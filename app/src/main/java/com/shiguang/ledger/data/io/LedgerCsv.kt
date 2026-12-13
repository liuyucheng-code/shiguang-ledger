package com.shiguang.ledger.data.io

import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.RecordSource
import com.shiguang.ledger.data.RecordType
import com.shiguang.ledger.data.dao.RecordExportRow
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** CSV 解析结果：records 是能用的行，skipped 是日期/金额读不出来被丢掉的行 */
data class CsvResult(
    val records: List<BackupRecord>,
    val skipped: Int = 0
)

/**
 * 账单 CSV。目标是「Excel / WPS 双击能看，改完还能导回来」：
 * - 带 UTF-8 BOM，否则 Windows 版 Excel 打开是一堆乱码；
 * - 金额不带千分位（"1234.56"），省得别的工具再转一道；
 * - 时间精确到秒，导回来和原记录对得上（导入去重靠的就是时间+金额）。
 *
 * 导入时表头按中文名匹配，也认常见英文名，顺序随意；没有表头就按固定列序读。
 */
object LedgerCsv {

    const val BOM = "\uFEFF"

    val HEADER = listOf("日期", "时间", "类型", "金额", "分类", "支付方式", "商户", "备注")

    private val DATE_FMT = DateTimeFormatter.ofPattern("yyyy-M-d")
    private val TIME_FMT_FULL = DateTimeFormatter.ofPattern("H:m:s")
    private val TIME_FMT_SHORT = DateTimeFormatter.ofPattern("H:m")

    // 表头别名：左边是我们自己导出的名字，右边兼容别的记账软件
    private val ALIASES: Map<String, List<String>> = mapOf(
        "date" to listOf("日期", "date", "交易日期", "记账日期"),
        "time" to listOf("时间", "time", "交易时间"),
        "type" to listOf("类型", "type", "收支", "收支类型"),
        "amount" to listOf("金额", "amount", "金额(元)", "金额（元）", "收支金额"),
        "category" to listOf("分类", "category", "类别", "分类名称"),
        "account" to listOf("支付方式", "account", "账户", "账号", "付款方式", "账户名称"),
        "merchant" to listOf("商户", "merchant", "商家", "商户名称"),
        "note" to listOf("备注", "note", "说明", "memo")
    )

    fun encode(rows: List<RecordExportRow>): String {
        val sb = StringBuilder()
        sb.append(BOM)
        sb.append(HEADER.joinToString(",")).append("\r\n")
        rows.forEach { r ->
            val dt = ATime.localDateTime(r.occurredAt)
            val cells = listOf(
                dt.toLocalDate().toString(),
                "%02d:%02d:%02d".format(dt.hour, dt.minute, dt.second),
                typeLabel(r.type),
                yuanOf(r.amountCents),
                r.categoryName,
                r.accountName,
                r.merchant.orEmpty(),
                r.note
            )
            sb.append(cells.joinToString(",") { esc(it) }).append("\r\n")
        }
        return sb.toString()
    }

    fun decode(text: String): CsvResult {
        val body = text.removePrefix(BOM).replace("\uFEFF", "")
        val rows = splitRows(body).filter { row -> row.any { it.isNotBlank() } }
        if (rows.isEmpty()) throw IllegalArgumentException("文件是空的")

        val first = rows.first()
        val looksLikeHeader = first.any { cell ->
            val c = cell.trim().lowercase()
            c.contains("日期") || c.contains("date") || c.contains("金额") || c.contains("amount")
        }

        val index: Map<String, Int>
        val dataRows: List<List<String>>
        if (looksLikeHeader) {
            index = mapHeader(first)
            dataRows = rows.drop(1)
        } else {
            // 没表头就按我们自己的列序读
            index = HEADER.mapIndexed { i, name -> keyOf(name) to i }.toMap()
            dataRows = rows
        }

        if (index["date"] == null && index["time"] == null) {
            throw IllegalArgumentException("找不到「日期」列，这个 CSV 不像账单")
        }
        if (index["amount"] == null) {
            throw IllegalArgumentException("找不到「金额」列，这个 CSV 不像账单")
        }

        var skipped = 0
        val out = ArrayList<BackupRecord>(dataRows.size)
        dataRows.forEach { row ->
            fun cell(key: String): String {
                val i = index[key] ?: return ""
                return row.getOrNull(i)?.trim().orEmpty()
            }

            val millis = parseMillis(cell("date"), cell("time"))
            val rawAmount = parseCents(cell("amount"))
            if (millis == null || rawAmount == null || rawAmount == 0L) {
                skipped++
                return@forEach
            }
            val type = parseType(cell("type"), rawAmount)
            out.add(
                BackupRecord(
                    occurredAt = millis,
                    type = type,
                    amountCents = if (rawAmount < 0) -rawAmount else rawAmount,
                    note = cell("note"),
                    merchant = cell("merchant").takeIf { it.isNotBlank() },
                    source = RecordSource.MANUAL,
                    categoryName = cell("category").ifBlank { "未分类" },
                    accountName = cell("account").ifBlank { "默认" }
                )
            )
        }
        return CsvResult(records = out, skipped = skipped)
    }

    fun typeLabel(type: Int): String = when (type) {
        RecordType.INCOME -> "收入"
        RecordType.TRANSFER -> "转账"
        else -> "支出"
    }

    // ---------- 内部 ----------

    private fun keyOf(header: String): String {
        val h = header.trim().lowercase()
        ALIASES.forEach { (key, names) ->
            if (names.any { it.lowercase() == h }) return key
        }
        return h
    }

    private fun mapHeader(header: List<String>): Map<String, Int> {
        val map = LinkedHashMap<String, Int>()
        header.forEachIndexed { i, raw -> map[keyOf(raw)] = i }
        return map
    }

    private fun esc(v: String): String =
        if (v.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + v.replace("\"", "\"\"") + "\""
        } else {
            v
        }

    /** 支持引号内换行、"" 转义、CRLF/LF 混排 */
    private fun splitRows(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes -> when {
                    c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                        cell.append('"'); i++
                    }
                    c == '"' -> inQuotes = false
                    else -> cell.append(c)
                }
                c == '"' -> inQuotes = true
                c == ',' -> {
                    row.add(cell.toString()); cell.clear()
                }
                c == '\r' || c == '\n' -> {
                    row.add(cell.toString()); cell.clear()
                    rows.add(row); row = ArrayList()
                    // 吃掉 \r\n 里的 \n
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                }
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row.add(cell.toString())
            rows.add(row)
        }
        return rows
    }

    private fun parseMillis(dateText: String, timeText: String): Long? {
        val d = dateText.trim()
        if (d.isEmpty()) return null
        val normalized = d
            .replace('年', '-').replace('月', '-').replace("日", "")
            .replace('/', '-')
            .trim()
        val parts = normalized.split(' ', 'T').filter { it.isNotBlank() }
        if (parts.isEmpty()) return null
        val date = runCatching { LocalDate.parse(parts[0], DATE_FMT) }.getOrNull() ?: return null
        val time = when {
            parts.size > 1 -> parseTime(parts[1])
            else -> parseTime(timeText)
        } ?: LocalTime.NOON
        return LocalDateTime.of(date, time).atZone(ATime.zone).toInstant().toEpochMilli()
    }

    private fun parseTime(text: String): LocalTime? {
        val t = text.trim()
        if (t.isEmpty()) return null
        return runCatching { LocalTime.parse(t, TIME_FMT_FULL) }.getOrNull()
            ?: runCatching { LocalTime.parse(t, TIME_FMT_SHORT) }.getOrNull()
    }

    private fun parseCents(text: String): Long? {
        val t = text.trim()
            .replace(",", "").replace("，", "")
            .replace("¥", "").replace("￥", "").replace("元", "")
            .replace(" ", "")
        if (t.isEmpty()) return null
        return runCatching {
            BigDecimal(t).setScale(2, RoundingMode.HALF_UP)
                .multiply(BigDecimal(100))
                .longValueExact()
        }.getOrNull()
    }

    private fun parseType(text: String, cents: Long): Int {
        val t = text.trim()
        return when {
            t.contains("收入") || t.contains("income", true) || t == "+" -> RecordType.INCOME
            t.contains("转账") || t.contains("transfer", true) -> RecordType.TRANSFER
            t.contains("支出") || t.contains("expense", true) || t == "-" -> RecordType.EXPENSE
            cents < 0 -> RecordType.EXPENSE
            else -> RecordType.EXPENSE
        }
    }

    /** 分 -> "1234.56"（不带千分位，不带符号） */
    private fun yuanOf(cents: Long): String {
        val abs = if (cents < 0) -cents else cents
        val yuan = abs / 100
        val fen = abs % 100
        return if (fen == 0L) "$yuan.00" else "$yuan." + fen.toString().padStart(2, '0')
    }
}
