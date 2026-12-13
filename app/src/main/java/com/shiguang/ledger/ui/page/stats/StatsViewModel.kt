package com.shiguang.ledger.ui.page.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.dao.CategoryRank
import com.shiguang.ledger.data.dao.DayTotal
import com.shiguang.ledger.data.dao.RecordItem
import com.shiguang.ledger.data.repo.LedgerRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class StatsUiState(
    val expense: Long = 0L,
    val income: Long = 0L,
    val ranks: List<CategoryRank> = emptyList(),
    val monthLabel: String = "",
    val daysPassed: Int = 1,
    /** 近 7 天支出，最早 → 今天 */
    val week: List<Long> = emptyList(),
    val lastWeekTotal: Long = 0L,
    val lastMonthExpense: Long = 0L,
    val maxRecord: Long = 0L,
    val bigCount: Int = 0,
    val topWeekday: String = "",
    val topWeekdayTotal: Long = 0L,
    val recordDays: Int = 0,
    val loaded: Boolean = false
) {
    val topRank: CategoryRank? get() = ranks.firstOrNull()
    val dailyAvg: Long get() = if (daysPassed > 0) expense / daysPassed else 0L
    val weekTotal: Long get() = week.sum()

    /** 比上周省了还是多了，正数表示省 */
    val weekSavePercent: Int get() = when {
        lastWeekTotal <= 0L || weekTotal == 0L -> 0
        else -> (((lastWeekTotal - weekTotal) * 100) / lastWeekTotal).toInt()
    }

    val monthDeltaPercent: Int get() = when {
        lastMonthExpense <= 0L || expense == 0L -> 0
        else -> (((expense - lastMonthExpense) * 100) / lastMonthExpense).toInt()
    }
}

class StatsViewModel(private val repo: LedgerRepository) : ViewModel() {

    private val now = System.currentTimeMillis()
    private val today = LocalDate.now()

    private val monthFrom = ATime.startOfMonth(now)
    private val monthTo = ATime.endOfMonthExclusive(now)

    private val weekFrom = ATime.startOfDay(today.minusDays(6))
    private val weekTo = ATime.startOfDay(today.plusDays(1))
    private val prevWeekFrom = ATime.startOfDay(today.minusDays(13))
    private val prevWeekTo = ATime.startOfDay(today.minusDays(6))

    private val lastMonthFrom = ATime.startOfDay(today.withDayOfMonth(1).minusMonths(1))
    private val lastMonthTo = ATime.startOfDay(today.withDayOfMonth(1))

    private val monthFlow = combine(
        repo.observeSummary(monthFrom, monthTo),
        repo.observeExpenseByCategory(monthFrom, monthTo),
        repo.observeBetween(monthFrom, monthTo)
    ) { summary, ranks, records ->
        MonthPart(summary.expense, summary.income, ranks, records)
    }

    private val sideFlow = combine(
        repo.observeDailyExpense(weekFrom, weekTo),
        repo.observeExpenseSum(lastMonthFrom, lastMonthTo),
        repo.observeExpenseSum(prevWeekFrom, prevWeekTo)
    ) { daily, lastMonth, prevWeek ->
        SidePart(fillWeek(daily), lastMonth, prevWeek)
    }

    val state: StateFlow<StatsUiState> = combine(monthFlow, sideFlow) { m, s ->
        val expenseRecords = m.records.filter { it.type == 0 }
        val weekdayTotals = expenseRecords
            .groupBy { ATime.localDate(it.occurredAt).dayOfWeek.value }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } }
        val topWeekdayValue = weekdayTotals.entries.maxByOrNull { it.value }

        StatsUiState(
            expense = m.expense,
            income = m.income,
            ranks = m.ranks,
            monthLabel = ATime.formatMonth(now),
            daysPassed = today.dayOfMonth,
            week = s.week,
            lastWeekTotal = s.lastWeekTotal,
            lastMonthExpense = s.lastMonthExpense,
            maxRecord = expenseRecords.maxOfOrNull { it.amountCents } ?: 0L,
            bigCount = expenseRecords.count { it.amountCents >= 20_000L },
            topWeekday = topWeekdayValue?.let { weekdayName(it.key) } ?: "",
            topWeekdayTotal = topWeekdayValue?.value ?: 0L,
            recordDays = m.records.map { ATime.localDate(it.occurredAt) }.distinct().size,
            loaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatsUiState(monthLabel = ATime.formatMonth(now), daysPassed = today.dayOfMonth)
    )

    /** SQL 只返回有支出的日子，这里补齐 7 天，折线图 X 轴才对得上 */
    private fun fillWeek(raw: List<DayTotal>): List<Long> {
        val map = raw.associate { it.day to it.total }
        return (6 downTo 0).map { back ->
            map[today.minusDays(back.toLong()).toString()] ?: 0L
        }
    }

    private fun weekdayName(v: Int): String = when (v) {
        1 -> "周一"; 2 -> "周二"; 3 -> "周三"; 4 -> "周四"
        5 -> "周五"; 6 -> "周六"; else -> "周日"
    }

    private data class MonthPart(
        val expense: Long,
        val income: Long,
        val ranks: List<CategoryRank>,
        val records: List<RecordItem>
    )

    private data class SidePart(
        val week: List<Long>,
        val lastMonthExpense: Long,
        val lastWeekTotal: Long
    )
}
