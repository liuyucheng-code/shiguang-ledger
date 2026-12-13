package com.shiguang.ledger.ui.page.bills

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

data class BillsUiState(
    val monthStart: Long = 0L,
    val monthLabel: String = "",
    val isCurrentMonth: Boolean = true,
    val records: List<RecordItem> = emptyList(),
    val expense: Long = 0L,
    val income: Long = 0L,
    val count: Int = 0,
    val loaded: Boolean = false
) {
    val balance: Long get() = income - expense
}

@OptIn(ExperimentalCoroutinesApi::class)
class BillsViewModel(private val repo: LedgerRepository) : ViewModel() {

    private val monthFlow = MutableStateFlow(ATime.startOfMonth(System.currentTimeMillis()))

    /** 当前查看的月份 0 点时间戳，UI 的上下月按钮直接改它 */
    var monthStart by mutableStateOf(monthFlow.value)
        private set

    val state: StateFlow<BillsUiState> = monthFlow.flatMapLatest { from ->
        val to = ATime.startOfDay(ATime.localDate(from).plusMonths(1))
        combine(
            repo.observeBetween(from, to),
            repo.observeSummary(from, to)
        ) { list, summary ->
            BillsUiState(
                monthStart = from,
                monthLabel = ATime.formatMonth(from),
                isCurrentMonth = from == ATime.startOfMonth(System.currentTimeMillis()),
                records = list,
                expense = summary.expense,
                income = summary.income,
                count = summary.count,
                loaded = true
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BillsUiState(monthStart = monthFlow.value, monthLabel = ATime.formatMonth(monthFlow.value))
    )

    fun previousMonth() {
        val d = ATime.localDate(monthFlow.value).minusMonths(1)
        monthFlow.value = ATime.startOfDay(d.withDayOfMonth(1))
        monthStart = monthFlow.value
    }

    fun nextMonth() {
        val next = ATime.localDate(monthFlow.value).plusMonths(1)
        val now = ATime.startOfMonth(System.currentTimeMillis())
        val nextStart = ATime.startOfDay(next.withDayOfMonth(1))
        if (nextStart <= now) {
            monthFlow.value = nextStart
            monthStart = monthFlow.value
        }
    }
}
