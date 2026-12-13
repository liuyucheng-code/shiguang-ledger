package com.shiguang.ledger.ocr

/**
 * 屏幕上的一块文字 + 它在屏幕上的位置。
 *
 * 位置不是可有可无的装饰，是识别准确率的主要来源：
 * - 付款页的金额几乎总是整页字号最大的那一块（[height] 当字号代理用）
 * - 商户名几乎总是在金额正上方
 * - 状态栏、通知栏、输入法的文字要整块丢掉
 *
 * [left]/[top]/[right]/[bottom] 都是屏幕像素。只有文字没有坐标时（退化输入），
 * 四个值留 0，[hasBounds] 为 false，解析器会自动退回到纯文本逻辑。
 */
data class UiNode(
    val text: String,
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0
) {
    val width: Int get() = (right - left).coerceAtLeast(1)
    val height: Int get() = (bottom - top).coerceAtLeast(1)
    val cx: Int get() = (left + right) / 2
    val cy: Int get() = (top + bottom) / 2

    /** 是否带真实坐标 */
    val hasBounds: Boolean get() = right > left && bottom > top
}
