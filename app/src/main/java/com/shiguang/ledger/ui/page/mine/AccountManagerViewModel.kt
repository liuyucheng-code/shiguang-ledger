package com.shiguang.ledger.ui.page.mine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shiguang.ledger.data.dao.AccountStat
import com.shiguang.ledger.data.repo.LedgerRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class AccountManagerState(
    val accounts: List<AccountStat> = emptyList(),
    val loaded: Boolean = false
) {
    val totalBalanceCents: Long get() = accounts.sumOf { it.balanceCents }
    val totalRecords: Int get() = accounts.sumOf { it.recordCount }
}

class AccountManagerViewModel(private val repo: LedgerRepository) : ViewModel() {

    val state: StateFlow<AccountManagerState> = repo.observeAccountStats()
        .map { AccountManagerState(accounts = it, loaded = true) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AccountManagerState()
        )

    /** 保存成功返回 null，失败返回给用户看的提示文案 */
    suspend fun save(
        id: Long,
        name: String,
        emoji: String,
        type: Int,
        initialCents: Long
    ): String? = runCatching {
        repo.saveAccount(id, name, emoji, type, initialCents)
    }.fold(onSuccess = { null }, onFailure = { it.message ?: "保存失败" })

    suspend fun delete(id: Long): String? = runCatching {
        repo.deleteAccount(id)
    }.fold(onSuccess = { null }, onFailure = { it.message ?: "删除失败" })
}
