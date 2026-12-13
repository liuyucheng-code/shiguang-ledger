package com.shiguang.ledger.ui.page.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.dao.RecordItem
import com.shiguang.ledger.data.repo.LedgerRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class CalendarUiState(
    val monthLabel: String = "",
    /** 1 号在周日起算的表头里占几格（0..6） */
    val firstOffset: Int = 0,
    val daysInMonth: Int = 30,
    val todayDayOfMonth: Int = 0,
    /** 日 -> 当天支出（分） */
    val dayTotals: Map<Int, Long> = emptyMap(),
    val monthExpense: Long = 0L,
    val recordDays: Int = 0,
    /** 本月已过但没记账的天数 */
    val missedDays: Int = 0,
    val prevTail: List<Int> = emptyList(),
    val nextHead: List<Int> = emptyList(),
    val selectedDay: Int = 0,
    val selectedLabel: String = "",
    val selectedRecords: List<RecordItem> = emptyList(),
    val loaded: Boolean = false
) {
    val selectedExpense: Long
        get() = selectedRecords.filter { it.type == 0 }.sumOf { it.amountCents }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(private val repo: LedgerRepository) : ViewModel() {

    private val now = System.currentTimeMillis()
    private val from = ATime.startOfMonth(now)
    private val to = ATime.endOfMonthExclusive(now)
    private val firstDate = ATime.localDate(from)
    private val todayDate = LocalDate.now()

    private val selected = MutableStateFlow(todayDate)

    private val monthFlow = combine(
        repo.observeDailyExpense(from, to),
        repo.observeSummary(from, to)
    ) { daily, summary ->
        val map = daily.associate {
            (it.day.takeLast(2).toIntOrNull() ?: 0) to it.total
        }
        val offset = firstDate.dayOfWeek.value % 7          // 周日 = 0
        val days = firstDate.lengthOfMonth()
        val prevMonthLength = firstDate.minusDays(1).lengthOfMonth()
        MonthPart(
            dayTotals = map,
            expense = summary.expense,
            recordDays = daily.count { it.total > 0 },
            offset = offset,
            days = days,
            prevTail = (prevMonthLength - offset + 1..prevMonthLength).toList(),
            nextHead = (1..((7 - (offset + days) % 7) % 7)).toList()
        )
    }

    private val selectedFlow = selected.flatMapLatest { date ->
        repo.observeBetween(ATime.startOfDay(date), ATime.startOfDay(date.plusDays(1)))
    }

    val state: StateFlow<CalendarUiState> = combine(
        monthFlow,
        selectedFlow,
        selected
    ) { m, records, date ->
        CalendarUiState(
            monthLabel = ATime.formatMonth(now),
            firstOffset = m.offset,
            daysInMonth = m.days,
            todayDayOfMonth = todayDate.dayOfMonth,
            dayTotals = m.dayTotals,
            monthExpense = m.expense,
            recordDays = m.recordDays,
            missedDays = (1 until todayDate.dayOfMonth).count { !m.dayTotals.containsKey(it) },
            prevTail = m.prevTail,
            nextHead = m.nextHead,
            selectedDay = date.dayOfMonth,
            selectedLabel = buildString {
                append("${date.monthValue}月${date.dayOfMonth}日")
                when (date) {
                    todayDate -> append(" 今天")
                    todayDate.minusDays(1) -> append(" 昨天")
                    else -> append(" " + ATime.weekdayLabel(date))
                }
            },
            selectedRecords = records,
            loaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState(
            monthLabel = ATime.formatMonth(now),
            firstOffset = firstDate.dayOfWeek.value % 7,
            daysInMonth = firstDate.lengthOfMonth(),
            todayDayOfMonth = todayDate.dayOfMonth,
            selectedDay = todayDate.dayOfMonth
        )
    )

    fun selectDay(day: Int) {
        if (day < 1 || day > firstDate.lengthOfMonth()) return
        selected.value = firstDate.withDayOfMonth(day)
    }

    private data class MonthPart(
        val dayTotals: Map<Int, Long>,
        val expense: Long,
        val recordDays: Int,
        val offset: Int,
        val days: Int,
        val prevTail: List<Int>,
        val nextHead: List<Int>
    )
}
