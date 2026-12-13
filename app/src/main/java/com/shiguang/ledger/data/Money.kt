package com.shiguang.ledger.data

import android.content.Context
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/**
 * 金额一律以「分」为单位用 Long 存储与计算。
 * 全工程禁止用 Double/Float 参与金额运算，只在展示时格式化。
 */
object Money {

    /** 分 -> "1,234.56" */
    fun format(cents: Long): String {
        val neg = cents < 0
        val abs = if (neg) -cents else cents
        val yuan = abs / 100
        val fen = abs % 100
        val grouped = "%,d".format(Locale.CHINA, yuan)
        return buildString {
            if (neg) append('-')
            append(grouped)
            append('.')
            append(fen.toString().padStart(2, '0'))
        }
    }

    /** 分 -> "1,234.56" 或整数时不带小数：用于大标题 */
    fun formatCompact(cents: Long): String = format(cents)

    /** 带正负号，用于流水列表：支出 "-12.00" 收入 "+28.00" */
    fun formatSigned(cents: Long, isExpense: Boolean): String {
        val sign = if (isExpense) "-" else "+"
        return sign + format(if (cents < 0) -cents else cents)
    }

    /** 用户输入 "12.5" / "12.50" / "0.05" -> 1250 / 1250 / 5；非法返回 null */
    fun parseInput(text: String): Long? {
        val t = text.trim()
        if (t.isEmpty()) return null
        return try {
            BigDecimal(t).setScale(2, RoundingMode.HALF_UP)
                .multiply(BigDecimal(100))
                .longValueExact()
                .takeIf { it > 0 }
        } catch (e: Exception) {
            null
        }
    }

    /** 分 -> 输入框里的初始文本（编辑已有记录时用） */
    fun toInput(cents: Long): String {
        val abs = if (cents < 0) -cents else cents
        val yuan = abs / 100
        val fen = abs % 100
        return if (fen == 0L) yuan.toString() else "$yuan.${fen.toString().padStart(2, '0')}"
    }
}

/** 记录方向 */
object RecordType {
    const val EXPENSE = 0
    const val INCOME = 1
    const val TRANSFER = 2
}

/** 记录来源 */
object RecordSource {
    const val MANUAL = 0
    const val AUTO = 1
}

object AccountType {
    const val CASH = 0
    const val DEBIT = 1
    const val CREDIT = 2
    const val VIRTUAL = 3

    fun label(type: Int): String = when (type) {
        CASH -> "现金"
        DEBIT -> "储蓄卡"
        CREDIT -> "信用卡"
        VIRTUAL -> "虚拟账户"
        else -> "账户"
    }

    /** 新建账户时按类型给个默认图标，省得每次都去挑 */
    fun defaultEmoji(type: Int): String = when (type) {
        CASH -> "💵"
        DEBIT -> "🏦"
        CREDIT -> "💳"
        VIRTUAL -> "📱"
        else -> "💳"
    }

    val ALL: List<Int> = listOf(CASH, DEBIT, CREDIT, VIRTUAL)
}

object ATime {
    val zone: ZoneId get() = ZoneId.systemDefault()
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)
    private val dayFmt = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
    private val dayFullFmt = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)
    private val monthFmt = DateTimeFormatter.ofPattern("yyyy年M月", Locale.CHINA)

    fun zoneId(): ZoneId = zone

    fun localDateTime(millis: Long): LocalDateTime =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone)

    fun localDate(millis: Long): LocalDate = localDateTime(millis).toLocalDate()

    /** 当地某天的 0 点 */
    fun startOfDay(date: LocalDate): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    fun startOfDay(millis: Long): Long = startOfDay(localDate(millis))

    fun endOfDayExclusive(millis: Long): Long =
        startOfDay(localDate(millis).plusDays(1))

    fun startOfMonth(millis: Long): Long =
        startOfDay(localDate(millis).withDayOfMonth(1))

    fun endOfMonthExclusive(millis: Long): Long =
        startOfDay(localDate(millis).withDayOfMonth(1).plusMonths(1))

    fun startOfWeek(millis: Long): Long {
        val d = localDate(millis)
        val monday = d.minusDays((d.dayOfWeek.value - 1).toLong())
        return startOfDay(monday)
    }

    fun formatTime(millis: Long): String = localDateTime(millis).format(timeFmt)

    fun formatDay(millis: Long): String = localDateTime(millis).format(dayFmt)

    fun formatDayFull(millis: Long): String = localDateTime(millis).format(dayFullFmt)

    fun formatMonth(millis: Long): String = localDateTime(millis).format(monthFmt)

    fun toLocalDate(millis: Long): LocalDate = localDate(millis)

    fun mergeDateKeepingTime(originalMillis: Long, newDate: LocalDate): Long {
        val time = localDateTime(originalMillis).toLocalTime()
        return LocalDateTime.of(newDate, time).atZone(zone).toInstant().toEpochMilli()
    }

    /** 今天 / 昨天 / 12月9日 */
    fun dayLabel(millis: Long, today: LocalDate = LocalDate.now()): String {
        val d = localDate(millis)
        return when {
            d == today -> "今天"
            d == today.minusDays(1) -> "昨天"
            d.year == today.year -> d.format(dayFmt)
            else -> d.format(dayFullFmt)
        }
    }

    fun weekdayLabel(date: LocalDate): String = when (date.dayOfWeek.value) {
        1 -> "周一"; 2 -> "周二"; 3 -> "周三"; 4 -> "周四"
        5 -> "周五"; 6 -> "周六"; else -> "周日"
    }
}

object Ids {
    fun newExternalId(): String = UUID.randomUUID().toString()
}

/** 应用级时间上下文：避免 UI 与数据层各取各的 now */
object Clock {
    fun nowMillis(): Long = System.currentTimeMillis()
}

class AppContextHolder {
    companion object {
        lateinit var app: Context
            private set

        fun init(c: Context) {
            app = c.applicationContext
        }
    }
}
