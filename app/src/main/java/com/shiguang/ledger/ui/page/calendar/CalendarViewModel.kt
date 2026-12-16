package com.shiguang.ledger.ui.page.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.dao.RecordItem
import com.shiguang.ledger.data.prefs.SettingsPrefs
import com.shiguang.ledger.data.repo.LedgerRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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
    /** 1 = 周一，7 = 周日 */
    val weekStart: Int = SettingsPrefs.WEEK_SUNDAY,
    val loaded: Boolean = false
) {
    val selectedExpense: Long
        get() = selectedRecords.filter { it.type == 0 }.sumOf { it.amountCents }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(
    private val repo: LedgerRepository,
    private val weekStartFlow: Flow<Int>
) : ViewModel() {

    /**
     * 「今天」必须是活的：ViewModel 会跨 Tab 切换、跨后台存活，
     * 如果在构造时把 LocalDate.now() 存成 val，过了零点还停在昨天——
     * 表现为「今天」高亮和「今天」文案都落在昨天那一格上。
     * 页面回到前台或定时 tick 时调 [refreshToday] 推进。
     */
    private val todayFlow = MutableStateFlow(LocalDate.now())

    private val selected = MutableStateFlow(todayFlow.value)

    private val monthFlow = combine(todayFlow, weekStartFlow) { today, ws -> today to ws }
        .flatMapLatest { (today, weekStart) ->
        val from = ATime.startOfMonth(ATime.startOfDay(today))
        val to = ATime.endOfMonthExclusive(ATime.startOfDay(today))
        val firstDate = today.withDayOfMonth(1)
        combine(
            repo.observeDailyExpense(from, to),
            repo.observeSummary(from, to)
        ) { daily, summary ->
            val map = daily.associate {
                (it.day.takeLast(2).toIntOrNull() ?: 0) to it.total
            }
            // 表头第一列是周起始日：周一时周一 = 0，周日时周日 = 0
            val offset = (firstDate.dayOfWeek.value - weekStart + 7) % 7
            val days = firstDate.lengthOfMonth()
            val prevMonthLength = firstDate.minusDays(1).lengthOfMonth()
            MonthPart(
                monthStartMillis = from,
                dayTotals = map,
                expense = summary.expense,
                recordDays = daily.count { it.total > 0 },
                offset = offset,
                days = days,
                weekStart = weekStart,
                prevTail = (prevMonthLength - offset + 1..prevMonthLength).toList(),
                nextHead = (1..((7 - (offset + days) % 7) % 7)).toList()
            )
        }
    }

    private val selectedFlow = selected.flatMapLatest { date ->
        repo.observeBetween(ATime.startOfDay(date), ATime.startOfDay(date.plusDays(1)))
    }

    val state: StateFlow<CalendarUiState> = combine(
        todayFlow,
        monthFlow,
        selectedFlow,
        selected
    ) { today, m, records, date ->
        CalendarUiState(
            monthLabel = ATime.formatMonth(m.monthStartMillis),
            firstOffset = m.offset,
            daysInMonth = m.days,
            todayDayOfMonth = today.dayOfMonth,
            dayTotals = m.dayTotals,
            monthExpense = m.expense,
            recordDays = m.recordDays,
            missedDays = (1 until today.dayOfMonth).count { !m.dayTotals.containsKey(it) },
            prevTail = m.prevTail,
            nextHead = m.nextHead,
            selectedDay = date.dayOfMonth,
            selectedLabel = buildString {
                append("${date.monthValue}月${date.dayOfMonth}日")
                when (date) {
                    today -> append(" 今天")
                    today.minusDays(1) -> append(" 昨天")
                    else -> append(" " + ATime.weekdayLabel(date))
                }
            },
            selectedRecords = records,
            weekStart = m.weekStart,
            loaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = run {
            val today = todayFlow.value
            val firstDate = today.withDayOfMonth(1)
            CalendarUiState(
                monthLabel = ATime.formatMonth(ATime.startOfDay(today)),
                firstOffset = (firstDate.dayOfWeek.value - SettingsPrefs.WEEK_SUNDAY + 7) % 7,
                daysInMonth = firstDate.lengthOfMonth(),
                todayDayOfMonth = today.dayOfMonth,
                selectedDay = today.dayOfMonth
            )
        }
    )

    /** 页面回到前台 / 定时检查时调用：日期跨天了就推进「今天」 */
    fun refreshToday() {
        val today = LocalDate.now()
        val old = todayFlow.value
        if (today == old) return
        // 原来选中的就是旧的「今天」、或者已经跨月了，选中项跟着落回新的一天
        if (selected.value == old || today.month != old.month) {
            selected.value = today
        }
        todayFlow.value = today
    }

    fun selectDay(day: Int) {
        val firstDate = todayFlow.value.withDayOfMonth(1)
        if (day < 1 || day > firstDate.lengthOfMonth()) return
        selected.value = firstDate.withDayOfMonth(day)
    }

    private data class MonthPart(
        val monthStartMillis: Long,
        val dayTotals: Map<Int, Long>,
        val expense: Long,
        val recordDays: Int,
        val offset: Int,
        val days: Int,
        val weekStart: Int,
        val prevTail: List<Int>,
        val nextHead: List<Int>
    )
}
