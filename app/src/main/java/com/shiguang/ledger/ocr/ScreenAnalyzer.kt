package com.shiguang.ledger.ocr

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import com.shiguang.ledger.data.RecordType
import com.shiguang.ledger.data.prefs.QuickPrefs
import com.shiguang.ledger.service.LedgerAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 一键记账的识别入口。
 *
 * 默认走 AI（模型擅长的是「这段文字是什么语义」，而这恰好是本地规则永远补不齐的部分：
 * 商户、商品、支付方式、分类）。
 *
 * 两条路线：
 * 1. **AI 优先**（默认）：读无障碍节点文字 → 文字太少就补一次截图 OCR → 文本路由交给模型；
 *    模型没给出金额/商户且允许上传截图时，再走视觉路由。全都失败才退回本地规则。
 * 2. **纯本地**（没填 API Key、或断网/超时）：原来的三级降级，保证任何时候都能记上账。
 *
 * 本地规则在 AI 路线里仍然有用：它的金额打分是专门为支付页调的，拿来做「模型把原价当实付」的
 * 交叉校验，并作为「本地初判」提示一并送给模型。
 */
object ScreenAnalyzer {

    /** 节点路径的置信度到这个数就不用再截图了（纯本地模式用） */
    private const val NODE_TRUSTED = 78

    /** 无障碍能读到的文字少于这么多块时，说明页面基本是画出来的（WebView / 小程序 / 防截屏前的降级），补一次 OCR */
    private const val MIN_TEXT_NODES = 6

    private const val OCR_MS = 2_500L
    private const val AI_TEXT_MS = 9_000L
    private const val AI_VISION_MS = 14_000L

    /** 排障用的日志开关：识别不准时改成 true，logcat 里能看到读到的每一块文字和坐标 */
    private const val DEBUG_LOG = false

    data class Result(
        val parsed: ParsedPayment?,
        /** 是否用了 OCR（用来在 UI 上标注「读的是截图」） */
        val usedOcr: Boolean,
        /** 人话的失败原因，null 表示没出错 */
        val failure: String? = null,
        /** 0 没用 AI / [AiRecognizer.MODE_TEXT] / [AiRecognizer.MODE_VISION] */
        val aiMode: Int = 0
    )

    private fun emptyParsed() = ParsedPayment(
        amountCents = null,
        merchant = null,
        occurredAt = System.currentTimeMillis(),
        sourceLabel = null,
        suggestCategory = null,
        type = RecordType.EXPENSE,
        confidence = 0,
        debug = "本地没认出来"
    )

    suspend fun analyze(ctx: Context): Result = withContext(Dispatchers.Default) {
        val svc = LedgerAccessibilityService.current()
            ?: return@withContext Result(null, false, "无障碍服务没开，读不到这一页")

        // 停在本账本自己的页面上时没什么可识别的，直接说清楚，
        // 免得白等一轮截图 + OCR（Compose 页面 OCR 特别费时间）
        if (runCatching { svc.activePackage() }.getOrNull() == svc.packageName) {
            return@withContext Result(null, false, "当前是本账本自己的页面，切到付款页再点")
        }

        val ai = runCatching { QuickPrefs.aiNow(ctx) }.getOrNull()
        val cfg = ai?.let { LlmClient.Cfg(it.baseUrl, it.apiKey, it.model, it.provider) }
        val aiOn = cfg?.ready == true
        val allowVision = ai?.vision == true

        val w = runCatching { svc.screenWidth() }.getOrDefault(0)
        val h = runCatching { svc.screenHeight() }.getOrDefault(0)

        val nodes = runCatching { svc.dumpNodes() }.getOrDefault(emptyList())
        val localParsed = if (nodes.isEmpty()) {
            null
        } else {
            runCatching { PaymentParser.parse(nodes, w, h) }.getOrNull()
        }
        if (DEBUG_LOG) {
            android.util.Log.d(
                "QuickOCR",
                "nodes=${nodes.size} w=$w h=$h amount=${localParsed?.amountCents} " +
                    "conf=${localParsed?.confidence} merchant=${localParsed?.merchant} why=${localParsed?.debug}"
            )
            nodes.take(60).forEach {
                android.util.Log.d("QuickOCR", "  [${it.top}-${it.bottom}] ${it.text}")
            }
        }

        if (!aiOn || cfg == null) {
            return@withContext analyzeLocal(svc, nodes, localParsed, w, h)
        }
        return@withContext analyzeWithAi(svc, cfg, nodes, localParsed, allowVision)
    }

    // ---------------- AI 优先 ----------------

    private suspend fun analyzeWithAi(
        svc: LedgerAccessibilityService,
        cfg: LlmClient.Cfg,
        nodes: List<UiNode>,
        localParsed: ParsedPayment?,
        allowVision: Boolean
    ): Result {
        var shot: Bitmap? = null
        var textNodes = nodes
        var usedOcr = false
        var failure: String? = null

        try {
            // 文字太少：页面基本是画出来的，补一次屏幕 OCR 给模型更完整的上下文
            if (textNodes.size < MIN_TEXT_NODES && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                shot = capture(svc)
                val ocrNodes = shot?.let { runCatching { MlKitOcr.recognize(it) }.getOrNull() }
                if (!ocrNodes.isNullOrEmpty()) {
                    textNodes = ocrNodes
                    usedOcr = true
                }
            }

            val base = localParsed ?: emptyParsed()
            val hint = AiRecognizer.hintOf(base, base.sourceLabel)

            var ai: AiRecognizer.AiResult? = if (textNodes.isNotEmpty()) {
                withTimeoutOrNull(AI_TEXT_MS) { AiRecognizer.byText(cfg, textNodes, hint) }
            } else null
            var mode = if (ai != null) AiRecognizer.MODE_TEXT else 0

            // 文本路线没给全（缺金额或缺商户）→ 允许的话看一眼截图，多模态补上
            val incomplete = ai == null || ai.amountCents == null || ai.merchant == null
            if (incomplete && allowVision && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                if (shot == null) shot = capture(svc)
                val img = shot
                if (img != null) {
                    val vision = withTimeoutOrNull(AI_VISION_MS) { AiRecognizer.byImage(cfg, img) }
                    if (vision != null) {
                        ai = AiRecognizer.combine(ai, vision)
                        mode = AiRecognizer.MODE_VISION
                        usedOcr = true
                    }
                }
            }

            if (ai != null) {
                val merged = AiRecognizer.merge(base, ai)
                if (merged.amountCents == null) {
                    failure = "模型没在这一页找到金额，手动填一下"
                }
                return Result(merged, usedOcr, failure, mode)
            }

            // 模型这条路彻底没通：退回本地结果，别让用户白点一次
            failure = when {
                localParsed?.amountCents != null -> null
                textNodes.isEmpty() -> "这一页读不到文字，也不让截屏（银行和支付页面常见的防截屏）"
                else -> "AI 这会儿没回话，先按本地识别的结果给你，金额填一下"
            }
            return Result(localParsed, usedOcr, failure, 0)
        } finally {
            runCatching { shot?.recycle() }
        }
    }

    private suspend fun capture(svc: LedgerAccessibilityService): Bitmap? =
        runCatching { withTimeoutOrNull(OCR_MS) { svc.captureScreen() } }.getOrNull()

    // ---------------- 纯本地（没填 Key 时的兜底） ----------------

    private suspend fun analyzeLocal(
        svc: LedgerAccessibilityService,
        nodes: List<UiNode>,
        nodeParsed: ParsedPayment?,
        w: Int,
        h: Int
    ): Result {
        var parsed: ParsedPayment? = nodeParsed
        var usedOcr = false
        var failure: String? = null
        var shot: Bitmap? = null

        val trusted = nodeParsed?.amountCents != null && nodeParsed.confidence >= NODE_TRUSTED
        if (trusted) return Result(nodeParsed, false, null)

        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                failure = if (nodeParsed?.amountCents == null) "Android 11 以下不支持截屏识别，金额得手动填" else null
                return Result(parsed, false, failure)
            }

            // 系统在某些状态下（连续截图太快、页面被标记防截屏）会既不回调成功也不回调失败，
            // 不设超时就会一路挂住，球一直转圈、确认卡永远不出来。
            shot = capture(svc)
            if (shot == null) {
                failure = if (nodeParsed?.amountCents == null)
                    "这一页读不到文字，也不让截屏（银行和支付页面常见的防截屏）" else null
                return Result(parsed, false, failure)
            }

            val ocrNodes = runCatching { MlKitOcr.recognize(shot) }.getOrNull().orEmpty()
            if (ocrNodes.isEmpty()) {
                failure = if (nodeParsed?.amountCents == null)
                    "截图里没读出文字，可能是图片页或纯图形界面" else null
                return Result(parsed, false, failure)
            }

            usedOcr = true
            val ocrParsed = runCatching { PaymentParser.parse(ocrNodes, w, h) }.getOrNull()
            when {
                ocrParsed == null || ocrParsed.amountCents == null -> {
                    failure = if (nodeParsed?.amountCents == null) "没在这一页找到金额" else null
                }
                nodeParsed == null || nodeParsed.amountCents == null -> {
                    parsed = ocrParsed
                    failure = null
                }
                else -> {
                    // 两路都有结果：取更有把握的那路，商户互补
                    parsed = if (ocrParsed.confidence >= nodeParsed.confidence) {
                        ocrParsed.copy(merchant = ocrParsed.merchant ?: nodeParsed.merchant)
                    } else {
                        nodeParsed.copy(merchant = nodeParsed.merchant ?: ocrParsed.merchant)
                    }
                    failure = null
                }
            }
            return Result(parsed, usedOcr, failure)
        } finally {
            runCatching { shot?.recycle() }
        }
    }
}
