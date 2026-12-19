package com.shiguang.ledger.ui.page.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shiguang.ledger.LedgerApp
import com.shiguang.ledger.data.io.BackupFile
import com.shiguang.ledger.data.io.BackupOutcome
import com.shiguang.ledger.data.prefs.BackupPrefs
import com.shiguang.ledger.data.repo.ImportReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BackupUiState(
    val config: BackupPrefs.BackupConfig = BackupPrefs.BackupConfig(),
    val files: List<BackupFile> = emptyList(),
    /** 立即备份 / 恢复 / 删除 进行中，按钮与操作置灰 */
    val working: Boolean = false,
    val loaded: Boolean = false
)

class BackupViewModel(private val app: LedgerApp) : ViewModel() {

    private val manager = app.backup
    private val files = MutableStateFlow<List<BackupFile>>(emptyList())
    private val working = MutableStateFlow(false)
    private val loaded = MutableStateFlow(false)
    private val configFlow = BackupPrefs.flow(app)

    val state: StateFlow<BackupUiState> = combine(configFlow, files, working, loaded) { cfg, list, busy, done ->
        BackupUiState(config = cfg, files = list, working = busy, loaded = done)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BackupUiState()
    )

    init {
        // 文件夹换了、刚备份完（含自动备份），列表跟着重查
        viewModelScope.launch {
            configFlow.map { it.folderUri to it.lastBackupAt }.distinctUntilChanged().collect { refresh() }
        }
    }

    suspend fun refresh() {
        val list = withContext(Dispatchers.IO) {
            runCatching { manager.list() }.getOrDefault(emptyList())
        }
        files.value = list
        loaded.value = true
    }

    /** 手动备份一份，返回给用户看的提示 */
    suspend fun backupNow(): String {
        working.value = true
        val out = withContext(Dispatchers.IO) { manager.backupNow(isAuto = false) }
        working.value = false
        refresh()
        return when (out) {
            is BackupOutcome.Ok -> "已备份 · ${out.recordCount} 笔"
            is BackupOutcome.Failed -> out.message
        }
    }

    /** 恢复一份备份，返回结果文案 */
    suspend fun restore(file: BackupFile): String {
        working.value = true
        val res = withContext(Dispatchers.IO) { runCatching { manager.restore(file) } }
        working.value = false
        return res.fold(
            onSuccess = { restoreText(it) },
            onFailure = { it.message ?: "恢复失败" }
        )
    }

    suspend fun delete(file: BackupFile): String {
        val ok = withContext(Dispatchers.IO) {
            runCatching { manager.delete(file) }.getOrDefault(false)
        }
        refresh()
        return if (ok) "已删除这份备份" else "删除失败，可能没有权限"
    }

    suspend fun setAutoEnabled(on: Boolean) = BackupPrefs.setAutoEnabled(app, on)

    suspend fun setFrequencyDays(days: Int) = BackupPrefs.setFrequencyDays(app, days)

    suspend fun setKeepCount(keep: Int) = BackupPrefs.setKeepCount(app, keep)

    suspend fun setFolder(uri: String) = BackupPrefs.setFolderUri(app, uri)

    /** 已恢复 1,271 笔，新增 12 笔，跳过 1,259 笔重复 */
    private fun restoreText(r: ImportReport): String {
        val total = r.recordsAdded + r.duplicates
        val parts = ArrayList<String>(6)
        parts.add("已恢复 $total 笔")
        if (r.recordsAdded > 0) parts.add("新增 ${r.recordsAdded} 笔")
        if (r.duplicates > 0) parts.add("跳过 ${r.duplicates} 笔重复")
        if (r.failed > 0) parts.add("${r.failed} 行没读懂")
        if (r.ledgersAdded > 0) parts.add("新建 ${r.ledgersAdded} 个账本")
        if (r.categoriesAdded > 0) parts.add("新建 ${r.categoriesAdded} 个分类")
        if (r.accountsAdded > 0) parts.add("新建 ${r.accountsAdded} 个账户")
        return parts.joinToString("，")
    }
}
