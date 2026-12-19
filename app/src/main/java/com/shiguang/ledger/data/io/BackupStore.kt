package com.shiguang.ledger.data.io

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.prefs.BackupPrefs
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 文件夹里的一份备份 */
data class BackupFile(
    val docId: String,
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    /** 自动备份（true）/ 手动备份（false），从文件名里读出来 */
    val isAuto: Boolean,
    /** 备份时间（文件名里的 yyyyMMdd-HHmm 按本地时区解析） */
    val timeMillis: Long,
    /** 账单笔数；没缓存时为 null */
    val recordCount: Int? = null
)

/**
 * 备份文件夹的读写。
 *
 * 用系统文件夹选择器（SAF）授权一次、长期记住，不申请存储权限。
 * 文件名是唯一的身份：`拾光账本-自动-20261216-2140.json` / `拾光账本-手动-20261205-0841.json`。
 * 列表只认这个格式，文件夹里用户自己的别的文件一律不碰。
 */
object BackupStore {

    private val NAME_REGEX = Regex("^拾光账本-(自动|手动)-(\\d{8})-(\\d{4})\\.json$")
    private val STAMP_FMT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm", Locale.CHINA)

    fun fileName(isAuto: Boolean, now: Long): String {
        val stamp = ATime.localDateTime(now).format(STAMP_FMT)
        return "拾光账本-${if (isAuto) "自动" else "手动"}-$stamp.json"
    }

    private fun parseTime(stamp: String): Long? = runCatching {
        LocalDateTime.parse(stamp, STAMP_FMT).atZone(ATime.zoneId()).toInstant().toEpochMilli()
    }.getOrNull()

    /** 列出文件夹里的备份，新 → 旧 */
    fun list(ctx: Context, treeUri: Uri): List<BackupFile> {
        val resolver = ctx.contentResolver
        val treeId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_SIZE
        )
        val out = ArrayList<BackupFile>()
        resolver.query(childrenUri, projection, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val docId = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                val m = NAME_REGEX.matchEntire(name) ?: continue
                val time = parseTime(m.groupValues[2] + "-" + m.groupValues[3]) ?: continue
                val size = if (c.isNull(2)) 0L else c.getLong(2)
                out.add(
                    BackupFile(
                        docId = docId,
                        uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId),
                        name = name,
                        sizeBytes = size,
                        isAuto = m.groupValues[1] == "自动",
                        timeMillis = time
                    )
                )
            }
        }
        return out.sortedByDescending { it.timeMillis }
    }

    /**
     * 写一份备份到文件夹根目录。同名文件（同一分钟重复备份）先删再建，保证文件名口径统一。
     * 写入失败返回 null；没有权限会抛 SecurityException，由调用方翻译成提示。
     */
    fun write(ctx: Context, treeUri: Uri, name: String, text: String): BackupFile? {
        val resolver = ctx.contentResolver
        val existing = runCatching { list(ctx, treeUri) }.getOrNull()?.firstOrNull { it.name == name }
        if (existing != null) runCatching { DocumentsContract.deleteDocument(resolver, existing.uri) }

        val parentUri = DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri)
        )
        val docUri = DocumentsContract.createDocument(resolver, parentUri, "application/json", name) ?: return null
        resolver.openOutputStream(docUri, "w")?.use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: return null

        val docId = runCatching { DocumentsContract.getDocumentId(docUri) }.getOrNull()
        return runCatching { list(ctx, treeUri) }.getOrNull()?.firstOrNull { it.docId == docId }
    }

    fun read(ctx: Context, uri: Uri): String? = runCatching {
        ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }?.let { String(it, Charsets.UTF_8) }
    }.getOrNull()

    fun delete(ctx: Context, uri: Uri): Boolean = runCatching {
        DocumentsContract.deleteDocument(ctx.contentResolver, uri)
    }.getOrDefault(false)

    /** 文件夹的展示名：Documents/拾光账本备份；拿不到路径就退回文档 id */
    fun folderLabel(treeUri: Uri): String {
        val id = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty()
        if (id.isBlank()) return "已选文件夹"
        val path = id.substringAfter(':', "")
        return when {
            path.isNotBlank() -> path
            id.startsWith("primary") -> "内部存储"
            else -> id
        }
    }
}

/** 备份相关的展示文案，页面和「我的」入口共用 */
object BackupText {

    /** 3 天前 / 2 小时前 / 刚刚；超过 30 天退回日期 */
    fun relative(ts: Long, now: Long = System.currentTimeMillis()): String {
        if (ts <= 0L) return ""
        val d = (now - ts).coerceAtLeast(0L)
        return when {
            d < 60_000L -> "刚刚"
            d < 3_600_000L -> "${d / 60_000L} 分钟前"
            d < 24 * 3_600_000L -> "${d / 3_600_000L} 小时前"
            d < 30 * 24 * 3_600_000L -> "${d / (24 * 3_600_000L)} 天前"
            else -> ATime.formatDay(ts)
        }
    }

    fun size(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${(bytes + 512L) / 1024L} KB"
        else -> String.format(Locale.CHINA, "%.1f MB", bytes / 1048576.0)
    }

    /** 列表里的时间：今天 21:40 / 昨天 21:40 / 12月16日 21:40 / 2025年12月16日 21:40 */
    fun fileTime(ts: Long, now: Long = System.currentTimeMillis()): String {
        val d = ATime.localDate(ts)
        val today = ATime.localDate(now)
        return when {
            d == today -> "今天 ${ATime.formatTime(ts)}"
            d == today.minusDays(1) -> "昨天 ${ATime.formatTime(ts)}"
            d.year == today.year -> "${ATime.formatDay(ts)} ${ATime.formatTime(ts)}"
            else -> "${ATime.formatDayFull(ts)} ${ATime.formatTime(ts)}"
        }
    }

    fun freqLabel(days: Int): String = when (days) {
        1 -> "每天"
        3 -> "每 3 天"
        7 -> "每周"
        30 -> "每月"
        else -> "每 $days 天"
    }

    /** 下次自动备份到期时间；没排过返回 0 */
    fun nextDue(cfg: BackupPrefs.BackupConfig): Long =
        if (cfg.lastAutoAt > 0L) cfg.lastAutoAt + cfg.frequencyDays * 24L * 3_600_000L else 0L

    /** 12 月 23 日（周三） */
    fun dueDate(ts: Long): String {
        val d = ATime.localDate(ts)
        val week = when (d.dayOfWeek.value) {
            1 -> "周一"; 2 -> "周二"; 3 -> "周三"; 4 -> "周四"; 5 -> "周五"; 6 -> "周六"; else -> "周日"
        }
        return "${d.monthValue} 月 ${d.dayOfMonth} 日（$week）"
    }

    fun folderLabel(folderUri: String): String =
        if (folderUri.isBlank()) "未选择 · 点这里挑个文件夹"
        else runCatching { BackupStore.folderLabel(Uri.parse(folderUri)) }.getOrDefault("已选文件夹")

    /** 「我的」页那一行右侧的状态文案 */
    fun entryText(cfg: BackupPrefs.BackupConfig, now: Long = System.currentTimeMillis()): String = when {
        cfg.autoEnabled && cfg.lastBackupAt > 0L -> "已开启 · ${relative(cfg.lastBackupAt, now)}"
        cfg.autoEnabled -> "已开启"
        cfg.lastBackupAt > 0L -> "上次 ${relative(cfg.lastBackupAt, now)}"
        else -> "未开启"
    }
}
