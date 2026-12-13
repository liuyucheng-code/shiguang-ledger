package com.shiguang.ledger.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.shiguang.ledger.data.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

/** 分类 + 已被多少笔账单用过。删除前要提示，避免用户以为账单也一起没了 */
data class CategoryStat(
    val id: Long,
    val name: String,
    val emoji: String,
    val type: Int,
    val archived: Boolean,
    val recordCount: Int
)

@Dao
interface CategoryDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY type, sortOrder, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE type = :type AND archived = 0 ORDER BY sortOrder, id")
    fun observeByType(type: Int): Flow<List<CategoryEntity>>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM categories WHERE type = :type AND archived = 0")
    suspend fun activeCount(type: Int): Int

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun findById(id: Long): CategoryEntity?

    /** 含归档：重建同名分类时先捞出来复活，绕开 (name, type) 唯一索引 */
    @Query("SELECT * FROM categories WHERE name = :name AND type = :type LIMIT 1")
    suspend fun findByName(name: String, type: Int): CategoryEntity?

    @Query("SELECT * FROM categories ORDER BY type, sortOrder, id")
    suspend fun all(): List<CategoryEntity>

    @Query("SELECT MAX(sortOrder) FROM categories WHERE type = :type")
    suspend fun maxSortOrder(type: Int): Int?

    @Query("UPDATE categories SET archived = 1 WHERE id = :id")
    suspend fun archive(id: Long)

    @Query("UPDATE categories SET archived = 0 WHERE id = :id")
    suspend fun restore(id: Long)

    @Query(
        """
        SELECT c.id AS id, c.name AS name, c.emoji AS emoji, c.type AS type,
               c.archived AS archived, COUNT(r.id) AS recordCount
        FROM categories c
        LEFT JOIN records r ON r.categoryId = c.id
        WHERE c.type = :type AND c.archived = 0
        GROUP BY c.id
        ORDER BY c.sortOrder, c.id
        """
    )
    fun observeStats(type: Int): Flow<List<CategoryStat>>
}
