package com.shiguang.ledger.data.io

import android.content.Context
import android.net.Uri
import com.shiguang.ledger.data.prefs.BackupPrefs
import com.shiguang.ledger.data.repo.ImportReport
import com.shiguang.ledger.data.repo.LedgerRepository
import kotlinx.coroutines.flow.first

sealed interface BackupOutcome {
    data class Ok(val file: BackupFile, val recordCount: Int) : BackupOutcome
    data class Failed(val message: String) : BackupOutcome
}

/**
 * 备份的编排：导出（复用 JSON 完整备份）、清理旧自动备份、恢复（合并导入）、
 * 以及「到点后打开 App 补跑一次」的自动备份检查。
 *
 * 不常驻后台：自动备份只在 App 回到前台时检查（MainActivity.onResume -> maybeAutoBackup），
 * 距上次自动备份超过设定间隔才真的跑，平时只是一次 DataStore 读。
 */
class BackupManager(private val ctx: Context, private val repo: LedgerRepository) {

    private suspend fun config(): BackupPrefs.BackupConfig = BackupPrefs.flow(ctx).first()

    private fun treeOf(cfg: BackupPrefs.BackupConfig): Uri? =
        cfg.folderUri.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }

    /** 列出文件夹里的备份（新 → 旧）；没缓存笔数的顺手读文件补上 */
    suspend fun list(): List<BackupFile> {
        val tree = treeOf(config()) ?: return emptyList()
        val files = runCatching { BackupStore.list(ctx, tree) }.getOrElse { return emptyList() }
        if (files.none { it.recordCount == null }) return files
        val counts = HashMap<String, Int>()
        val filled = files.map { f ->
            if (f.recordCount != null) f else {
                val n: Int? = runCatching {
                    val text = BackupStore.read(ctx, f.uri) ?: throw IllegalStateException("读不出来")
                    LedgerBackupCodec.decode(text).records.size
                }.getOrNull()
                if (n != null) counts[f.name] = n
                f.copy(recordCount = n)
            }
        }
        if (counts.isNotEmpty()) BackupPrefs.putCounts(ctx, counts)
        return filled
    }

    /** 立即备份一份。手动备份不受自动备份开关影响，也不触发旧份数清理 */
    suspend fun backupNow(isAuto: Boolean): BackupOutcome {
        val cfg = config()
        val tree = treeOf(cfg) ?: return BackupOutcome.Failed("还没选备份文件夹")
        val backup = runCatching { repo.exportBackup() }.getOrElse {
            return BackupOutcome.Failed("读取账本失败")
        }
        val now = System.currentTimeMillis()
        val name = BackupStore.fileName(isAuto, now)
        val file = try {
            BackupStore.write(ctx, tree, name, LedgerBackupCodec.encode(backup))
        } catch (e: SecurityException) {
            return BackupOutcome.Failed("备份文件夹没有访问权限，请重新选择")
        } catch (e: Exception) {
            return BackupOutcome.Failed(e.message ?: "写入失败，换个文件夹再试")
        } ?: return BackupOutcome.Failed("写入失败，换个文件夹再试")

        if (isAuto) pruneAuto(tree, cfg.keepCount)
        BackupPrefs.markBackupDone(ctx, isAuto, now, file.name, backup.records.size)
        return BackupOutcome.Ok(file, backup.records.size)
    }

    /** 自动备份超过保留份数时，删掉最旧的；手动备份不动 */
    private suspend fun pruneAuto(tree: Uri, keep: Int) {
        val autos = runCatching { BackupStore.list(ctx, tree) }.getOrNull()?.filter { it.isAuto } ?: return
        autos.drop(keep).forEach { old ->
            if (BackupStore.delete(ctx, old.uri)) BackupPrefs.removeCount(ctx, old.name)
        }
    }

    suspend fun delete(file: BackupFile): Boolean {
        val ok = BackupStore.delete(ctx, file.uri)
        if (ok) BackupPrefs.removeCount(ctx, file.name)
        return ok
    }

    /** 恢复：合并 + 按笔去重，不删现有账单 */
    suspend fun restore(file: BackupFile): ImportReport {
        val text = BackupStore.read(ctx, file.uri)
            ?: throw IllegalArgumentException("文件读不出来，可能没有访问权限")
        return repo.importBackupJson(text)
    }

    /** App 回到前台时调用：开了自动备份、到点了才真的跑。跑了返回结果，否则 null */
    suspend fun maybeAutoBackup(): BackupOutcome.Ok? {
        val cfg = config()
        if (!cfg.autoEnabled || cfg.folderUri.isBlank()) return null
        val now = System.currentTimeMillis()
        val interval = cfg.frequencyDays * 24L * 3_600_000L
        // lastAutoAt == 0 说明从没排过（理论上开关打开时已记），按已到期处理，补一份
        if (cfg.lastAutoAt > 0L && now - cfg.lastAutoAt < interval) return null
        return backupNow(isAuto = true) as? BackupOutcome.Ok
    }
}
