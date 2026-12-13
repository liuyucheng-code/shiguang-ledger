package com.shiguang.ledger.ui.page.record

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shiguang.ledger.data.Money
import com.shiguang.ledger.data.RecordSource
import com.shiguang.ledger.data.RecordType
import com.shiguang.ledger.data.entity.AccountEntity
import com.shiguang.ledger.data.entity.CategoryEntity
import com.shiguang.ledger.data.repo.LedgerRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class RecordViewModel(private val repo: LedgerRepository) : ViewModel() {

    var editingId by mutableStateOf(0L)
        private set

    var type by mutableStateOf(RecordType.EXPENSE)
        private set

    var amountText by mutableStateOf("0")
        private set

    var categoryId by mutableStateOf(0L)
        private set

    var accountId by mutableStateOf(0L)
        private set

    /** 备注：买了什么（商品名 / 消费内容） */
    var note by mutableStateOf("")
        private set

    /** 商户：钱付给谁。和备注分开存，列表标题显示商户 */
    var merchant by mutableStateOf("")
        private set

    var occurredAt by mutableStateOf(System.currentTimeMillis())
        private set

    var categories by mutableStateOf<List<CategoryEntity>>(emptyList())
        private set

    var accounts by mutableStateOf<List<AccountEntity>>(emptyList())
        private set

    var initialized by mutableStateOf(false)
        private set

    private val typeFlow = MutableStateFlow(RecordType.EXPENSE)

    val isEditing: Boolean get() = editingId != 0L

    private val parsedCents: Long? get() = Money.parseInput(amountText)

    val canSave: Boolean
        get() = (parsedCents ?: 0L) > 0L && categoryId != 0L && accountId != 0L

    init {
        viewModelScope.launch {
            typeFlow.flatMapLatest { repo.observeCategories(it) }.collect { list ->
                categories = list
                // 分类列表变了（切换支出/收入）就校正当前选中项
                if (list.none { it.id == categoryId }) {
                    categoryId = list.firstOrNull()?.id ?: 0L
                }
            }
        }
        viewModelScope.launch {
            repo.observeAccounts().collect { list ->
                accounts = list
                if (list.none { it.id == accountId }) {
                    accountId = list.firstOrNull()?.id ?: 0L
                }
                if (!initialized) {
                    viewModelScope.launch { repo.seedIfEmpty() }
                    initialized = true
                }
            }
        }
    }

    fun loadForEdit(id: Long) {
        if (id == 0L) return
        viewModelScope.launch {
            val r = repo.findRecord(id) ?: return@launch
            editingId = r.id
            type = r.type
            typeFlow.value = r.type
            amountText = Money.toInput(r.amountCents)
            categoryId = r.categoryId
            accountId = r.accountId
            note = r.note
            merchant = r.merchant ?: ""
            occurredAt = r.occurredAt
        }
    }

    fun switchType(newType: Int) {
        if (type == newType) return
        type = newType
        typeFlow.value = newType
        categoryId = 0L
    }

    fun selectCategory(id: Long) {
        categoryId = id
    }

    fun selectAccount(id: Long) {
        accountId = id
    }

    fun updateNote(text: String) {
        note = text.take(50)
    }

    fun updateMerchant(text: String) {
        merchant = text.take(30)
    }

    fun updateTime(millis: Long) {
        occurredAt = millis
    }

    fun onKey(char: Char) {
        val cur = amountText
        amountText = when {
            char == '.' -> if (cur.contains('.')) cur else if (cur.isEmpty()) "0." else "$cur."
            else -> {
                if (cur == "0") char.toString()
                else if (cur.contains('.') && cur.substringAfter('.').length >= 2) cur
                else if (!cur.contains('.') && cur.length >= 7) cur
                else cur + char
            }
        }
    }

    fun onBackspace() {
        amountText = when {
            amountText.length <= 1 -> "0"
            else -> amountText.dropLast(1).ifEmpty { "0" }
        }
    }

    fun save(onResult: (ok: Boolean, message: String) -> Unit) {
        val cents = parsedCents
        if (cents == null || cents <= 0L) {
            onResult(false, "金额还没填")
            return
        }
        if (categoryId == 0L) {
            onResult(false, "选一个分类")
            return
        }
        if (accountId == 0L) {
            onResult(false, "选一个账户")
            return
        }
        viewModelScope.launch {
            if (isEditing) {
                val old = repo.findRecord(editingId)
                if (old == null) {
                    onResult(false, "这笔记录已经不在了")
                    return@launch
                }
                repo.updateRecord(
                    old.copy(
                        amountCents = cents,
                        type = type,
                        categoryId = categoryId,
                        accountId = accountId,
                        note = note.trim(),
                        merchant = merchant.trim().takeIf { it.isNotEmpty() },
                        occurredAt = occurredAt
                    )
                )
                onResult(true, "改好了")
            } else {
                repo.addRecord(
                    amountCents = cents,
                    type = type,
                    categoryId = categoryId,
                    accountId = accountId,
                    note = note.trim(),
                    occurredAt = occurredAt,
                    source = RecordSource.MANUAL,
                    merchant = merchant.trim().takeIf { it.isNotEmpty() }
                )
                onResult(true, "记下了 ${Money.format(cents)} 元")
            }
        }
    }

    fun delete(onResult: (Boolean) -> Unit) {
        val id = editingId
        if (id == 0L) { onResult(false); return }
        viewModelScope.launch {
            repo.deleteRecord(id)
            onResult(true)
        }
    }
}
