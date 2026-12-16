package com.shiguang.ledger.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** 设置页的偏好：字号、周起始日、隐藏金额。改完即生效，不设「保存」按钮 */
private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

object SettingsPrefs {

    private val K_FONT_SCALE = floatPreferencesKey("font_scale")
    private val K_WEEK_START = intPreferencesKey("week_start")
    private val K_HIDE_AMOUNT = booleanPreferencesKey("hide_amount")

    /** 周起始日沿用 java.time.DayOfWeek 的取值：1 = 周一，7 = 周日 */
    const val WEEK_MONDAY = 1
    const val WEEK_SUNDAY = 7

    /** 字号档位：倍数 + 名称。0.9 / 1.0 / 1.15 / 1.3 */
    val FONT_OPTIONS: List<Pair<Float, String>> = listOf(
        0.9f to "小",
        1.0f to "标准",
        1.15f to "大",
        1.3f to "特大"
    )

    data class Settings(
        /** 相对系统字号的倍率，1.0 为跟随系统 */
        val fontScale: Float = 1.0f,
        /** 1 = 周一，7 = 周日。默认周日，和原来的日历表头一致 */
        val weekStart: Int = WEEK_SUNDAY,
        /** 首页、账单金额显示 ****，点一下临时显示 */
        val hideAmount: Boolean = false
    )

    fun flow(ctx: Context): Flow<Settings> = ctx.settingsStore.data.map { p ->
        Settings(
            fontScale = (p[K_FONT_SCALE] ?: 1.0f).coerceIn(0.8f, 1.4f),
            weekStart = (p[K_WEEK_START] ?: WEEK_SUNDAY).takeIf { it == WEEK_MONDAY || it == WEEK_SUNDAY } ?: WEEK_SUNDAY,
            hideAmount = p[K_HIDE_AMOUNT] ?: false
        )
    }

    fun weekStartFlow(ctx: Context): Flow<Int> =
        flow(ctx).map { it.weekStart }.distinctUntilChanged()

    suspend fun setFontScale(ctx: Context, v: Float) =
        ctx.settingsStore.edit { it[K_FONT_SCALE] = v.coerceIn(0.8f, 1.4f) }

    suspend fun setWeekStart(ctx: Context, v: Int) =
        ctx.settingsStore.edit {
            it[K_WEEK_START] = if (v == WEEK_MONDAY) WEEK_MONDAY else WEEK_SUNDAY
        }

    suspend fun setHideAmount(ctx: Context, v: Boolean) =
        ctx.settingsStore.edit { it[K_HIDE_AMOUNT] = v }
}
