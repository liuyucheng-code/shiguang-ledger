package com.shiguang.ledger.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 一笔账。
 *
 * 金额存「分」，正数；方向由 [type] 决定。
 * [externalId] 是为 M2 的自动记账预留的去重键：同一笔支付从无障碍、通知、短信三个入口
 * 抓到时，谁先写入谁占位，后来的 UPDATE 或直接丢弃。手工记账该字段为 null。
 */
@Entity(
    tableName = "records",
    indices = [
        Index("ledgerId"),
        Index("occurredAt"),
        Index("categoryId"),
        Index("accountId"),
        Index(value = ["externalId"], unique = true),
        Index("type")
    ]
)
data class RecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** 所属账本。老库升级上来的账单全部归到 id = 1 的默认账本 */
    @ColumnInfo(name = "ledgerId", defaultValue = "1")
    val ledgerId: Long = 1L,

    /** 金额，单位：分 */
    @ColumnInfo(name = "amountCents")
    val amountCents: Long,

    /** RecordType：0 支出 / 1 收入 / 2 转账 */
    val type: Int = 0,

    val categoryId: Long,
    val accountId: Long,

    val note: String = "",

    /** 账目发生时间（毫秒时间戳） */
    val occurredAt: Long,

    /** 入库时间，用于「撤消最近一笔」和调试排序 */
    val createdAt: Long = System.currentTimeMillis(),

    /** RecordSource：0 手动 / 1 自动识别 */
    val source: Int = 0,

    /** 自动识别得到的商户名，手工记账为 null */
    val merchant: String? = null,

    /** 自动识别的去重键，手工记账为 null */
    val externalId: String? = null
)
