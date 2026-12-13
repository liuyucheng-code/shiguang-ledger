package com.shiguang.ledger.service

/**
 * 悬浮球和确认卡之间的一个小开关：卡片弹出时把球从窗口里摘掉，
 * 免得挡住要点的按钮；卡片关掉再放回去。
 *
 * 同进程内的回调，不走广播，够用且没有序列化开销。
 */
object QuickBus {
    @Volatile
    var hideBall: (() -> Unit)? = null

    @Volatile
    var showBall: (() -> Unit)? = null
}
