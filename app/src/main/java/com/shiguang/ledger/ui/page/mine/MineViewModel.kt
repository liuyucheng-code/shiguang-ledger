package com.shiguang.ledger.ui.page.mine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shiguang.ledger.data.repo.LedgerRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class MineUiState(
    val totalRecords: Int = 0,
    val totalDays: Int = 0,
    val streak: Int = 0,
    val accountCount: Int = 0,
    val categoryCount: Int = 0,
    val loaded: Boolean = false
)

class MineViewModel(private val repo: LedgerRepository) : ViewModel() {

    val state: StateFlow<MineUiState> = combine(
        repo.observeTotalCount(),
        repo.observeDistinctDays(),
        repo.observeAccounts(),
        repo.observeCategories()
    ) { count, days, accounts, categories ->
        MineUiState(
            totalRecords = count,
            totalDays = days.size,
            streak = calcStreak(days),
            accountCount = accounts.size,
            categoryCount = categories.size,
            loaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MineUiState()
    )

    /**
     * 连续记账天数：从今天往回数；今天还没记就从昨天开始数，
     * 这样早上打开 app 不会看到「连续 0 天」把昨天断掉。
     */
    private fun calcStreak(descDays: List<String>): Int {
        if (descDays.isEmpty()) return 0
        val set = descDays.toHashSet()
        var cursor = LocalDate.now()
        if (!set.contains(cursor.toString())) cursor = cursor.minusDays(1)
        var n = 0
        while (set.contains(cursor.toString())) {
            n++
            cursor = cursor.minusDays(1)
        }
        return n
    }
}
