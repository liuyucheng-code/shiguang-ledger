package com.shiguang.ledger.ui.page.mine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shiguang.ledger.data.RecordType
import com.shiguang.ledger.data.dao.CategoryStat
import com.shiguang.ledger.data.repo.LedgerRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class CategoryManagerState(
    val type: Int = RecordType.EXPENSE,
    val items: List<CategoryStat> = emptyList(),
    val loaded: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryManagerViewModel(private val repo: LedgerRepository) : ViewModel() {

    private val typeFlow = MutableStateFlow(RecordType.EXPENSE)

    fun switchType(type: Int) {
        typeFlow.value = type
    }

    val state: StateFlow<CategoryManagerState> = typeFlow
        .flatMapLatest { type ->
            repo.observeCategoryStats(type).map { items ->
                CategoryManagerState(type = type, items = items, loaded = true)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CategoryManagerState()
        )

    suspend fun save(id: Long, name: String, emoji: String, type: Int): String? = runCatching {
        repo.saveCategory(id, name, emoji, type)
    }.fold(onSuccess = { null }, onFailure = { it.message ?: "保存失败" })

    suspend fun delete(id: Long): String? = runCatching {
        repo.deleteCategory(id)
    }.fold(onSuccess = { null }, onFailure = { it.message ?: "删除失败" })
}
