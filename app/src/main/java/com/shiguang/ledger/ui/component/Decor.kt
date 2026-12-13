package com.shiguang.ledger.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiguang.ledger.ui.theme.HandFont
import com.shiguang.ledger.ui.theme.StickyText

/* ------------------------------------------------------------------ *
 * v2 装饰库：手帐风的所有「贴上去的东西」都放这里。
 * 全部是 Canvas / drawBehind 画的，不引图片资源。
 * ------------------------------------------------------------------ */

/** 胶带花色，对应原型 .t-coral / .t-mint / .t-butter / .t-sky / .t-lilac / .t-clay */
enum class TapeStyle { Coral, Mint, Butter, Sky, Lilac, Clay }

private fun tapeBase(style: TapeStyle): Color = when (style) {
    TapeStyle.Coral -> Color(0xFFFFEDE9)
    TapeStyle.Mint -> Color(0xFFF1FAF5)
    TapeStyle.Butter -> Color(0xFFFDF1DA)
    TapeStyle.Sky -> Color(0xFFEAF1FA)
    TapeStyle.Lilac -> Color(0xFFF6F1FC)
    TapeStyle.Clay -> Color(0xFFF6D3BE)
}

/**
 * 撕边胶带轮廓：左右两端做出不规则的缺口，中间整体轻微外扩，
 * 看起来像从一卷胶带上手撕下来的，而不是一个圆角矩形。
 */
private val TornTapeShape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val h = size.height
        val w = size.width
        val path = Path().apply {
            moveTo(0f, h * 0.10f)
            lineTo(w, 0f)
            lineTo(w * 0.972f, h * 0.24f)
            lineTo(w, h * 0.48f)
            lineTo(w * 0.958f, h * 0.74f)
            lineTo(w, h)
            lineTo(0f, h * 0.93f)
            lineTo(w * 0.032f, h * 0.70f)
            lineTo(0f, h * 0.44f)
            lineTo(w * 0.040f, h * 0.20f)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * 彩色纸胶带。
 * 斜条纹（珊瑚/薄荷）、竖条纹（雾蓝）、点阵（黄油）、格纹（藕紫）、渐层（砖橘）。
 */
@Composable
fun WashiTape(
    style: TapeStyle = TapeStyle.Coral,
    modifier: Modifier = Modifier,
    width: Dp = 68.dp,
    height: Dp = 21.dp,
    rotate: Float = 0f
) {
    Box(
        modifier = modifier
            .rotate(rotate)
            .size(width, height)
            .drawBehind {
                // 不用 Modifier.shadow：撕边形状的实时投影在低端机 / 模拟器上非常贵
                drawRoundRect(
                    color = Color(0x1FB28E76),
                    topLeft = Offset(0f, 1.2.dp.toPx()),
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
            }
            .clip(TornTapeShape)
            .background(tapeBase(style))
            .drawBehind {
                when (style) {
                    TapeStyle.Coral, TapeStyle.Mint -> {
                        val stripe = 6.dp.toPx()
                        val color = if (style == TapeStyle.Coral) Color(0xFFFFD6CF) else Color(0xFFCFEBE1)
                        var x = -size.height
                        while (x < size.width + size.height) {
                            drawLine(
                                color = color,
                                start = Offset(x, if (style == TapeStyle.Coral) 0f else size.height),
                                end = Offset(x + size.height, if (style == TapeStyle.Coral) size.height else 0f),
                                strokeWidth = stripe
                            )
                            x += stripe * 2
                        }
                    }

                    TapeStyle.Sky -> {
                        val stripe = 4.dp.toPx()
                        var x = 0f
                        while (x < size.width) {
                            drawRect(Color(0xFFCFDDF3), Offset(x, 0f), Size(stripe, size.height))
                            x += stripe * 2.4f
                        }
                    }

                    TapeStyle.Butter -> {
                        val step = 8.dp.toPx()
                        val r = 1.5.dp.toPx()
                        var y = step / 2
                        while (y < size.height + step) {
                            var x = (y / step % 2) * step / 2
                            while (x < size.width + step) {
                                drawCircle(Color(0xFFF3CB86), r, Offset(x, y))
                                x += step
                            }
                            y += step
                        }
                    }

                    TapeStyle.Lilac -> {
                        val cell = 4.5.dp.toPx()
                        var ix = 0
                        var x = 0f
                        while (x < size.width) {
                            var iy = 0
                            var y = 0f
                            while (y < size.height) {
                                if ((ix + iy) % 2 == 0) {
                                    drawRect(Color(0xFFE1D6F4), Offset(x, y), Size(cell, cell))
                                }
                                y += cell
                                iy++
                            }
                            x += cell
                            ix++
                        }
                    }

                    TapeStyle.Clay -> drawRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFFF8D6C2), Color(0xFFF0BE9F))),
                        size = size
                    )
                }
            }
    )
}

/**
 * 贴纸图标：白描边 + 彩色底 + 底部微投影，看起来像撕下来贴上去的一张。
 * [squircle] 为 true 时是圆角方块（列表菜单用），否则是圆形。
 */
@Composable
fun StickerIcon(
    emoji: String,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 37.dp,
    emojiScale: Float = 0.47f,
    corner: Dp? = null
) {
    val shape = if (corner == null) {
        androidx.compose.foundation.shape.CircleShape
    } else {
        RoundedCornerShape(corner)
    }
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
            .clip(shape)
            .background(Color(0xFFFFFDF8))
            .border(0.8.dp, Color(0x14A98A6C), shape)
            .padding(2.4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size - 4.8.dp)
                .clip(shape)
                .background(tint),
            contentAlignment = Alignment.Center
        ) {
            Text(emoji, fontSize = (size.value * emojiScale).sp)
        }
    }
}

/** 折角：卡片右下角卷起来的一小块纸 */
fun Modifier.dogEar(size: Dp = 15.dp, color: Color = Color(0xFFF6E6CD)): Modifier = drawBehind {
    val s = size.toPx()
    val w = this.size.width
    val h = this.size.height
    val path = Path().apply {
        moveTo(w, h - s)
        lineTo(w, h)
        lineTo(w - s, h)
        close()
    }
    drawPath(path, color)
    drawLine(
        color = Color(0x40FFFFFF),
        start = Offset(w - s, h),
        end = Offset(w, h - s),
        strokeWidth = 1.dp.toPx()
    )
}

/** 荧光笔：大金额背后那条半透明色块（轻微带角度） */
@Composable
fun MarkerHighlight(
    modifier: Modifier = Modifier,
    color: Color = Color(0xFFFBD68F),
    alpha: Float = 0.60f,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier.drawBehind {
            rotate(degrees = -1f) {
                drawRoundRect(
                    color = color.copy(alpha = alpha),
                    topLeft = Offset(-5.dp.toPx(), size.height * 0.54f),
                    size = Size(size.width + 10.dp.toPx(), size.height * 0.29f),
                    cornerRadius = CornerRadius(6.dp.toPx(), 3.dp.toPx())
                )
            }
        }
    ) { content() }
}

/** 标题下的手绘波浪线（挂在 Text 的 Modifier 上） */
fun Modifier.handUnderline(
    color: Color = Color(0xFFF0A79F),
    stroke: Dp = 1.8.dp,
    bottomGap: Dp = 2.5.dp
): Modifier = drawBehind {
    val y = size.height - bottomGap.toPx()
    val w = size.width
    val amp = stroke.toPx() * 1.15f
    val seg = w / 4f
    val path = Path().apply {
        moveTo(0f, y - amp * 0.3f)
        var x = 0f
        repeat(4) { i ->
            val dir = if (i % 2 == 0) -1f else 1f
            cubicTo(
                x + seg * 0.35f, y + amp * dir,
                x + seg * 0.65f, y + amp * dir,
                x + seg, y
            )
            x += seg
        }
    }
    drawPath(path, color, style = Stroke(width = stroke.toPx(), cap = StrokeCap.Round))
}

/**
 * 印章：虚线圆 + 手写体，用在「N 月已记账 / 已记 N 天」这类小结上。
 */
@Composable
fun StampBadge(
    lines: List<String>,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    rotate: Float = -9f,
    color: Color = Color(0xFFD2716A)
) {
    Box(
        modifier = modifier
            .rotate(rotate)
            .size(size)
            .drawBehind {
                val r = this.size.minDimension / 2 - 1.dp.toPx()
                val c = Offset(this.size.width / 2, this.size.height / 2)
                drawCircle(color.copy(alpha = 0.09f), r, c)
                drawCircle(
                    color = color.copy(alpha = 0.72f),
                    radius = r,
                    center = c,
                    style = Stroke(
                        width = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(3.dp.toPx(), 2.4.dp.toPx())
                        )
                    )
                )
                drawCircle(
                    color = color.copy(alpha = 0.28f),
                    radius = r - 3.dp.toPx(),
                    center = c,
                    style = Stroke(width = 0.9.dp.toPx())
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            lines.forEach { line ->
                Text(
                    line,
                    style = TextStyle(
                        fontFamily = HandFont,
                        fontSize = (size.value * 0.175f).sp,
                        lineHeight = (size.value * 0.20f).sp,
                        color = color.copy(alpha = 0.86f),
                        letterSpacing = 0.5.sp,
                        textAlign = TextAlign.Center
                    ),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** 咖啡杯印：留白处的一个淡圈，纯背景装饰 */
@Composable
fun CoffeeRing(
    modifier: Modifier = Modifier,
    size: Dp = 74.dp,
    alpha: Float = 0.16f,
    rotate: Float = 14f
) {
    Canvas(modifier = modifier.rotate(rotate).size(size)) {
        val base = Color(0xFFB07E56)
        val d = this.size.minDimension
        val stroke = d * 0.10f
        drawCircle(
            color = base.copy(alpha = alpha),
            radius = (d - stroke) / 2,
            style = Stroke(width = stroke)
        )
        drawCircle(
            color = base.copy(alpha = alpha * 0.75f),
            radius = (d - stroke) / 2 - stroke * 0.42f,
            style = Stroke(width = stroke * 0.16f)
        )
    }
}

/**
 * 拍立得相框：白框 + 渐变照片 + 手写日期，用来做「账本封面」。
 */
@Composable
fun PolaroidCard(
    emoji: String,
    caption: String,
    modifier: Modifier = Modifier,
    rotate: Float = -1.4f,
    decorEmojis: List<String> = emptyList(),
    photoBrush: Brush = Brush.linearGradient(
        listOf(Color(0xFFFFE3D7), Color(0xFFFCE9C9), Color(0xFFE4F1E9))
    ),
    photoHeight: Dp = 74.dp
) {
    Box(
        modifier = modifier
            .rotate(rotate)
            .drawBehind {
                drawRoundRect(
                    color = Color(0x26BE9A78),
                    topLeft = Offset(0f, 2.dp.toPx()),
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(5.dp.toPx())
                )
            }
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0xFFFFFDF7))
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 21.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(photoHeight)
                    .clip(RoundedCornerShape(3.dp))
                    .background(photoBrush),
                contentAlignment = Alignment.Center
            ) {
                Text(emoji, fontSize = (photoHeight.value * 0.48f).sp)
                if (decorEmojis.isNotEmpty()) {
                    Text(
                        decorEmojis[0],
                        fontSize = 15.sp,
                        modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                    )
                }
                if (decorEmojis.size > 1) {
                    Text(
                        decorEmojis[1],
                        fontSize = 14.sp,
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    )
                }
            }
            Text(
                caption,
                style = TextStyle(
                    fontFamily = HandFont,
                    fontSize = 12.sp,
                    color = StickyText,
                    letterSpacing = 1.sp
                ),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}
