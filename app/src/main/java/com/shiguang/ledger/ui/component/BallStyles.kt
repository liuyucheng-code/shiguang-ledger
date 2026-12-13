package com.shiguang.ledger.ui.component

/**
 * 悬浮球外观规格表。
 *
 * 服务层用 [GradientDrawable] 画、设置页用 Compose 画，两边都从这张表出，
 * 保证「设置页看到的预览」和「屏幕上真正的球」长得一样。
 *
 * 索引即存进 DataStore 的值，**新增只能往后加**，不然用户原来的选择会漂。
 */
data class BallStyleSpec(
    val name: String,
    /** 球上的字符，可以是 emoji，空串表示只有一个色块 */
    val glyph: String,
    /** 一到两个色值，两个就做上下渐变 */
    val colors: List<Int>,
    val round: Boolean = true,
    /** 方形的圆角，圆球用不到 */
    val cornerDp: Float = 12f,
    val strokeColor: Int = 0,
    val strokeDp: Float = 0f,
    val textColor: Int = 0xFFFFFFFF.toInt(),
    val bold: Boolean = true,
    /** 字号系数，emoji 比「¥」要小一点才不挤 */
    val textScale: Float = 1f
)

val BALL_STYLES: List<BallStyleSpec> = listOf(
    // 0 珊瑚球：最早那个，粉色渐变 + 白 ¥
    BallStyleSpec(
        name = "珊瑚球",
        glyph = "¥",
        colors = listOf(0xFFFFB3AB.toInt(), 0xFFEC7B75.toInt())
    ),
    // 1 便签：米黄小方 + 铅笔
    BallStyleSpec(
        name = "便签",
        glyph = "✏️",
        colors = listOf(0xFFFDF0C9.toInt(), 0xFFFBE7BD.toInt()),
        round = false,
        cornerDp = 12f,
        strokeColor = 0xFFE9D5A5.toInt(),
        strokeDp = 1.4f,
        textColor = 0xFF9A7B4E.toInt(),
        bold = false,
        textScale = 0.92f
    ),
    // 2 光点：只剩一个呼吸感的白点，最不挡视线
    BallStyleSpec(
        name = "光点",
        glyph = "",
        colors = listOf(0xE6FFFFFF.toInt()),
        strokeColor = 0xFF5FBFAE.toInt(),
        strokeDp = 2.2f
    ),
    // 3 极简：白底红描边，安静
    BallStyleSpec(
        name = "极简",
        glyph = "¥",
        colors = listOf(0xFFFFFDF8.toInt()),
        strokeColor = 0xFFEC7B75.toInt(),
        strokeDp = 1.8f,
        textColor = 0xFFE4756F.toInt()
    ),
    // 4 墨黑：深墨渐变，适合深色壁纸
    BallStyleSpec(
        name = "墨黑",
        glyph = "¥",
        colors = listOf(0xFF414147.toInt(), 0xFF1B1B1F.toInt())
    ),
    // 5 抹茶：奶绿渐变，深绿字
    BallStyleSpec(
        name = "抹茶",
        glyph = "¥",
        colors = listOf(0xFFCFEBD8.toInt(), 0xFF7FBF9A.toInt()),
        textColor = 0xFF27523E.toInt()
    ),
    // 6 纸胶带：杏色小方 + 「记」，像贴在屏幕上的一张纸
    BallStyleSpec(
        name = "纸胶带",
        glyph = "记",
        colors = listOf(0xFFF6EAD6.toInt(), 0xFFEBD9BE.toInt()),
        round = false,
        cornerDp = 6f,
        strokeColor = 0xFFD9C3A2.toInt(),
        strokeDp = 1.2f,
        textColor = 0xFF8A6E4B.toInt()
    ),
    // 7 朱印：整块朱红的小方印 + 白「账」，和「极简」区分开
    BallStyleSpec(
        name = "朱印",
        glyph = "账",
        colors = listOf(0xFFC85C52.toInt(), 0xFFA63B35.toInt()),
        round = false,
        cornerDp = 8f,
        strokeColor = 0xFF8E2F2A.toInt(),
        strokeDp = 1.4f,
        textColor = 0xFFFFFFFF.toInt()
    ),
    // 8 夜灯：淡紫渐变 + 月亮
    BallStyleSpec(
        name = "夜灯",
        glyph = "🌙",
        colors = listOf(0xFFEDE6FB.toInt(), 0xFFC3B4EE.toInt()),
        bold = false,
        textScale = 0.94f
    ),
    // 9 拿铁：棕调渐变 + 咖啡，暖一点
    BallStyleSpec(
        name = "拿铁",
        glyph = "☕",
        colors = listOf(0xFFE9D7C2.toInt(), 0xFFC0A183.toInt()),
        bold = false,
        textScale = 0.94f
    )
)

/** 越界就退回第一个，老版本存了 4 之类也不会崩 */
fun ballStyleOf(index: Int): BallStyleSpec = BALL_STYLES.getOrElse(index) { BALL_STYLES[0] }
