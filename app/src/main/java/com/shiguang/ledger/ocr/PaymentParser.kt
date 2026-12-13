package com.shiguang.ledger.ocr

import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.RecordType
import java.time.LocalDateTime

/** 从一堆屏幕文字里认出的一笔账 */
data class ParsedPayment(
    val amountCents: Long?,
    val merchant: String?,
    val occurredAt: Long,
    val sourceLabel: String?,
    val suggestCategory: String?,
    val type: Int,
    /** 0~99，越大越可信；低于 60 时 UI 要提示「可能没读准」 */
    val confidence: Int,
    /** 命中的依据，只在调试时打印，不上 UI */
    val debug: String = "",
    /** 备注：商品名 / 消费内容。和商户是两件事——商户是「钱付给谁」，备注是「买了什么」 */
    val note: String? = null,
    /** 支付方式：微信 / 支付宝 / 银行卡 / 现金 / 云闪付 */
    val payMethod: String? = null
)

/**
 * 商户关键词 → 分类名。
 * 分类名必须和 SeedData.expenseCategories 里的名字一致，否则会落到「其他」。
 * 命中最靠前的规则优先，所以把更具体的规则放前面。
 */
private object PayRules {

    private data class Rule(val keywords: List<String>, val category: String)

    private val RULES = listOf(
        Rule(listOf("麦当劳", "肯德基", "肯德鸡", "汉堡王", "华莱士", "德克士", "塔斯汀", "必胜客", "真功夫", "老乡鸡", "海底捞", "西贝", "面馆", "米粉", "快餐", "餐厅", "饭店", "食堂", "烧烤", "火锅", "小吃", "外卖", "饿了么", "瑞幸", "星巴克"), "餐饮"),
        Rule(listOf("罗森", "全家", "7-11", "711", "美宜佳", "便利店", "五金", "建材", "家居", "灯具", "卫浴", "日用", "百货", "名创"), "日用"),
        Rule(listOf("luckin", "咖啡", "喜茶", "奈雪", "茶百道", "蜜雪", "古茗", "coco", "一点点", "manner", "茶饮"), "咖啡"),
        Rule(listOf("滴滴", "曹操", "高德打车", "t3", "出租车", "地铁", "公交", "铁路", "12306", "航空", "机票", "加油", "石化", "石油", "停车", "高速", "etc", "单车", "共享"), "交通"),
        Rule(listOf("天虹", "沃尔玛", "家乐福", "永辉", "华润万家", "大润发", "盒马", "超市", "生鲜", "菜市场", "买菜", "钱大妈", "菜场", "农产品", "果蔬", "蔬菜", "水果", "粮油", "农贸"), "买菜"),
        Rule(listOf("京东", "淘宝", "天猫", "拼多多", "唯品会", "苏宁", "商城", "旗舰店", "专卖店", "专营店", "自营店", "小店", "店铺"), "购物"),
        Rule(listOf("电费", "水费", "燃气", "水务", "供电", "国家电网", "电力"), "水电"),
        Rule(listOf("房租", "物业", "公寓", "中介"), "房租"),
        Rule(listOf("移动", "联通", "电信", "话费", "宽带"), "通讯"),
        Rule(listOf("医院", "药房", "药店", "诊所", "大药房", "医疗", "口腔", "卫生院"), "医疗"),
        Rule(listOf("书店", "当当", "教育", "培训", "学费", "课程", "知识", "书店"), "学习"),
        Rule(listOf("电影", "影城", "猫眼", "淘票票", "ktv", "游戏", "steam", "网吧", "演出", "门票", "景区", "剧本杀", "票务", "看球", "nba"), "娱乐"),
        Rule(listOf("优衣库", "耐克", "阿迪", "李宁", "安踏", "服装", "服饰", "鞋"), "服装"),
        Rule(listOf("丝芙兰", "美妆", "化妆品", "理发", "美发", "美容"), "美容"),
        Rule(listOf("宠物", "猫粮", "狗粮", "兽医"), "宠物"),
        Rule(listOf("保险"), "保险"),
        Rule(listOf("苹果", "华为", "小米之家", "数码", "电脑", "手机", "数码城", "耳机"), "数码"),
        Rule(listOf("健身", "运动", "体育", "游泳"), "运动"),
        Rule(listOf("快递", "顺丰", "菜鸟", "中通", "圆通", "韵达", "物流"), "其他")
    )

    fun categoryFor(merchant: String?): String? {
        val m = merchant?.lowercase()?.replace(" ", "") ?: return null
        if (m.length < 2) return null
        for (r in RULES) {
            if (r.keywords.any { m.contains(it) }) return r.category
        }
        return null
    }
}

/**
 * 付款页文字 → 待确认账单。
 *
 * 纯函数，不做 IO，方便补单元测试。
 *
 * 关键设计：**不靠“哪个数字大就用哪个”**。付款页上永远混着一堆数字——时间、单号、
 * 卡号尾号、数量、折扣率、原价——单纯取最大值会稳定取错。这里给每个金额候选打分，
 * 信号按可靠性排序：紧邻的「¥」> 紧邻的「实付/合计」> 字号排名 > 位置 > 小数位。
 */
object PaymentParser {

    // ---------- 正则 ----------

    /** 金额：可带负号、可带货币符号、最多 7 位整数 + 2 位小数，前后不能粘着别的数字 */
    private val AMOUNT = Regex(
        """(?<![\d.,])([-−－—]\s*)?([¥￥]\s*)?(\d{1,7}(?:,\d{3})*)(?:\.(\d{1,2}))?(?![\d])"""
    )

    /** 日期或时刻。命中的整行都不参与金额判定（付款页里这类行是「支付时间」） */
    private val DATE_OR_TIME = Regex(
        """(\d{4}\s*[-/年.]\s*\d{1,2})|(\d{1,2}\s*[-/月]\s*\d{1,2}\s*日?)|(\d{1,2}\s*[:：]\s*\d{2})"""
    )

    private val TIME_FULL = Regex(
        """(\d{4})\s*[-/年.]\s*(\d{1,2})\s*[-/月.]\s*(\d{1,2})\s*日?\s*(\d{1,2})[:：](\d{2})(?:[:：](\d{2}))?"""
    )
    private val TIME_SHORT = Regex(
        """(\d{1,2})\s*[-/月]\s*(\d{1,2})\s*日?\s*(\d{1,2})[:：](\d{2})"""
    )

    // ---------- 词表 ----------

    /**
     * 紧挨在金额前面的强关键词。命中说明这个数就是这单的钱。
     * 注意不要放「支付」这种半个词——它会命中「支付时间」「支付方式」。
     */
    private val STRONG_KEYS = listOf(
        "实付款", "实付金额", "实付", "合计", "总计", "小计", "总价",
        "支付金额", "付款金额", "消费金额", "交易金额", "应付金额", "已付金额",
        "订单金额", "到手价", "到手", "支付了", "付款了", "消费了", "金额"
    )

    /** 中等关键词：只说明这块在说钱，不能确认是这单的钱 */
    private val MID_KEYS = listOf("支付", "付款", "价钱", "费用", "价格")

    /** 弱化关键词：命中说明这个数是原价、优惠、余额，不是实付 */
    private val WEAK_KEYS = listOf(
        "商品总价", "原价", "市场价", "优惠", "共减", "立减", "减免", "节省",
        "折扣", "已减", "红包", "积分", "余额", "抵", "券"
    )

    /** 数字前面出现这些词，说明它是单号/卡号/余额，不是金额 */
    private val BAD_PREFIX = listOf(
        "单号", "流水", "订单", "编号", "条码", "条形码", "尾号", "卡号",
        "手机", "余额", "积分", "数量", "券码", "验证码", "快递"
    )

    /** 数字后面紧跟这些单位，是数量不是钱 */
    private const val QTY_UNITS = "件个份人天次月日号%％颗瓶包箱只张单笔"

    /** 「收款方：xxx」这类显式字段 */
    private val MERCHANT_KEYS = listOf(
        "收款方", "商户全称", "商户名称", "商户名", "交易对方", "对方名称",
        "商家名称", "收款人", "店铺名称", "商户"
    )

    /** 店铺后缀，含这些的短文本优先当商户 */
    private val SHOP_SUFFIX = listOf(
        "旗舰店", "专卖店", "专营店", "自营店", "官方店", "店", "超市", "商城",
        "餐厅", "饭店", "药房", "药店", "咖啡", "便利", "菜场", "市场", "公司", "商行"
    )

    /** 一定不是商户的整词（状态、按钮、导航、运营商、浏览器外壳） */
    private val MERCHANT_BLACKLIST = setOf(
        // 浏览器/系统界面外壳（Chrome 会把工具栏按钮的 contentDescription 暴露出来）
        "Home", "New tab", "Close", "Reload", "Back", "Forward", "Share", "Star",
        "More options", "Customize and control", "Downloads", "Bookmarks", "Tab switcher",
        "Profile", "Translate", "Search", "Refresh", "Open tabs", "Menu",
        "中国移动", "中国联通", "中国电信", "中国广电", "中国铁通", "中国移动通信",
        "支付成功", "交易成功", "付款成功", "支付失败", "交易关闭", "退款成功",
        "已完成", "已发货", "待发货", "待付款", "待收货", "待确认", "确认收货",
        "账单详情", "订单详情", "订单信息", "商品详情", "交易详情", "当前状态",
        "全部订单", "我的订单", "查看订单", "订单保障", "订单编号", "交易快照",
        "首页", "我的", "消息", "购物车", "客服", "投诉", "更多", "复制", "分享",
        "申请退款", "申请售后", "联系商家", "查看物流", "再次拼单", "评价返现",
        "延长收货", "确认收货", "评价晒单", "补充保障", "再次购买", "分享商品",
        "自营", "旗舰店", "品牌", "品牌认证", "官方", "新品", "包邮", "免运费",
        "完成", "确定", "取消", "保存", "返回", "关闭", "下一步", "提交", "搜索", "设置",
        "查看全部", "收起", "展开", "进店", "进店逛逛", "查看详情", "去结算",
        "收货地址", "不需要收货地址", "不需要收货人", "商品总价", "实付款", "实付价",
        "支付宝支付", "微信支付", "银行卡支付", "零钱", "余额宝", "花呗",
        "百亿补贴", "7天价保", "7天无理由退货", "退货包运费保障中",
        "发生交易争议时，可作为判断依据"
    )

    /** 商户名里不该只由这些英文字母组成（浏览器按钮、缩写 logo） */
    private val CJK = '\u4e00'..'\u9fa5'

    private val SOURCE_HINTS = listOf("微信", "支付宝", "云闪付", "银行卡", "美团", "京东", "拼多多", "淘宝", "抖音")

    /**
     * 页面上出现这些词，就基本能确定这笔是怎么付的。
     * 顺序有意义：先判「支付宝」再判「微信」，因为支付宝的收银台页面上常常连微信支付选项一起列出来。
     */
    private val PAY_HINTS = listOf(
        "支付宝" to "支付宝",
        "花呗" to "支付宝",
        "余额宝" to "支付宝",
        "微信" to "微信",
        "零钱" to "微信",
        "云闪付" to "云闪付",
        "银行卡" to "银行卡",
        "储蓄卡" to "银行卡",
        "信用卡" to "银行卡",
        "现金" to "现金"
    )

    /** 记账要用「什么时候付的钱」，所以付款时间优先于下单时间 */
    private val TIME_HIGH = listOf("支付时间", "付款时间", "交易时间", "支付成功时间")
    private val TIME_LOW = listOf("下单时间", "创建时间", "成交时间", "发货时间", "订单时间", "申请时间")

    private const val DAY = 86_400_000L

    // ---------- 内部结构 ----------

    /** 同一水平线上的一串文字，拼起来当成一行看 */
    private class Line(
        val text: String,
        val top: Int,
        val bottom: Int,
        val cy: Int,
        val maxH: Int
    )

    private class Cand(
        val cents: Long,
        val negative: Boolean,
        val prefix: String,
        val suffix: String,
        val line: Line,
        var score: Int = 0,
        var why: String = ""
    )

    // ---------- 入口 ----------

    /** 兼容老调用：只有文字没有坐标时，按顺序当成上下排列的行 */
    fun parse(rawLines: List<String>): ParsedPayment =
        parse(rawLines.mapIndexed { i, s -> UiNode(s, 0, i * 40, 1000, i * 40 + 36) }, 1000, rawLines.size * 40)

    fun parse(nodes: List<UiNode>, screenW: Int = 0, screenH: Int = 0): ParsedPayment {
        val clean = nodes.asSequence()
            .map { it.copy(text = it.text.replace('\u00A0', ' ').trim()) }
            .filter { it.text.isNotEmpty() }
            .take(400)
            .toList()

        if (clean.isEmpty()) {
            return ParsedPayment(null, null, System.currentTimeMillis(), null, null, RecordType.EXPENSE, 0, "页面没读到文字")
        }

        val lines = buildLines(clean, screenH)
        val maxH = lines.maxOfOrNull { it.maxH } ?: 1
        // 判定来源和收支方向时用全量文字：页面标题（WebView 根节点）里有「微信」「拼多多」这类线索，
        // 但它在聚行时被当容器丢掉了，这里单算一份
        val fullText = clean.joinToString(" ") { it.text }

        val best = pickAmount(lines, maxH, screenH)
        val merchant = pickMerchant(clean, best?.line, maxH, screenH)
        val occurredAt = pickTime(lines)
        val source = pickSource(fullText, merchant)
        val type = pickType(fullText, best?.negative == true)
        val category = if (type == RecordType.EXPENSE) PayRules.categoryFor(merchant) else null

        var conf = if (best != null) 52 else 0
        if (best != null) {
            conf += when {
                best.score >= 95 -> 38
                best.score >= 80 -> 32
                best.score >= 62 -> 22
                best.score >= 45 -> 12
                else -> 2
            }
        }
        if (merchant != null) conf += 8
        if (source != null) conf += 4
        if (category != null) conf += 2

        return ParsedPayment(
            amountCents = best?.cents,
            merchant = merchant,
            occurredAt = occurredAt,
            sourceLabel = source,
            suggestCategory = category,
            type = type,
            confidence = conf.coerceIn(0, 99),
            debug = best?.why ?: "没找到金额",
            payMethod = pickPayMethod(fullText)
        )
    }

    /** 本地只能从「微信支付」「支付宝」这类字眼上猜支付方式，猜不到就留空交给模型/用户 */
    private fun pickPayMethod(fullText: String): String? =
        PAY_HINTS.firstOrNull { fullText.contains(it.first) }?.second

    // ---------- 聚行 ----------

    /**
     * 把零散的文字块按纵坐标聚成行。
     *
     * OCR 常把「¥」和「0.01」拆成两块，无障碍节点更是逐块给，聚完才能当一句话读。
     *
     * 两个坑必须躲开：
     * 1. WebView / ScrollView 的根节点会报一个几乎整屏高的边界框，它的文字是页面标题。
     *    如果拿它的高度当容差基准，整页文字会被并成一行，字号和"上方/下方"全失效。
     * 2. 容差必须有绝对上限，否则大块节点会吞掉相邻的几行。
     */
    private fun buildLines(nodes0: List<UiNode>, screenH: Int): List<Line> {
        // 丢掉落满大半个屏幕的容器节点：它们的文字是页面标题/无障碍摘要，不是账单字段
        val cap = if (screenH > 0) screenH * 0.30f else run {
            val maxBottom = nodes0.maxOfOrNull { it.bottom } ?: 0
            maxBottom * 0.30f
        }
        val nodes = if (cap > 0) nodes0.filter { !it.hasBounds || it.height <= cap } else nodes0

        // 没有坐标的输入（纯文本）直接一行一条
        if (nodes.none { it.hasBounds }) {
            return nodes.mapIndexed { i, n ->
                Line(n.text, i * 40, i * 40 + 36, i * 40 + 18, 36)
            }
        }
        val sorted = nodes.sortedWith(compareBy({ it.cy }, { it.left }))
        val groups = ArrayList<MutableList<UiNode>>()
        for (n in sorted) {
            val last = groups.lastOrNull()
            val ref = last?.lastOrNull()
            val tol = if (ref == null) 0f else
                minOf(maxOf(n.height, ref.height) * 0.55f, 70f).coerceAtLeast(8f)
            // 两个块纵向中心足够近 → 认为是同一行
            val sameLine = ref != null && kotlin.math.abs(n.cy - ref.cy) <= tol
            if (sameLine) last!!.add(n) else groups.add(mutableListOf(n))
        }
        return groups.map { g ->
            val ordered = g.sortedBy { it.left }
            Line(
                text = ordered.joinToString(" ") { it.text },
                top = ordered.minOf { it.top },
                bottom = ordered.maxOf { it.bottom },
                cy = ordered.map { it.cy }.average().toInt(),
                maxH = ordered.maxOf { it.height }
            )
        }
    }

    // ---------- 金额 ----------

    private fun pickAmount(lines: List<Line>, maxLineH: Int, screenH: Int): Cand? {
        val cands = ArrayList<Cand>(24)
        for (line in lines) {
            // 带日期/时刻的整行不做金额判定
            if (DATE_OR_TIME.containsMatchIn(line.text)) continue
            for (m in AMOUNT.findAll(line.text)) {
                val cents = toCents(m.groupValues[3], m.groupValues[4].ifEmpty { null }) ?: continue
                val prefix = line.text.substring(0, m.range.first).takeLast(10)
                val nextIdx = m.range.last + 1
                val suffix = if (nextIdx < line.text.length) line.text.substring(nextIdx).take(2) else ""
                val neg = m.groupValues[1].isNotBlank()

                if (isNoise(prefix, suffix)) continue

                val c = Cand(cents, neg, prefix, suffix, line)
                c.score = score(c, maxLineH, screenH)
                c.why = buildWhy(c)
                cands.add(c)
            }
        }
        if (cands.isEmpty()) return null

        // 同一个数值在多个位置重复出现，说明它是这张单的核心金额（「¥26.5」出现在标题、实付、支付方式三处）
        val freq = cands.groupingBy { it.cents }.eachCount()
        for (c in cands) {
            if ((freq[c.cents] ?: 0) >= 2) {
                c.score += 14
                c.why += " 重复出现"
            }
        }

        return cands.maxByOrNull { it.score }
    }

    /** 明显不是金额的数字 */
    private fun isNoise(prefix: String, suffix: String): Boolean {
        if (prefix.isNotBlank() && BAD_PREFIX.any { prefix.contains(it) }) return true
        // 后面紧跟件/个/% 这类单位
        if (suffix.isNotEmpty() && suffix[0] in QTY_UNITS) return true
        // 「×1」「x1」
        val pTail = prefix.takeLast(2)
        if (pTail.any { it == '×' || it == 'x' || it == 'X' || it == '*' }) return true
        return false
    }

    private fun toCents(intPart: String, dec: String?): Long? {
        val i = intPart.replace(",", "").toLongOrNull() ?: return null
        val d = when (dec?.length) {
            null -> 0L
            1 -> (dec.toLongOrNull() ?: return null) * 10
            2 -> dec.toLongOrNull() ?: return null
            else -> return null
        }
        val cents = i * 100 + d
        // 单笔上限 999,999.99 元；0 不算一笔账
        return if (cents in 1..99_999_999L) cents else null
    }

    /**
     * 给一个金额候选打分。分数是相对的，只要不同候选之间的差距足够大就够用。
     * 各信号的权重按「人眼核对的可靠度」定，不是按重要性定。
     */
    private fun score(c: Cand, maxLineH: Int, screenH: Int): Int {
        var s = 0
        val p = c.prefix
        val trimmed = p.trimStart()

        // 1. 紧邻货币符号 —— 最强的单一信号
        if (trimmed.startsWith("¥") || trimmed.startsWith("￥")) s += 42
        else if (c.line.text.contains('¥') || c.line.text.contains('￥')) s += 6

        // 2. 紧邻的字段名
        if (STRONG_KEYS.any { p.contains(it) }) s += 56
        else if (MID_KEYS.any { p.contains(it) }) s += 22

        // 3. 原价/优惠/余额这类要压下去
        if (WEAK_KEYS.any { p.contains(it) }) s -= 46

        // 4. 字号：金额通常是整页最大的一行
        val ratio = c.line.maxH.toFloat() / maxLineH.coerceAtLeast(1)
        s += when {
            ratio >= 0.88f -> 44
            ratio >= 0.70f -> 28
            ratio >= 0.55f -> 14
            ratio >= 0.42f -> 4
            else -> -8
        }

        // 5. 纵向位置：金额多在页面上中部
        if (screenH > 0) {
            val rel = c.line.cy.toFloat() / screenH
            if (rel in 0.08f..0.58f) s += 10
            else if (rel > 0.90f) s -= 12
        }

        // 6. 有小数位更像金额（整百整千的多半是数量或年份）
        if (c.cents % 100 != 0L) s += 8

        // 7. 量级：几毛到几万正常，超十万基本是单号碎片
        val yuan = c.cents / 100.0
        s += when {
            yuan < 0.01 -> -40
            yuan <= 30_000 -> 6
            yuan <= 100_000 -> -6
            else -> -30
        }

        // 8. 负号是支出金额的常见写法
        if (c.negative) s += 6

        return s
    }

    private fun buildWhy(c: Cand): String {
        val sb = StringBuilder()
        val p = c.prefix.trimStart()
        if (p.startsWith("¥") || p.startsWith("￥")) sb.append("¥符号 ")
        STRONG_KEYS.firstOrNull { c.prefix.contains(it) }?.let { sb.append("关键词「$it」 ") }
        if (c.negative) sb.append("负号 ")
        if (sb.isEmpty()) sb.append("字号/位置 ")
        return sb.toString().trim()
    }

    // ---------- 商户 ----------

    private fun pickMerchant(
        nodes: List<UiNode>,
        amountLine: Line?,
        maxLineH: Int,
        screenH: Int
    ): String? {
        // 容器节点（WebView/ScrollView 根，边界框几乎占满一屏）的文字是页面标题，
        // 不是页面上的店名，必须先剔掉，否则「微信转账」「XX订单」会被当成商户。
        val cap = if (screenH > 0) screenH * 0.30f else Float.MAX_VALUE
        val usable = nodes.filter { !it.hasBounds || it.height <= cap }

        // 1. 显式字段：收款方 / 商户全称 / 商家名称
        usable.forEachIndexed { i, n ->
            val key = MERCHANT_KEYS.firstOrNull { n.text.contains(it) } ?: return@forEachIndexed
            if (n.text.length > key.length + 40) return@forEachIndexed
            var inline = n.text.substringAfter(key, "").trimStart('：', ':', ' ', '　', '】', ']').trim()
            if (!looksLikeMerchant(inline)) {
                // 字段名和值被拆成两块：取同一行右边那块，或下一行
                val rowRight = usable.filter {
                    it !== n && kotlin.math.abs(it.cy - n.cy) <= maxOf(it.height, n.height) &&
                        it.left > n.right - 4
                }.minByOrNull { it.left }
                inline = rowRight?.text?.trim() ?: ""
                if (!looksLikeMerchant(inline)) {
                    val below = usable.filter { it.top >= n.bottom - 8 && it.top - n.bottom < 90 }
                        .minByOrNull { it.top }?.text?.trim() ?: ""
                    if (looksLikeMerchant(below)) inline = below
                }
            }
            if (looksLikeMerchant(inline)) return cleanupMerchant(inline)
        }

        val pool = usable.filter { looksLikeMerchant(it.text) }
        if (pool.isEmpty()) return null

        val amountTop = amountLine?.top ?: Int.MAX_VALUE
        val amountH = amountLine?.maxH ?: maxLineH

        // 2. 金额上方、带店铺后缀的（「XX旗舰店」「XX药房」），取离金额最近的
        val shops = pool.filter { it.bottom <= amountTop + 12 && SHOP_SUFFIX.any { s -> it.text.contains(s) } }
        shops.minByOrNull { amountTop - it.bottom }?.let { return cleanupMerchant(it.text) }

        // 3. 金额上方最靠上的那块像样文字。
        //    店铺名在商品信息上方，商品标题紧贴金额——按「离金额最近」会拿到商品标题。
        val above = pool.filter {
            it.bottom <= amountTop + 12 && it.height >= amountH * 0.42f
        }
        above.minByOrNull { it.top }?.let { return cleanupMerchant(it.text) }

        // 4. 兜底：页面上半部分最靠上的一条像店名的
        val half = if (screenH > 0) screenH * 0.5f else Float.MAX_VALUE
        val topMost = pool.filter { it.top < half }.minByOrNull { it.top }
        if (topMost != null && (amountLine == null || topMost.top < amountTop)) {
            return cleanupMerchant(topMost.text)
        }
        return null
    }

    private fun looksLikeMerchant(raw: String): Boolean {
        val t = raw.trim()
        if (t.length !in 2..32) return false
        if (t in MERCHANT_BLACKLIST) return false
        if (!t.any { it.isLetter() }) return false
        if (AMOUNT.containsMatchIn(t)) return false
        if (DATE_OR_TIME.containsMatchIn(t)) return false
        if (t.any { it in "。，、；！？,;!?" }) return false
        if (STRONG_KEYS.any { t.contains(it) }) return false
        if (BAD_PREFIX.any { t.contains(it) }) return false
        if (t.contains("支付成功") || t.contains("交易成功") || t.contains("账单详情")) return false
        if (t.contains("支付方式") || t.contains("支付时间") || t.contains("当前状态")) return false
        // 状态描述：「待江确认收款」「待对方确认收款」这类是流程文案，不是店名
        if (t.contains("确认收款") || t.contains("确认付款") || t.contains("确认收货")) return false
        if (t.startsWith("待") && t.length <= 12) return false
        // 去掉首尾的装饰符号再判断一次黑名单
        val core = t.trim('【', '】', '[', ']', '·', '-', '—', ' ', '　')
        if (core in MERCHANT_BLACKLIST) return false
        // 必须含中文。浏览器按钮、系统状态、logo 全是英文短语（Home / Switch or close tabs），
        // 这条能一次性挡掉；宁可商户留空让用户自己填，也别填一个假的。
        if (t.none { it in CJK }) return false
        return true
    }

    private fun cleanupMerchant(s: String): String {
        var t = s.trim()
        // 去掉常见前缀标签：「商品」「商户全称」之类已经在字段分支处理过，这里清残留
        t = t.trim('【', '】', '[', ']', '·', '-', '—', ' ')
        // 淘宝/京东标题里的省略号后面是规格，砍掉
        t = t.substringBefore('…').substringBefore("...")
        // 括号没闭合，说明 OCR 把「（个体工商户）」拆到了下一行，砍到括号前更干净
        val openNum = t.count { it == '（' || it == '(' }
        val closeNum = t.count { it == '）' || it == ')' }
        if (openNum > closeNum) {
            val i = t.indexOfFirst { it == '（' || it == '(' }
            if (i > 1) t = t.substring(0, i)
        }
        return t.trim().ifBlank { s.trim() }
    }

    // ---------- 时间 ----------

    private fun pickTime(lines: List<Line>): Long {
        val now = System.currentTimeMillis()
        val year = ATime.localDate(now).year
        var fallback: Long? = null

        // 先看「支付时间/付款时间/成交时间」，再看「下单/创建」
        for (line in lines) {
            val t = timeIn(line.text, year, now) ?: continue
            if (TIME_HIGH.any { line.text.contains(it) }) return t
            if (TIME_LOW.none { line.text.contains(it) } && fallback == null) fallback = t
        }
        for (line in lines) {
            val t = timeIn(line.text, year, now) ?: continue
            if (TIME_LOW.any { line.text.contains(it) }) return t
        }
        return fallback ?: now
    }

    private fun timeIn(text: String, year: Int, now: Long): Long? {
        TIME_FULL.find(text)?.let { m ->
            val t = runCatching {
                LocalDateTime.of(
                    m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt(),
                    m.groupValues[4].toInt(), m.groupValues[5].toInt(),
                    m.groupValues[6].toIntOrNull() ?: 0
                ).atZone(ATime.zone).toInstant().toEpochMilli()
            }.getOrNull()
            if (t != null && t in (now - 400L * DAY)..(now + DAY)) return t
        }
        TIME_SHORT.find(text)?.let { m ->
            val t = runCatching {
                LocalDateTime.of(
                    year, m.groupValues[1].toInt(), m.groupValues[2].toInt(),
                    m.groupValues[3].toInt(), m.groupValues[4].toInt()
                ).atZone(ATime.zone).toInstant().toEpochMilli()
            }.getOrNull()
            // 未来时间多半是「下次还款日」之类，不要
            if (t != null && t in (now - 400L * DAY)..(now + DAY)) return t
        }
        return null
    }

    // ---------- 来源 / 收支方向 ----------

    private fun pickSource(text: String, merchant: String?): String? {
        SOURCE_HINTS.firstOrNull { text.contains(it) }?.let { return it }
        val m = merchant ?: return null
        return when {
            m.contains("京东") -> "京东"
            m.contains("拼多多") -> "拼多多"
            m.contains("淘宝") || m.contains("天猫") -> "淘宝"
            else -> null
        }
    }

    private fun pickType(text: String, negative: Boolean): Int {
        // 判收入必须看「动作已完成」，不能只看出现「退款」二字——
        // 付款详情页底部常有「可在支持的商户扫码退款」这种说明，一命中就会把支出认成收入。
        val income = text.contains("退款成功") || text.contains("退款到账") ||
            text.contains("已收款") || text.contains("收款成功") ||
            text.contains("红包已领取") || text.contains("收入到账") ||
            text.contains("已到账") || text.contains("已退款")
        if (income) return RecordType.INCOME
        if (negative) return RecordType.EXPENSE
        return RecordType.EXPENSE
    }
}
