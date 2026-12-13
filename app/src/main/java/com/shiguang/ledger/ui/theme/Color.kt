package com.shiguang.ledger.ui.theme

import androidx.compose.ui.graphics.Color

// 色值全部取自 prototype/ui-v2.html 的 :root（v2 手帐装饰版），改 UI 时以原型为准，别在这里自创。

// ---- 纸 ----
val Paper = Color(0xFFFBEFDB)
val Paper2 = Color(0xFFFDF6E8)
val CardPaper = Color(0xFFFFFCF4)
val CardEdge = Color(0xFFF5E4CB)
val ChipPaper = Color(0xFFFBF0DE)
val PaperDeep = Color(0xFFF7E7CE)

// ---- 墨 ----
val Ink = Color(0xFF54423A)
val Ink2 = Color(0xFF9C8577)
val Ink3 = Color(0xFFC0AE9D)

// ---- 珊瑚粉 ----
val Coral = Color(0xFFF0837B)      // 主按钮渐变底 / 虚线高亮
val CoralLight = Color(0xFFFAA097) // 主按钮渐变顶
val CoralDeep = Color(0xFFD9695F)  // 金额文字
val Pink = Color(0xFFF0837B)       // 图表主色
val PinkSoft = Color(0xFFF3B5AE)
val PinkBg = Color(0xFFFFDCD6)
val PinkBgSoft = Color(0xFFFFF1EE)
val PinkLine = Color(0xFFF6C9C1)
val CoralBg = Color(0xFFFFE7E3)

// ---- 薄荷绿 ----
val Mint = Color(0xFF4FAE9B)
val MintSoft = Color(0xFF7FD0BF)
val MintBg = Color(0xFFD8F0E8)
val MintDeep = Color(0xFF3F9587)

// ---- 奶油黄 ----
val Butter = Color(0xFFE8B45F)
val ButterBg = Color(0xFFFCEBC8)
val ButterDeep = Color(0xFFD9982F)
val ButterText = Color(0xFF9A7B4E)

// ---- 新增：砖橘 / 抹茶 / 雾蓝 / 藕紫 ----
val Clay = Color(0xFFD9825F)
val ClayBg = Color(0xFFFBE3D6)
val Matcha = Color(0xFF8CAE74)
val MatchaBg = Color(0xFFE7F1DD)
val Sky = Color(0xFF7C9FD1)
val SkyBg = Color(0xFFE2EBF8)

// ---- 其他粉彩 ----
val BlueBg = Color(0xFFE2EBF8)
val LilacBg = Color(0xFFECE4F7)
val Lilac = Color(0xFFA48BCB)
val Periwinkle = Color(0xFFA9B8E0)

// ---- 线 ----
val Line = Color(0xFFEAD5B8)
val LineDeep = Color(0xFFE6D3BB)
val ChartTrack = Color(0xFFF3E7D7)

// 便利贴 / 胶带
val StickyBg = Color(0xFFFDF0C9)
val StickyBgDeep = Color(0xFFF8DFA8)
val StickyText = Color(0xFF93703F)
val TapeTint = Color(0x88F9CBC7)

/** 分类图标底色按 id 轮转，v2 扩到 6 色（黄/薄荷/粉/雾蓝/藕紫/抹茶） */
private val pastels = listOf(ButterBg, MintBg, PinkBg, SkyBg, LilacBg, MatchaBg)

fun pastelFor(key: Long): Color = pastels[(key.mod(pastels.size.toLong())).toInt()]

fun pastelIndexFor(key: Long): Int = (key.mod(pastels.size.toLong())).toInt()
