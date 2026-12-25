package com.shiguang.ledger.data.prefs

import android.content.Context
import com.shiguang.ledger.ocr.AiProviders
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** 一键记账的本地配置，全部走 DataStore，不占数据库 */
private val Context.quickStore: DataStore<Preferences> by preferencesDataStore(name = "quick_record")

object QuickPrefs {

    private val K_ENABLED = booleanPreferencesKey("enabled")
    private val K_STYLE = intPreferencesKey("style")
    private val K_ALPHA = floatPreferencesKey("alpha")
    private val K_SIZE = intPreferencesKey("size")
    private val K_EDGE = booleanPreferencesKey("edge_hide")
    private val K_POS_Y = intPreferencesKey("pos_y")
    private val K_SIDE = intPreferencesKey("side")
    private val K_VIBRATE = booleanPreferencesKey("vibrate")

    // ---- AI 识别 ----
    private val K_AI_ON = booleanPreferencesKey("ai_on")
    private val K_AI_KEY = stringPreferencesKey("ai_key")
    private val K_AI_BASE = stringPreferencesKey("ai_base")
    private val K_AI_MODEL = stringPreferencesKey("ai_model")
    private val K_AI_VISION = booleanPreferencesKey("ai_vision")
    private val K_AI_PROVIDER = stringPreferencesKey("ai_provider")

    /** 悬浮球外观与行为 */
    data class Ball(
        val enabled: Boolean = false,
        /** 0 圆球 / 1 便签 / 2 光点 / 3 极简 */
        val style: Int = 0,
        val alpha: Float = 0.92f,
        /** 0 小 / 1 中 / 2 大 */
        val size: Int = 1,
        val edgeHide: Boolean = true,
        /** 上次停靠的 y，-1 表示用默认位置 */
        val posY: Int = -1,
        /** 0 靠左 / 1 靠右 */
        val side: Int = 1,
        val vibrate: Boolean = true
    )

    fun flow(ctx: Context): Flow<Ball> = ctx.quickStore.data.map { p ->
        Ball(
            enabled = p[K_ENABLED] ?: false,
            style = p[K_STYLE] ?: 0,
            alpha = p[K_ALPHA] ?: 0.92f,
            size = p[K_SIZE] ?: 1,
            edgeHide = p[K_EDGE] ?: true,
            posY = p[K_POS_Y] ?: -1,
            side = p[K_SIDE] ?: 1,
            vibrate = p[K_VIBRATE] ?: true
        )
    }

    suspend fun setEnabled(ctx: Context, v: Boolean) =
        ctx.quickStore.edit { it[K_ENABLED] = v }

    suspend fun setStyle(ctx: Context, v: Int) =
        ctx.quickStore.edit { it[K_STYLE] = v }

    suspend fun setAlpha(ctx: Context, v: Float) =
        ctx.quickStore.edit { it[K_ALPHA] = v.coerceIn(0.25f, 1f) }

    suspend fun setSize(ctx: Context, v: Int) =
        ctx.quickStore.edit { it[K_SIZE] = v }

    suspend fun setEdgeHide(ctx: Context, v: Boolean) =
        ctx.quickStore.edit { it[K_EDGE] = v }

    suspend fun setVibrate(ctx: Context, v: Boolean) =
        ctx.quickStore.edit { it[K_VIBRATE] = v }

    /** 悬浮球拖动结束后记住位置，下次还在原地 */
    suspend fun savePlace(ctx: Context, y: Int, side: Int) =
        ctx.quickStore.edit {
            it[K_POS_Y] = y
            it[K_SIDE] = side
        }

    // ---------------- AI 识别 ----------------

    /**
     * AI 识别的配置。默认厂商是 DeepSeek（OpenAI 兼容接口），
     * 可切换通义千问 / Kimi / 智谱 GLM / 硅基流动 / 自定义，见 [AiProviders]。
     */
    data class Ai(
        /**
         * 默认开启：本地那套规则认不出商户/商品/支付方式，实测准确率不够用，
         * 所以识别一律先交给模型；没填 Key 时自动退回本地规则，不影响记账。
         */
        val enabled: Boolean = true,
        val apiKey: String = "",
        /** 不带 /chat/completions 的那一段，例如 https://api.deepseek.com */
        val baseUrl: String = "https://api.deepseek.com",
        val model: String = "deepseek-flash",
        /** 允许把截图上传给模型做兜底（纯文字读不出来时才用） */
        val vision: Boolean = true,
        /** 厂商 id（AiProviders），默认 DeepSeek */
        val provider: String = AiProviders.DEEPSEEK.id
    ) {
        val ready: Boolean
            get() = enabled && apiKey.isNotBlank() && baseUrl.isNotBlank() && model.isNotBlank()
    }

    fun aiFlow(ctx: Context): Flow<Ai> = ctx.quickStore.data.map { p ->
        val base = p[K_AI_BASE] ?: "https://api.deepseek.com"
        Ai(
            enabled = p[K_AI_ON] ?: true,
            apiKey = p[K_AI_KEY] ?: "",
            baseUrl = base,
            model = p[K_AI_MODEL] ?: "deepseek-flash",
            vision = p[K_AI_VISION] ?: true,
            // 老版本没存过厂商，按接口地址认；认不出就是 DeepSeek
            provider = p[K_AI_PROVIDER] ?: AiProviders.detect(base).id
        )
    }

    suspend fun aiNow(ctx: Context): Ai = aiFlow(ctx).first()

    suspend fun setAiEnabled(ctx: Context, v: Boolean) =
        ctx.quickStore.edit { it[K_AI_ON] = v }

    suspend fun setAiKey(ctx: Context, v: String) =
        ctx.quickStore.edit { it[K_AI_KEY] = v.trim() }

    suspend fun setAiBase(ctx: Context, v: String) =
        ctx.quickStore.edit {
            it[K_AI_BASE] = v.trim().trimEnd('/').ifBlank { "https://api.deepseek.com" }
        }

    suspend fun setAiModel(ctx: Context, v: String) =
        ctx.quickStore.edit { it[K_AI_MODEL] = v.trim().ifBlank { "deepseek-flash" } }

    suspend fun setAiVision(ctx: Context, v: Boolean) =
        ctx.quickStore.edit { it[K_AI_VISION] = v }

    /** 换厂商：记下厂商 id，同时把接口地址和模型换成该厂商的默认值（自定义则清空） */
    suspend fun setAiProvider(ctx: Context, id: String) {
        val p = AiProviders.byId(id)
        ctx.quickStore.edit {
            it[K_AI_PROVIDER] = p.id
            it[K_AI_BASE] = p.baseUrl
            it[K_AI_MODEL] = p.defaultModel
        }
    }
}
