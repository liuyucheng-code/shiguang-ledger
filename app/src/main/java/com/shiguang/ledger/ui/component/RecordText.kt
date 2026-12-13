package com.shiguang.ledger.ui.component

import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.dao.RecordItem

/**
 * 账目在列表里怎么显示，统一从这里出，免得首页 / 账单 / 日历三个地方各写一套。
 *
 * 字段顺序是**商户 → 备注 → 支付方式 → 时间**：
 * - 标题放商户（钱付给谁，扫一眼就知道这笔是什么）
 * - 副行依次是备注（买了什么）、支付方式、时间
 *
 * 老数据可能没有商户，那就退回备注，再退回分类名，保证不出现空行。
 */

/** 标题：商户 > 备注 > 分类名 */
fun recordTitle(r: RecordItem): String =
    r.merchant?.trim()?.takeIf { it.isNotEmpty() }
        ?: r.note.trim().takeIf { it.isNotEmpty() }
        ?: r.categoryName

/** 副行字段：备注（与标题重复时不重复显示）、支付方式、时间 */
private fun metaParts(r: RecordItem, withTime: Boolean): List<String> {
    val title = recordTitle(r)
    val note = r.note.trim()
    return buildList {
        if (note.isNotEmpty() && note != title) add(note)
        add(r.accountName)          // 账户名就是支付方式：微信 / 支付宝 / 银行卡 / 现金
        if (withTime) add(ATime.formatTime(r.occurredAt))
    }
}

/** 账单页那种不带日期的副行 */
fun recordMeta(r: RecordItem): String = metaParts(r, withTime = true).joinToString(" · ")

/** 首页那种前面还要带「12-06」的副行 */
fun recordMetaWithDay(r: RecordItem): String =
    (listOf(shortDay(r.occurredAt)) + metaParts(r, withTime = true)).joinToString(" · ")

private fun shortDay(millis: Long): String {
    val d = ATime.localDate(millis)
    return "%02d-%02d".format(d.monthValue, d.dayOfMonth)
}
