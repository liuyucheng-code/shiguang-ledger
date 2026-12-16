package com.shiguang.ledger.ui.page.mine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shiguang.ledger.data.dao.LedgerStat
import com.shiguang.ledger.data.repo.LedgerRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class LedgerManagerState(
    val ledgers: List<LedgerStat> = emptyList(),
    val currentId: Long = 0L,
    val loaded: Boolean = false
) {
    val current: LedgerStat? get() = ledgers.firstOrNull { it.id == currentId }
    val currentRecordCount: Int get() = current?.recordCount ?: 0
    val totalRecords: Int get() = ledgers.sumOf { it.recordCount }
    val canDelete: Boolean get() = ledgers.size > 1
}

class LedgerManagerViewModel(private val repo: LedgerRepository) : ViewModel() {

    val state: StateFlow<LedgerManagerState> = combine(
        repo.observeLedgerStats(),
        repo.observeCurrentLedger()
    ) { list, current ->
        LedgerManagerState(ledgers = list, currentId = current?.id ?: 0L, loaded = true)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LedgerManagerState()
    )

    /** 下面几个都是：成功返回 null，失败返回给用户看的提示文案 */
    suspend fun switch(id: Long): String? = runCatching {
        repo.switchLedger(id)
    }.fold(onSuccess = { null }, onFailure = { it.message ?: "切换失败" })

    suspend fun create(name: String, emoji: String): String? = runCatching {
        repo.createLedger(name, emoji)
    }.fold(onSuccess = { null }, onFailure = { it.message ?: "新建失败" })

    suspend fun update(id: Long, name: String, emoji: String): String? = runCatching {
        repo.updateLedger(id, name, emoji)
    }.fold(onSuccess = { null }, onFailure = { it.message ?: "保存失败" })

    suspend fun delete(id: Long): String? = runCatching {
        repo.deleteLedger(id)
    }.fold(onSuccess = { null }, onFailure = { it.message ?: "删除失败" })
}
