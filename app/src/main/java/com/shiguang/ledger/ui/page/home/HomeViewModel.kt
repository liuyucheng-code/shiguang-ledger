package com.shiguang.ledger.ui.page.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.dao.RecordItem
import com.shiguang.ledger.data.repo.LedgerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HomeUiState(
    val monthExpense: Long = 0L,
    val monthIncome: Long = 0L,
    val todayExpense: Long = 0L,
    val monthCount: Int = 0,
    val todayCount: Int = 0,
    val recent: List<RecordItem> = emptyList(),
    val ledgerName: String = "",
    val loaded: Boolean = false
) {
    val monthBalance: Long get() = monthIncome - monthExpense
    /** 本月已过天数，用来算日均 */
    val daysPassed: Int get() = LocalDate.now().dayOfMonth
    val dailyAvg: Long get() = if (daysPassed > 0) monthExpense / daysPassed else 0L
}

class HomeViewModel(private val repo: LedgerRepository) : ViewModel() {

    private val anchor = MutableStateFlow(System.currentTimeMillis())

    private val monthFrom = ATime.startOfMonth(System.currentTimeMillis())
    private val monthTo = ATime.endOfMonthExclusive(System.currentTimeMillis())
    private val dayFrom = ATime.startOfDay(System.currentTimeMillis())
    private val dayTo = ATime.endOfDayExclusive(System.currentTimeMillis())

    val state: StateFlow<HomeUiState> = combine(
        repo.observeSummary(monthFrom, monthTo),
        repo.observeExpenseSum(dayFrom, dayTo),
        repo.observeRecent(40),
        repo.observeCurrentLedger()
    ) { summary, today, recent, ledger ->
        val todayItems = recent.count { it.occurredAt >= dayFrom && it.occurredAt < dayTo }
        HomeUiState(
            monthExpense = summary.expense,
            monthIncome = summary.income,
            todayExpense = today,
            monthCount = summary.count,
            todayCount = todayItems,
            recent = recent,
            ledgerName = ledger?.name.orEmpty(),
            loaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    fun deleteRecord(id: Long) {
        viewModelScope.launch { repo.deleteRecord(id) }
    }

    /** 撤消最近一笔：首页长按金额时用得到 */
    fun undoLatest(onDone: (String) -> Unit) {
        viewModelScope.launch {
            val removed = repo.undoLatest()
            onDone(if (removed == null) "还没有可撤消的记录" else "已撤消「${removed.categoryName}」")
        }
    }

    fun refreshAnchor() {
        anchor.value = System.currentTimeMillis()
    }
}
