package com.shiguang.ledger.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.shiguang.ledger.data.entity.LedgerEntity
import kotlinx.coroutines.flow.Flow

/** 账本 + 里面的账单数，管理页列表用 */
data class LedgerStat(
    val id: Long,
    val name: String,
    val emoji: String,
    val createdAt: Long,
    val sortOrder: Int,
    val recordCount: Int
)

@Dao
interface LedgerDao {

    @Insert
    suspend fun insert(ledger: LedgerEntity): Long

    @Insert
    suspend fun insertAll(ledgers: List<LedgerEntity>)

    @Update
    suspend fun update(ledger: LedgerEntity)

    @Query("SELECT * FROM ledgers ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<LedgerEntity>>

    @Query("SELECT * FROM ledgers ORDER BY sortOrder, id")
    suspend fun all(): List<LedgerEntity>

    @Query("SELECT * FROM ledgers WHERE id = :id")
    suspend fun findById(id: Long): LedgerEntity?

    @Query("SELECT * FROM ledgers WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): LedgerEntity?

    @Query("SELECT COUNT(*) FROM ledgers")
    suspend fun count(): Int

    @Query("SELECT MAX(sortOrder) FROM ledgers")
    suspend fun maxSortOrder(): Int?

    @Query("DELETE FROM ledgers WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query(
        """
        SELECT l.id AS id, l.name AS name, l.emoji AS emoji, l.createdAt AS createdAt,
               l.sortOrder AS sortOrder, COUNT(r.id) AS recordCount
        FROM ledgers l
        LEFT JOIN records r ON r.ledgerId = l.id
        GROUP BY l.id
        ORDER BY l.sortOrder, l.id
        """
    )
    fun observeStats(): Flow<List<LedgerStat>>
}
