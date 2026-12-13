package com.shiguang.ledger.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 分类。parentId 为 null 表示一级分类，非 null 表示挂在某个一级分类下。
 * type 区分支出分类与收入分类（同一套表，靠 type 过滤）。
 */
@Entity(
    tableName = "categories",
    indices = [Index("type"), Index("sortOrder"), Index(value = ["name", "type"], unique = true)]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val name: String,

    /** emoji 图标，单字符 */
    val emoji: String,

    /** 0 支出 / 1 收入 */
    val type: Int = 0,

    val parentId: Long? = null,

    val sortOrder: Int = 0,

    /** 归档而非删除，避免历史记录的 categoryId 悬空 */
    val archived: Boolean = false
)
