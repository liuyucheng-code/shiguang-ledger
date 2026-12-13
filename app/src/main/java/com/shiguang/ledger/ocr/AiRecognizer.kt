package com.shiguang.ledger.ocr

import android.graphics.Bitmap
import android.util.Base64
import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.RecordType
import com.shiguang.ledger.data.SeedData
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime

/**
 * 让模型把「一堆页面文字」变成一笔账。
 *
 * 为什么是文本优先：金额靠位置和字号就能认出来，真正认不出的是商户和分类——那是**语义**问题，
 * 不是规则能穷举的。文本路由把已经读到的文字连同纵坐标发过去，一单 1k token 上下，
 * 又快又便宜，也不必上传截图。只有连文字都读不到（纯图页面、防截屏）才动截图。
 */
object AiRecognizer {

    /** 模型给出的结论，字段全是可空的：宁可留空，也不要它编 */
    data class AiResult(
        val amountCents: Long? = null,
        val merchant: String? = null,
        val type: Int? = null,
        val category: String? = null,
        val occurredAt: Long? = null,
        val reason: String? = null,
        /** 备注：商品名 / 消费内容，和商户分开 */
        val note: String? = null,
        /** 支付方式：微信 / 支付宝 / 银行卡 / 云闪付 / 现金 */
        val payMethod: String? = null
    )

    private val EXPENSE_CATS = SeedData.expenseCategories.map { it.first }
    private val INCOME_CATS = SeedData.incomeCategories.map { it.first }

    /** 一次识别用的是哪条路，确认卡上要标出来 */
    const val MODE_TEXT = 1
    const val MODE_VISION = 2

    // ---------------- 提示词 ----------------

    private fun systemPrompt(): String {
        val exp = EXPENSE_CATS.joinToString("、")
        val inc = INCOME_CATS.joinToString("、")
        return """
            你是记账助手。用户会给你一个手机支付/订单页面读到的内容，里面混着标题、按钮、单号、时间、
            优惠说明等等噪声。请把这一笔账的字段读出来。
            只输出一个 json 对象，不要输出 json 以外的任何字符。格式样例：
            {"amount": 26.5, "merchant": "九牧五金建材旗舰店", "item": "全铜角阀 4分", "type": "expense", "category": "日用", "pay": "微信", "time": "2026-12-06 16:25", "reason": "实付 ¥26.5"}

            字段规则：
            - amount：这一单实际付出去的钱，纯数字。
              · 页面写着「实付款 / 实付 / 实际付款 / 应付 / 支付金额 / 付款金额 / 订单金额 / 合计 / 到手价」
                时，取紧跟在它后面那个数（一般也是整页最显眼的数字）。
              · 「原价 / 划线价 / 商品总价 / 总价 / 优惠 / 立减 / 券后价 / 满减 / 运费 / 运费险 /
                红包 / 余额 / 积分抵扣 / 单号 / 卡号尾号 / 数量 / 件数」后面跟的数都不是实付。
              · 电商订单页（淘宝、天猫、京东、拼多多）尤其注意：单价 × 数量 − 优惠 + 运费 才是实付，
                页面上只要有「实付款」就只认那一个，别拿商品标价或原价。
              · 形如「¥199 − ¥20」的，取相减后的净额。
              · 真的没有就 null，绝不要拿日期、时间、单号、件数里的数字凑。
            - merchant：真正的收款方 / 店铺 / 商户名，回答「钱付给了谁」。「支付成功」「待对方确认收款」
              「我的订单」「账单详情」这类界面文案不是商户；页面里没有就填 null，不要编。
            - item：买的是什么，回答「买了什么」——商品名称、订单标题、套餐名、服务名，
              例如「全铜角阀 4分」「双人火锅套餐」「地铁 3 号线」。不要重复商户名，不要写金额，
              不要写「支付成功」「订单详情」这类界面文案，25 字以内；没有就 null。
            - pay：用什么付的，只能取 微信 / 支付宝 / 银行卡 / 云闪付 / 现金 之一。
              页面写「零钱」「零钱通」算微信；「花呗」「余额宝」算支付宝；看不出来填 null。
              注意别把商户名（比如淘宝店铺里的「XX数码」）当支付方式。
            - type：expense 表示支出；income 表示收入（退款到账、收款成功才算）。
            - category：支出只能取 $exp 之一；收入只能取 $inc 之一；拿不准填「其他」。
            - time：页面上的支付时间，格式 yyyy-MM-dd HH:mm，没有就 null。
            - reason：一句话说明依据，20 字以内。
        """.trimIndent()
    }

    // ---------------- 文本路由 ----------------

    /**
     * @param nodes 读到的文字块（带屏幕坐标）
     * @param hint 补充信息（来源应用等模型自己看不到的东西）。**不要放本地算的金额**，会带偏模型
     */
    suspend fun byText(cfg: LlmClient.Cfg, nodes: List<UiNode>, hint: String): AiResult? {
        if (nodes.isEmpty()) return null
        val lines = pickLines(nodes)
            .joinToString("\n") { "${it.top} ${it.text.take(60)}" }

        val user = buildString {
            append("页面文字（每行开头是它在屏幕上的纵坐标，从上往下）：\n")
            append(lines)
            if (hint.isNotBlank()) {
                append("\n\n本地规则的初判（仅供参考）：")
                append(hint)
            }
        }
        val out = LlmClient.chat(cfg, systemPrompt(), user, null, 400)
        return out.text?.let { parse(it) }
    }

    /** 一页最多交给模型这么多行：再多 token 贵，且实付那一行容易被挤出去 */
    private const val MAX_LINES = 160

    /**
     * 这些字眼几乎总是和金额 / 商户 / 时间绑在一起，裁剪时优先保留。
     *
     * 淘宝、京东这类订单页动辄上百个文字块，原先按纵坐标取前 80 行会直接把页面底部的
     * 「实付款」整段切掉——模型只能拿上半页的标价去猜，金额自然错。
     */
    private val HOT_WORDS = listOf(
        "实付", "合计", "总计", "应付", "支付", "付款", "金额", "订单", "¥", "￥", "元",
        "店铺", "旗舰店", "商家", "商户", "退款", "时间"
    )

    private fun isHot(text: String): Boolean = HOT_WORDS.any { text.contains(it) }

    private fun pickLines(nodes: List<UiNode>): List<UiNode> {
        val sorted = nodes.sortedWith(compareBy({ it.top }, { it.left }))
        if (sorted.size <= MAX_LINES) return sorted

        val hot = sorted.filter { isHot(it.text) }
        if (hot.size >= MAX_LINES) {
            return hot.take(MAX_LINES).sortedWith(compareBy({ it.top }, { it.left }))
        }

        val rest = sorted.filterNot { isHot(it.text) }
        val room = MAX_LINES - hot.size
        val step = if (rest.isEmpty()) 1 else maxOf(1, rest.size / room)

        val picked = ArrayList<UiNode>(MAX_LINES)
        picked.addAll(hot)
        var i = 0
        while (picked.size < MAX_LINES && i < rest.size) {
            picked.add(rest[i])
            i += step
        }
        return picked.sortedWith(compareBy({ it.top }, { it.left }))
    }

    // ---------------- 视觉路由 ----------------

    suspend fun byImage(cfg: LlmClient.Cfg, shot: Bitmap): AiResult? {
        val b64 = toJpegBase64(shot) ?: return null
        val out = LlmClient.chat(
            cfg,
            systemPrompt(),
            "这是支付页面的截图，请按上面的规则读出这一笔账并输出 json。",
            b64,
            400
        )
        return out.text?.let { parse(it) }
    }

    /** 缩放 + 压缩。截图 1080×2400 直接转 base64 有 1MB 以上，缩到 720 宽再发 */
    private fun toJpegBase64(src: Bitmap): String? = runCatching {
        val w = 720
        val h = (src.height.toFloat() * w / src.width).toInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(src, w, h, true)
        val bos = ByteArrayOutputStream()
        small.compress(Bitmap.CompressFormat.JPEG, 78, bos)
        if (small !== src) small.recycle()
        Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()

    // ---------------- 解析与合并 ----------------

    private fun parse(raw: String): AiResult? {
        val json = raw.trim()
            .removePrefix("```json").removePrefix("```")
            .removeSuffix("```")
            .trim()
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return null

        val amount = when (val v = o.opt("amount")) {
            null, JSONObject.NULL -> null
            is Number -> v.toDouble()
            is String -> v.replace("¥", "").replace("￥", "").replace(",", "").trim().toDoubleOrNull()
            else -> null
        }
        val cents = amount?.let {
            if (it <= 0 || it > 999_999.99) null else Math.round(it * 100)
        }

        val typeStr = o.optString("type", "").lowercase()
        val type = when {
            typeStr.startsWith("income") || typeStr.contains("收入") || typeStr.contains("退款") ->
                RecordType.INCOME
            typeStr.startsWith("expense") || typeStr.contains("支出") -> RecordType.EXPENSE
            else -> null
        }

        val merchant = o.optString("merchant", "")
            .trim()
            .takeIf { it.isNotBlank() && it != "null" && it.length <= 32 }

        val rawCat = o.optString("category", "").trim()
        val category = when {
            rawCat.isBlank() -> null
            type == RecordType.INCOME -> INCOME_CATS.firstOrNull { it == rawCat }
            else -> EXPENSE_CATS.firstOrNull { it == rawCat }
        }

        val time = o.optString("time", "").trim().takeIf { it.isNotBlank() && it != "null" }
        val occurredAt = time?.let { parseTime(it) }

        val reason = o.optString("reason", "").trim().takeIf { it.isNotBlank() && it != "null" }

        // 备注：商品/消费内容。去掉引号、去掉和商户重复的情况，模型偶尔会把商户抄一遍
        val noteRaw = listOf("item", "note", "goods", "product")
            .map { o.optString(it, "") }
            .firstOrNull { it.isNotBlank() && it != "null" }
            ?.trim()
            ?.trim('「', '」', '"', '“', '”', ' ', '，', ',', '。')
        val note = noteRaw
            ?.takeIf { it.length in 1..30 }
            ?.takeIf { merchant == null || it != merchant }

        val payMethod = normalizePay(o.optString("pay", "").ifBlank { o.optString("payment", "") })

        return AiResult(cents, merchant, type, category, occurredAt, reason, note, payMethod)
    }

    /** 模型嘴里的支付方式五花八门，收敛到 App 里那几个账户名 */
    private fun normalizePay(raw: String): String? {
        val s = raw.trim().lowercase()
        if (s.isBlank() || s == "null") return null
        return when {
            s.contains("微信") || s.contains("wechat") || s.contains("零钱") -> "微信"
            s.contains("支付宝") || s.contains("alipay") || s.contains("花呗") || s.contains("余额宝") -> "支付宝"
            s.contains("云闪付") || s.contains("unionpay") -> "云闪付"
            s.contains("现金") || s.contains("cash") -> "现金"
            s.contains("银行卡") || s.contains("储蓄卡") || s.contains("信用卡") ||
                s.contains("银行") || s.contains("card") -> "银行卡"
            else -> null
        }
    }

    private fun parseTime(s: String): Long? {
        val m = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})[ T](\d{1,2}):(\d{2})""").find(s)
        val now = System.currentTimeMillis()
        if (m != null) {
            val t = runCatching {
                LocalDateTime.of(
                    m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt(),
                    m.groupValues[4].toInt(), m.groupValues[5].toInt()
                ).atZone(ATime.zone).toInstant().toEpochMilli()
            }.getOrNull()
            if (t != null && t in (now - 400L * 86_400_000)..(now + 86_400_000)) return t
        }
        return null
    }

    /**
     * 合并策略（默认开着 AI，所以以模型为准）：
     * - 金额：模型给了就用模型的，**不再退回本地**。本地那套打分是给支付宝/微信那种极简支付页调的，
     *   碰到淘宝订单页这种「原价、券后价、运费、优惠」堆一页的，会稳定取错行；原先「差 3 倍就回退本地」
     *   正是淘宝价格认错的主因。模型没给金额（null）时才用本地兜底。
     * - 商户 / 备注 / 支付方式 / 分类 / 收支方向：本地基本认不出来，全部信模型。
     * - 时间：模型给了就用，它读的是页面上的「支付时间」。
     */
    fun merge(local: ParsedPayment, ai: AiResult): ParsedPayment {
        val amount = ai.amountCents ?: local.amountCents
        val merchant = ai.merchant ?: local.merchant
        val note = ai.note ?: local.note
        val payMethod = ai.payMethod ?: local.payMethod
        val type = ai.type ?: local.type
        val category = when {
            ai.category != null -> ai.category
            type == RecordType.EXPENSE -> local.suggestCategory
            else -> null
        }
        val time = ai.occurredAt ?: local.occurredAt

        var conf = local.confidence
        if (amount != null) conf = maxOf(conf, 80)
        if (merchant != null) conf = maxOf(conf, 88)
        if (category != null) conf = maxOf(conf, 84)
        if (ai.amountCents != null) conf = maxOf(conf, 86)

        return local.copy(
            amountCents = amount,
            merchant = merchant,
            occurredAt = time,
            suggestCategory = category,
            type = type,
            confidence = conf.coerceIn(0, 99),
            note = note,
            payMethod = payMethod,
            debug = (local.debug + " AI:" + (ai.reason ?: "-")).trim()
        )
    }

    /**
     * 给模型的「本地初判」。
     *
     * 这里**故意不给本地算出来的金额**：本地打分是给支付页调的，在淘宝那种
     * 一页多价的订单页上经常取到原价 / 券后价，写进提示反而把模型带偏，
     * 之前价格认错有一部分就是这么来的。只保留「来源应用」这种模型自己看不到的元信息。
     */
    fun hintOf(local: ParsedPayment?, source: String?): String = buildList {
        source?.let { add("来源应用 $it") }
        add("本地规则认不出这一页的金额和商户，请只按页面文字判断，不要猜")
        when (local?.type) {
            RecordType.INCOME -> add("这笔可能是收入（退款到账 / 收款）")
            else -> add("这笔可能是支出")
        }
    }.joinToString("，")

    /** 文本路由给了个半成品、视觉路由又补了一遍时，逐字段取更完整的那个 */
    fun combine(first: AiResult?, second: AiResult): AiResult = AiResult(
        amountCents = second.amountCents ?: first?.amountCents,
        merchant = second.merchant ?: first?.merchant,
        type = second.type ?: first?.type,
        category = second.category ?: first?.category,
        occurredAt = second.occurredAt ?: first?.occurredAt,
        reason = listOfNotNull(first?.reason, second.reason).joinToString(" / ").ifBlank { null },
        note = second.note ?: first?.note,
        payMethod = second.payMethod ?: first?.payMethod
    )
}
