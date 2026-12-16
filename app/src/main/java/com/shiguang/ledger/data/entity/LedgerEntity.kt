package com.shiguang.ledger.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 账本。默认只有一个「日常账本」，用户可以为出差、装修、婚礼等场景另开一本。
 *
 * 隔离口径：账单按 [RecordEntity.ledgerId] 归到某本账里，首页 / 账单 / 统计 / 日历 / 我的
 * 只读当前账本；账户和分类是全局共用的（出差也用微信、支付宝，余额按全部账单算）。
 */
@Entity(
    tableName = "ledgers",
    indices = [Index("sortOrder")]
)
data class LedgerEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val name: String,

    /** 账本图标，emoji 单字符 */
    val emoji: String = "📒",

    val createdAt: Long = System.currentTimeMillis(),

    val sortOrder: Int = 0
)
