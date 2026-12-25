package com.shiguang.ledger.ui.component

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random
import com.shiguang.ledger.ui.theme.BlueBg
import com.shiguang.ledger.ui.theme.Butter
import com.shiguang.ledger.ui.theme.ButterBg
import com.shiguang.ledger.ui.theme.ButterText
import com.shiguang.ledger.ui.theme.CardEdge
import com.shiguang.ledger.ui.theme.CardPaper
import com.shiguang.ledger.ui.theme.ChartTrack
import com.shiguang.ledger.ui.theme.ChipPaper
import com.shiguang.ledger.ui.theme.Coral
import com.shiguang.ledger.ui.theme.CoralDeep
import com.shiguang.ledger.ui.theme.CoralLight
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink2
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.LType
import com.shiguang.ledger.ui.theme.Line
import com.shiguang.ledger.ui.theme.Mint
import com.shiguang.ledger.ui.theme.MintBg
import com.shiguang.ledger.ui.theme.Paper
import com.shiguang.ledger.ui.theme.PaperDeep
import com.shiguang.ledger.ui.theme.PinkBg
import com.shiguang.ledger.ui.theme.PinkLine
import com.shiguang.ledger.ui.theme.PinkBgSoft
import com.shiguang.ledger.ui.theme.StickyBg
import com.shiguang.ledger.ui.theme.StickyBgDeep
import com.shiguang.ledger.ui.theme.StickyText

/* ------------------------------------------------------------------ *
 * 基础：纸底、点阵、点击无涟漪
 * ------------------------------------------------------------------ */

/**
 * 纸纹：预先烘一张 36dp 的平铺位图（纤维 + 颗粒两层），上屏只有一次 drawRect。
 * 早先版本是每帧循环画几千个圆，低端机和模拟器上直接卡成 PPT。
 */
private object PaperTexture {
    private var brush: Brush? = null
    private var key: Float = -1f

    fun brush(density: Float): Brush {
        brush?.let { if (key == density) return it }
        val tileDp = 36f
        val px = (tileDp * density).toInt().coerceAtLeast(16)
        val bitmap = ImageBitmap(px, px)
        val canvas = Canvas(bitmap)
        val paint = Paint()
        val random = Random(20261213)
        repeat(16) {
            paint.color = Color(0x5CE0CDB4)
            canvas.drawCircle(
                Offset(random.nextFloat() * px, random.nextFloat() * px),
                0.7f * density,
                paint
            )
        }
        repeat(3) {
            paint.color = Color(0x30C3A98A)
            canvas.drawCircle(
                Offset(random.nextFloat() * px, random.nextFloat() * px),
                1.05f * density,
                paint
            )
        }
        val shader = ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated)
        val created = ShaderBrush(shader)
        brush = created
        key = density
        return created
    }
}

/** 奶油纸底 + 纸纤维纹理，全屏底色 */
fun Modifier.paperBackdrop(): Modifier = this
    .background(Paper)
    .drawBehind {
        drawRect(brush = PaperTexture.brush(density))
    }

/** 点按但不要 Material 涟漪（手帐风里涟漪很出戏） */
@Composable
fun Modifier.tapable(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    return this.clickable(
        enabled = enabled,
        interactionSource = source,
        indication = null,
        onClick = onClick
    )
}

/* ------------------------------------------------------------------ *
 * 卡片与分隔
 * ------------------------------------------------------------------ */

/** 纸卡片：圆角 16 + 柔和投影，无描边（原型 .card） */
@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    corner: Dp = 16.dp,
    padding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
    color: Color = CardPaper,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Column(
        modifier = modifier
            .shadow(
                elevation = 4.dp,
                shape = shape,
                clip = false,
                ambientColor = Color(0x1FC4A48A),
                spotColor = Color(0x26C4A48A)
            )
            .clip(shape)
            .background(color)
            .border(1.dp, CardEdge, shape)
            .then(if (onClick != null) Modifier.tapable { onClick() } else Modifier)
            .padding(padding),
        content = content
    )
}

/** 横向虚线，比实线更像手写本子 */
@Composable
fun DashedLine(
    modifier: Modifier = Modifier,
    color: Color = Line,
    dash: Dp = 4.dp,
    gap: Dp = 4.dp
) {
    Canvas(modifier = modifier.fillMaxWidth().height(1.dp)) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2),
            end = Offset(size.width, size.height / 2),
            strokeWidth = size.height,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), gap.toPx()))
        )
    }
}

/** 纵向虚线，汇总条的三栏分隔用 */
@Composable
fun DashedVertical(
    modifier: Modifier = Modifier,
    color: Color = Line,
    height: Dp = 26.dp
) {
    Canvas(modifier = modifier.width(1.dp).height(height)) {
        drawLine(
            color = color,
            start = Offset(size.width / 2, 0f),
            end = Offset(size.width / 2, size.height),
            strokeWidth = size.width,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
        )
    }
}

/* ------------------------------------------------------------------ *
 * 页面标题
 * ------------------------------------------------------------------ */

/** 二级页顶栏：‹ + 手写标题居中 + 右上动作胶囊（原型 .sub-hd） */
@Composable
fun SubHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    action: String? = null,
    actionTint: Color = CoralDeep,
    actionBg: Color = PinkBg,
    onAction: (() -> Unit)? = null
) {
    Box(
        modifier = modifier.fillMaxWidth().height(44.dp),
        contentAlignment = Alignment.Center
    ) {
        if (onBack != null) {
            Text(
                "‹",
                style = TextStyle(fontSize = 26.sp, color = Ink2, lineHeight = 26.sp),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(30.dp)
                    .tapable { onBack() },
                textAlign = TextAlign.Center
            )
        }
        Text(title, style = LType.HandPage, modifier = Modifier.handUnderline())
        if (action != null) {
            Text(
                action,
                style = TextStyle(fontSize = 11.sp, color = actionTint, fontWeight = FontWeight.SemiBold),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clip(RoundedCornerShape(9.dp))
                    .background(actionBg)
                    .then(if (onAction != null) Modifier.tapable { onAction() } else Modifier)
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            )
        }
    }
}

/** 区块标题：手写小标题 + 右侧动作（原型 .sec-hd） */
@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    underline: Boolean = true,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = LType.HandSection,
            modifier = if (underline) Modifier.handUnderline() else Modifier
        )
        Spacer(Modifier.weight(1f))
        if (action != null) {
            Text(
                action,
                style = LType.Tiny.copy(fontSize = 10.sp),
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .then(if (onAction != null) Modifier.tapable { onAction() } else Modifier)
                    .padding(horizontal = 4.dp, vertical = 3.dp)
            )
        }
    }
}

/* ------------------------------------------------------------------ *
 * 标签
 * ------------------------------------------------------------------ */

@Composable
fun PillTag(
    text: String,
    modifier: Modifier = Modifier,
    bg: Color = PinkBg,
    fg: Color = CoralDeep,
    fontSize: Int = 10,
    onClick: (() -> Unit)? = null
) {
    Text(
        text = text,
        style = TextStyle(fontSize = fontSize.sp, color = fg, fontWeight = FontWeight.SemiBold),
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .then(if (onClick != null) Modifier.tapable { onClick() } else Modifier)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    )
}

/** 筛选 / 常用词小胶囊（原型 .chip） */
@Composable
fun FilterChip(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Text(
        text = text,
        style = TextStyle(
            fontSize = 10.sp,
            color = if (selected) CoralDeep else Ink2,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        ),
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) PinkBg else CardPaper)
            .border(
                1.dp,
                if (selected) PinkLine else Line.copy(alpha = 0.55f),
                RoundedCornerShape(9.dp)
            )
            .tapable { onClick() }
            .padding(horizontal = 9.dp, vertical = 4.5.dp)
    )
}

/* ------------------------------------------------------------------ *
 * 数字块
 * ------------------------------------------------------------------ */

/** 首页三宫格小卡（原型 .mini） */
@Composable
fun MiniStatCard(
    emoji: String,
    label: String,
    value: String,
    emojiBg: Color,
    valueColor: Color = Ink,
    modifier: Modifier = Modifier
) {
    PaperCard(
        modifier = modifier,
        corner = 14.dp,
        padding = PaddingValues(horizontal = 6.dp, vertical = 9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(emojiBg)
                .border(2.dp, Color(0xFFFFFDF8), RoundedCornerShape(9.dp))
                .align(Alignment.CenterHorizontally),
            contentAlignment = Alignment.Center
        ) { Text(emoji, fontSize = 14.sp) }
        Spacer(Modifier.height(5.dp))
        Text(
            label,
            style = TextStyle(fontSize = 9.5.sp, color = Ink2, letterSpacing = 0.3.sp),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            style = TextStyle(
                fontSize = 12.sp,
                color = valueColor,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
    }
}

/** 汇总条的一栏 */
data class StripItem(val label: String, val value: String, val color: Color = Ink)

/** 三栏汇总条（原型 .sum-strip） */
@Composable
fun StatStrip(items: List<StripItem>, modifier: Modifier = Modifier) {
    PaperCard(
        modifier = modifier,
        corner = 13.dp,
        padding = PaddingValues(vertical = 9.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            items.forEachIndexed { index, item ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(item.label, style = TextStyle(fontSize = 11.sp, color = Ink2))
                    Spacer(Modifier.height(3.dp))
                    Text(
                        item.value,
                        style = TextStyle(
                            fontSize = 13.sp,
                            color = item.color,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        ),
                        maxLines = 1
                    )
                }
                if (index != items.lastIndex) DashedVertical(height = 26.dp)
            }
        }
    }
}

/* ------------------------------------------------------------------ *
 * 按钮
 * ------------------------------------------------------------------ */

/** 珊瑚粉渐变主按钮（原型 .rec-btn / .btn-save） */
@Composable
fun CoralButton(
    text: String,
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
    corner: Dp = 14.dp,
    hand: Boolean = false,
    leadingPlus: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Row(
        modifier = modifier
            .height(height)
            .shadow(
                elevation = 7.dp,
                shape = shape,
                clip = false,
                ambientColor = Color(0x44EC7B75),
                spotColor = Color(0x55EC7B75)
            )
            .clip(shape)
            .background(
                if (enabled) Brush.verticalGradient(listOf(CoralLight, Coral))
                else Brush.verticalGradient(listOf(Color(0xFFEBD9C8), Color(0xFFE4D0BE)))
            )
            .tapable(enabled = enabled) { onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            style = TextStyle(
                fontFamily = if (hand) com.shiguang.ledger.ui.theme.HandFont else null,
                fontSize = if (hand) 17.sp else 14.sp,
                letterSpacing = if (hand) 2.sp else 0.5.sp,
                color = if (enabled) Color.White else Ink3,
                fontWeight = if (hand) FontWeight.Normal else FontWeight.Bold
            )
        )
        if (leadingPlus) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(19.dp)
                    .clip(CircleShape)
                    .background(Color(0xEBFFFFFF)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "+",
                    style = TextStyle(
                        fontSize = 14.sp,
                        color = Coral,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    }
}

/* ------------------------------------------------------------------ *
 * 列表行
 * ------------------------------------------------------------------ */

/**
 * 圆形图标底（原型 .ico 的 v2 版）：白描边 + 彩底 + 微投影，
 * 视觉上像一张撕下来贴上去的圆贴纸。
 */
@Composable
fun EmojiCircle(
    emoji: String,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    bg: Color = PaperDeep
) {
    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                drawCircle(
                    color = Color(0x2EBB9878),
                    radius = this.size.minDimension / 2,
                    center = Offset(this.size.width / 2, this.size.height / 2 + 1.8.dp.toPx())
                )
            }
            .clip(CircleShape)
            .background(Color(0xFFFFFDF8))
            .border(0.8.dp, Color(0x14A98A6C), CircleShape)
            .padding(2.2.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size - 4.4.dp)
                .clip(CircleShape)
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Text(emoji, fontSize = (size.value * 0.46f).sp)
        }
    }
}

/**
 * 一笔账的行：圆图标 + 标题 + 副标题 + 金额（+ 可选 ›）。
 * 原型里行与行之间是虚线，所以分割线画在底部而不是用 Divider。
 */
@Composable
fun LedgerRow(
    emoji: String,
    emojiBg: Color,
    title: String,
    meta: String,
    amount: String,
    amountColor: Color,
    modifier: Modifier = Modifier,
    showChevron: Boolean = false,
    showDivider: Boolean = true,
    badge: String? = null,
    badgeColor: Color = Mint,
    onClick: (() -> Unit)? = null,
    /** 点金额本身的动作（隐藏金额时点一下临时显示），不触发整行点击 */
    onAmountClick: (() -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.tapable { onClick() } else Modifier)
                .padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EmojiCircle(emoji, bg = emojiBg, size = 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        style = LType.Title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (badge != null) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            badge,
                            style = TextStyle(fontSize = 8.5.sp, color = badgeColor, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(badgeColor.copy(alpha = 0.12f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(meta, style = LType.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(6.dp))
            Text(
                amount,
                style = LType.Amount.copy(color = amountColor),
                maxLines = 1,
                modifier = if (onAmountClick != null) {
                    Modifier.tapable { onAmountClick() }.padding(horizontal = 2.dp, vertical = 4.dp)
                } else {
                    Modifier
                }
            )
            if (showChevron) {
                Spacer(Modifier.width(4.dp))
                Text("›", style = TextStyle(fontSize = 14.sp, color = Color(0xFFDECDB8)))
            }
        }
        if (showDivider) DashedLine()
    }
}

/* ------------------------------------------------------------------ *
 * 装饰：胶带、便利贴
 * ------------------------------------------------------------------ */

/** 兼容旧调用名：现在统一走撕边胶带 */
@Composable
fun TapeBar(
    modifier: Modifier = Modifier,
    width: Dp = 52.dp,
    height: Dp = 20.dp,
    rotate: Float = -14f
) = WashiTape(
    style = TapeStyle.Coral,
    modifier = modifier,
    width = width,
    height = height,
    rotate = rotate
)

/** 便利贴（原型 .sticky，右上角那张） */
@Composable
fun StickyNoteCard(
    lines: List<String>,
    modifier: Modifier = Modifier,
    rotate: Float = 3f
) {
    Box(modifier = modifier.graphicsLayer { rotationZ = rotate }) {
        Column(
            modifier = Modifier
                .width(104.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Brush.linearGradient(listOf(StickyBg, StickyBgDeep)))
                .padding(horizontal = 7.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            lines.forEach {
                Text(
                    it,
                    style = TextStyle(
                        fontSize = 9.5.sp,
                        lineHeight = 16.sp,
                        color = StickyText,
                        letterSpacing = 0.4.sp
                    ),
                    textAlign = TextAlign.Center
                )
            }
        }
        // 贴在上沿的一小条胶纸
        Box(
            modifier = Modifier
                .padding(start = 34.dp)
                .width(36.dp)
                .height(11.dp)
                .graphicsLayer {
                    rotationZ = -3f
                    translationY = -5.dp.toPx()
                }
                .background(Color(0xBFFAE1C8))
        )
    }
}

/* ------------------------------------------------------------------ *
 * 提示卡、进度、开关
 * ------------------------------------------------------------------ */

enum class NoteTone { Pink, Mint, Butter }

/** 虚线小提示卡（原型 .ask-card 的三种配色） */
@Composable
fun NoteCard(
    emoji: String,
    text: String,
    modifier: Modifier = Modifier,
    tone: NoteTone = NoteTone.Pink
) {
    val bg = when (tone) {
        NoteTone.Pink -> Color(0xFFFBF1F9)
        NoteTone.Mint -> Color(0xFFF0F7F3)
        NoteTone.Butter -> Color(0xFFFDF4E6)
    }
    val border = when (tone) {
        NoteTone.Pink -> Color(0xFFE8CFE2)
        NoteTone.Mint -> Color(0xFFCBE3D6)
        NoteTone.Butter -> Color(0xFFEFD8AE)
    }
    val fg = when (tone) {
        NoteTone.Pink -> Color(0xFF9B7C93)
        NoteTone.Mint -> Color(0xFF6B907E)
        NoteTone.Butter -> ButterText
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.3.dp, border, RoundedCornerShape(14.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(emoji, fontSize = 11.sp)
        Spacer(Modifier.width(7.dp))
        Text(
            text,
            style = TextStyle(fontSize = 10.sp, lineHeight = 16.sp, color = fg)
        )
    }
}

/** 细进度条（原型 .bar，6px 圆角） */
@Composable
fun SlimBar(
    ratio: Float,
    modifier: Modifier = Modifier,
    color: Color = Coral,
    track: Color = ChartTrack,
    height: Dp = 6.dp
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(track)
    ) {
        Box(
            Modifier
                .fillMaxWidth(ratio.coerceIn(0f, 1f))
                .height(height)
                .clip(RoundedCornerShape(height / 2))
                .background(color)
        )
    }
}

/** 原型里的胶囊开关（34×19） */
@Composable
fun LeafSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(width = 34.dp, height = 19.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (checked) Brush.horizontalGradient(listOf(com.shiguang.ledger.ui.theme.MintSoft, Mint))
                else Brush.horizontalGradient(listOf(Color(0xFFE7D8C6), Color(0xFFE7D8C6)))
            )
    ) {
        Box(
            Modifier
                .padding(start = if (checked) 17.dp else 2.dp, top = 2.dp)
                .size(15.dp)
                .clip(CircleShape)
                .background(Color.White)
                .shadow(1.dp, CircleShape)
        )
    }
}

/* ------------------------------------------------------------------ *
 * 图表
 * ------------------------------------------------------------------ */

data class DonutSlice(val value: Float, val color: Color)

/** 环形占比图（原型 05 屏圆环） */
@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    modifier: Modifier = Modifier,
    size: Dp = 116.dp,
    ringWidth: Dp = 15.dp,
    centerTop: String = "",
    centerValue: String = ""
) {
    val total = slices.sumOf { it.value.toDouble() }.toFloat().coerceAtLeast(0.0001f)
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = ringWidth.toPx()
            val d = this.size.minDimension - stroke
            val topLeft = Offset((this.size.width - d) / 2, (this.size.height - d) / 2)
            drawArc(
                color = ChartTrack,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = Size(d, d),
                style = Stroke(width = stroke)
            )
            var start = -90f
            slices.forEach { slice ->
                val sweep = slice.value / total * 360f
                if (sweep > 0f) {
                    drawArc(
                        color = slice.color,
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(d, d),
                        style = Stroke(width = stroke)
                    )
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerTop, style = TextStyle(fontSize = 9.sp, color = Ink2))
            Spacer(Modifier.height(2.dp))
            Text(
                centerValue,
                style = TextStyle(fontSize = 14.sp, color = Ink, fontWeight = FontWeight.Bold)
            )
        }
    }
}

/**
 * 平滑折线 + 渐变填充（原型 05 屏「近 7 天支出」）。
 * 用中点法画三次贝塞尔，不做拟合也不过度抖动。
 */
@Composable
fun SmoothAreaChart(
    values: List<Float>,
    modifier: Modifier = Modifier,
    color: Color = Coral,
    highlightLast: Boolean = true
) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val maxV = values.max().coerceAtLeast(0.0001f)
        val stepX = size.width / (values.size - 1)
        val topPad = 6.dp.toPx()
        val usable = size.height - topPad - 4.dp.toPx()

        val points = values.mapIndexed { i, v ->
            Offset(i * stepX, topPad + usable - (v / maxV) * usable)
        }

        val line = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.size - 1) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val midX = (p0.x + p1.x) / 2
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }

        val fill = Path().apply {
            addPath(line)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }
        drawPath(
            path = fill,
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0f)),
                startY = 0f,
                endY = size.height
            )
        )
        drawPath(
            path = line,
            color = color,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )

        if (highlightLast) {
            val last = points.last()
            drawCircle(color = CardPaper, radius = 3.dp.toPx(), center = last)
            drawCircle(color = color, radius = 3.dp.toPx(), center = last, style = Stroke(2.dp.toPx()))
        }
    }
}

/**
 * 折线图（2.2.1 统计页「近 7 天支出」用；2.2.2 每个点上方标注金额）。
 * 直线段连接相邻点，不做平滑拟合；每个点画小圆点，最后一个点空心高亮。
 * 点位按等宽槽居中排布，和下方按槽居中的日期一一对齐。
 */
@Composable
fun LineChart(
    values: List<Float>,
    modifier: Modifier = Modifier,
    color: Color = Coral,
    highlightLast: Boolean = true,
    labels: List<String> = emptyList(),
    labelColor: Color = Ink2,
    highlightLabelColor: Color = CoralDeep
) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val maxV = values.max().coerceAtLeast(0.0001f)
        val hasLabels = labels.size == values.size
        val slotW = size.width / values.size
        val topPad = if (hasLabels) 16.dp.toPx() else 6.dp.toPx()
        val bottomPad = 4.dp.toPx()
        val usable = (size.height - topPad - bottomPad).coerceAtLeast(1f)

        val points = values.mapIndexed { i, v ->
            Offset(slotW * (i + 0.5f), topPad + usable - (v / maxV) * usable)
        }

        val line = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
        }
        drawPath(
            path = line,
            color = color,
            style = Stroke(
                width = 2.2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        points.forEachIndexed { i, p ->
            if (i == points.lastIndex && highlightLast) {
                drawCircle(color = CardPaper, radius = 3.5.dp.toPx(), center = p)
                drawCircle(color = color, radius = 3.5.dp.toPx(), center = p, style = Stroke(2.dp.toPx()))
            } else {
                drawCircle(color = CardPaper, radius = 2.4.dp.toPx(), center = p)
                drawCircle(color = color, radius = 2.4.dp.toPx(), center = p)
            }
        }

        if (hasLabels) {
            points.forEachIndexed { i, p ->
                val isLast = i == points.lastIndex
                val layout = measurer.measure(
                    labels[i],
                    style = TextStyle(
                        fontSize = 8.sp,
                        color = if (isLast && highlightLast) highlightLabelColor else labelColor,
                        fontWeight = if (isLast && highlightLast) FontWeight.Bold else FontWeight.Medium
                    )
                )
                val x = (p.x - layout.size.width / 2f)
                    .coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
                val y = (p.y - 3.dp.toPx() - layout.size.height).coerceAtLeast(0f)
                drawText(layout, topLeft = Offset(x, y))
            }
        }
    }
}

/* ------------------------------------------------------------------ *
 * 记账键盘
 * ------------------------------------------------------------------ */

@Composable
fun Keypad(
    modifier: Modifier = Modifier,
    onKey: (Char) -> Unit,
    onBackspace: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf(".", "0", "⌫")
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                row.forEach { key ->
                    val isBack = key == "⌫"
                    val isFn = isBack || key == "."
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .drawBehind {
                                drawRoundRect(
                                    color = Color(0x1FC4A48A),
                                    topLeft = Offset(0f, 1.dp.toPx()),
                                    size = Size(size.width, size.height),
                                    cornerRadius = CornerRadius(10.dp.toPx())
                                )
                            }
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isFn) PaperDeep else CardPaper)
                            .tapable {
                                if (isBack) onBackspace() else onKey(key[0])
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            key,
                            style = TextStyle(
                                fontSize = if (isBack) 13.sp else 17.sp,
                                color = if (isBack) Color(0xFFB99A78) else Ink,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ *
 * 记账页分类格
 * ------------------------------------------------------------------ */

@Composable
fun CategoryTile(
    emoji: String,
    name: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) PinkBgSoft else Color.Transparent)
            .then(
                if (selected) Modifier.border(1.5.dp, com.shiguang.ledger.ui.theme.PinkLine, RoundedCornerShape(11.dp))
                else Modifier
            )
            .tapable { onClick() }
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopCenter) {
            StickerIcon(
                emoji = emoji,
                tint = if (selected) accent.copy(alpha = 0.22f) else PaperDeep,
                size = 37.dp,
                emojiScale = 0.46f
            )
            if (selected) {
                WashiTape(
                    style = TapeStyle.Clay,
                    width = 28.dp,
                    height = 10.dp,
                    rotate = -4f,
                    modifier = Modifier.offset(y = (-5).dp)
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            name,
            style = TextStyle(
                fontSize = 9.5.sp,
                color = if (selected) CoralDeep else Ink2,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            ),
            maxLines = 1
        )
    }
}

/* ------------------------------------------------------------------ *
 * 空态
 * ------------------------------------------------------------------ */

@Composable
fun EmptyHint(
    emoji: String,
    title: String,
    hint: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, fontSize = 30.sp)
        Spacer(Modifier.height(9.dp))
        Text(title, style = LType.HandSection.copy(color = Ink2))
        Spacer(Modifier.height(4.dp))
        Text(hint, style = LType.Tiny)
    }
}
