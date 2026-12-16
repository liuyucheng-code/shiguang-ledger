package com.shiguang.ledger.ui.page.mine

import androidx.lifecycle.ViewModel
import com.shiguang.ledger.data.repo.ImportReport
import com.shiguang.ledger.data.repo.LedgerRepository

/**
 * 数据导入导出。文件读写（SAF 的 Uri）留给 UI 层，这里只管「内容 -> 内容」，
 * 这样这套编解码以后搬到桌面端 / 小程序也能直接复用。
 */
class DataTransferViewModel(private val repo: LedgerRepository) : ViewModel() {

    suspend fun recordCount(): Int = repo.recordCount()

    suspend fun csvText(): String = repo.exportCsv()

    suspend fun jsonText(): String = repo.exportBackupJson()

    /** 自动识别：以 { 开头按 JSON 备份，其余按 CSV */
    suspend fun importText(text: String): ImportReport {
        val t = text.removePrefix("\uFEFF").trim()
        if (t.isEmpty()) throw IllegalArgumentException("文件是空的")
        return if (t.startsWith("{")) {
            repo.importBackupJson(t)
        } else {
            repo.importCsvText(t)
        }
    }

    fun defaultFileName(ext: String): String =
        "拾光账本-${repo.exportFileStamp()}.$ext"

    /** 给用户看的结果文案 */
    fun reportText(report: ImportReport): String {
        val parts = ArrayList<String>(5)
        if (report.recordsAdded > 0) parts.add("新增 ${report.recordsAdded} 笔")
        if (report.duplicates > 0) parts.add("跳过 ${report.duplicates} 笔重复")
        if (report.failed > 0) parts.add("${report.failed} 行没读懂")
        if (report.ledgersAdded > 0) parts.add("新建 ${report.ledgersAdded} 个账本")
        if (report.categoriesAdded > 0) parts.add("新建 ${report.categoriesAdded} 个分类")
        if (report.accountsAdded > 0) parts.add("新建 ${report.accountsAdded} 个账户")
        if (parts.isEmpty()) return "文件里没有可用的账单"
        return parts.joinToString("，")
    }
}
