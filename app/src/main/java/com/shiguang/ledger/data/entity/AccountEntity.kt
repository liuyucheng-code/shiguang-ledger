package com.shiguang.ledger.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 账户。余额不做冗余字段，一律由「初始余额 + 收入 - 支出」实时算出，
 * 这样删改任何一笔记录都不会把余额算错。
 */
@Entity(
    tableName = "accounts",
    indices = [Index("sortOrder")]
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val name: String,

    val emoji: String,

    /** AccountType：0 现金 / 1 储蓄卡 / 2 信用卡 / 3 虚拟账户 */
    val type: Int = 1,

    /** 初始余额（分），可正可负 */
    val initialCents: Long = 0,

    val sortOrder: Int = 0,

    val archived: Boolean = false
)
