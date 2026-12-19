package com.shiguang.ledger.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 备份与同步的偏好：自动备份开关、频率、保留份数、备份文件夹（SAF tree uri）、上次备份时间 */
private val Context.backupStore: DataStore<Preferences> by preferencesDataStore(name = "backup")

object BackupPrefs {

    private val K_AUTO = booleanPreferencesKey("auto_enabled")
    private val K_FREQ = intPreferencesKey("frequency_days")
    private val K_KEEP = intPreferencesKey("keep_count")
    private val K_FOLDER = stringPreferencesKey("folder_uri")
    private val K_LAST_AUTO = longPreferencesKey("last_auto_at")
    private val K_LAST_BACKUP = longPreferencesKey("last_backup_at")
    private val K_COUNTS = stringSetPreferencesKey("record_counts")

    /** 频率档位：间隔天数 + 文案。默认每周 */
    val FREQ_OPTIONS: List<Pair<Int, String>> = listOf(
        1 to "每天",
        3 to "每 3 天",
        7 to "每周",
        30 to "每月"
    )
    val KEEP_OPTIONS: List<Int> = listOf(3, 5, 10)
    const val DEFAULT_FREQ = 7
    const val DEFAULT_KEEP = 5

    data class BackupConfig(
        val autoEnabled: Boolean = false,
        val frequencyDays: Int = DEFAULT_FREQ,
        /** 自动备份保留最近几份（只清自动备份，手动的不动） */
        val keepCount: Int = DEFAULT_KEEP,
        /** 用户选的备份文件夹（SAF tree uri），空 = 还没选 */
        val folderUri: String = "",
        /** 上一次自动备份的时间；也用来算下次到期。0 = 还没排过 */
        val lastAutoAt: Long = 0L,
        /** 上一次成功备份（手动或自动）的时间，只用于展示「上次备份」 */
        val lastBackupAt: Long = 0L,
        /** 备份文件名 -> 账单笔数，避免每次列表都把文件读一遍 */
        val recordCounts: Map<String, Int> = emptyMap()
    )

    fun flow(ctx: Context): Flow<BackupConfig> = ctx.backupStore.data.map { p ->
        BackupConfig(
            autoEnabled = p[K_AUTO] ?: false,
            frequencyDays = (p[K_FREQ] ?: DEFAULT_FREQ).takeIf { d -> FREQ_OPTIONS.any { it.first == d } } ?: DEFAULT_FREQ,
            keepCount = (p[K_KEEP] ?: DEFAULT_KEEP).takeIf { it in KEEP_OPTIONS } ?: DEFAULT_KEEP,
            folderUri = p[K_FOLDER].orEmpty(),
            lastAutoAt = p[K_LAST_AUTO] ?: 0L,
            lastBackupAt = p[K_LAST_BACKUP] ?: 0L,
            recordCounts = p[K_COUNTS].orEmpty().mapNotNull { s ->
                val i = s.lastIndexOf('|')
                if (i <= 0) null else s.substring(i + 1).toIntOrNull()?.let { s.substring(0, i) to it }
            }.toMap()
        )
    }

    /**
     * 开关自动备份。第一次开启时把 lastAutoAt 记成现在，
     * 这样「下次自动备份」是从开启那一刻往后算一个周期，而不是立刻补跑。
     */
    suspend fun setAutoEnabled(ctx: Context, on: Boolean, now: Long = System.currentTimeMillis()) =
        ctx.backupStore.edit { p ->
            p[K_AUTO] = on
            if (on && (p[K_LAST_AUTO] ?: 0L) == 0L) p[K_LAST_AUTO] = now
        }

    suspend fun setFrequencyDays(ctx: Context, days: Int) =
        ctx.backupStore.edit { p ->
            if (FREQ_OPTIONS.any { it.first == days }) p[K_FREQ] = days
        }

    suspend fun setKeepCount(ctx: Context, keep: Int) =
        ctx.backupStore.edit { p ->
            if (keep in KEEP_OPTIONS) p[K_KEEP] = keep
        }

    suspend fun setFolderUri(ctx: Context, uri: String) =
        ctx.backupStore.edit { p ->
            p[K_FOLDER] = uri
        }

    /** 备份成功：更新上次备份时间、自动备份时间，并记下这份文件的笔数 */
    suspend fun markBackupDone(ctx: Context, isAuto: Boolean, now: Long, fileName: String, recordCount: Int) =
        ctx.backupStore.edit { p ->
            p[K_LAST_BACKUP] = now
            if (isAuto) p[K_LAST_AUTO] = now
            val set = p[K_COUNTS].orEmpty().filterNot { it.substringBefore('|') == fileName }.toMutableSet()
            set.add("$fileName|$recordCount")
            p[K_COUNTS] = set
        }

    /** 批量缓存笔数（列表刷新时补算用） */
    suspend fun putCounts(ctx: Context, counts: Map<String, Int>) =
        ctx.backupStore.edit { p ->
            if (counts.isEmpty()) return@edit
            val set = p[K_COUNTS].orEmpty().filterNot { it.substringBefore('|') in counts.keys }.toMutableSet()
            counts.forEach { (name, n) -> set.add("$name|$n") }
            p[K_COUNTS] = set
        }

    suspend fun removeCount(ctx: Context, fileName: String) =
        ctx.backupStore.edit { p ->
            p[K_COUNTS] = p[K_COUNTS].orEmpty().filterNot { it.substringBefore('|') == fileName }.toSet()
        }
}
