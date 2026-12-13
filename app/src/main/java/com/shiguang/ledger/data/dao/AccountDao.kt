package com.shiguang.ledger.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.shiguang.ledger.data.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

/**
 * 账户列表 + 实时余额。
 * 余额 = 初始余额 + 收入 - 支出，查询时算，不落库（理由见 AccountEntity 注释）。
 * recordCount 给「删除」确认文案用。
 */
data class AccountStat(
    val id: Long,
    val name: String,
    val emoji: String,
    val type: Int,
    val initialCents: Long,
    val archived: Boolean,
    val netCents: Long,
    val recordCount: Int
) {
    val balanceCents: Long get() = initialCents + netCents
}

@Dao
interface AccountDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(account: AccountEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(accounts: List<AccountEntity>)

    @Update
    suspend fun update(account: AccountEntity)

    @Query("SELECT * FROM accounts WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM accounts WHERE archived = 0")
    suspend fun activeCount(): Int

    @Query("SELECT * FROM accounts ORDER BY sortOrder, id LIMIT 1")
    suspend fun firstAccount(): AccountEntity?

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun findById(id: Long): AccountEntity?

    /** 含归档，导入时按名字对齐用 */
    @Query("SELECT * FROM accounts ORDER BY sortOrder, id")
    suspend fun all(): List<AccountEntity>

    @Query("SELECT MAX(sortOrder) FROM accounts")
    suspend fun maxSortOrder(): Int?

    /** 归档而不是 DELETE：历史账单联表还能查到名字 */
    @Query("UPDATE accounts SET archived = 1 WHERE id = :id")
    suspend fun archive(id: Long)

    @Query("UPDATE accounts SET archived = 0 WHERE id = :id")
    suspend fun restore(id: Long)

    @Query(
        """
        SELECT a.id AS id, a.name AS name, a.emoji AS emoji, a.type AS type,
               a.initialCents AS initialCents, a.archived AS archived,
               COALESCE(SUM(CASE WHEN r.type = 1 THEN r.amountCents
                                 WHEN r.type = 0 THEN -r.amountCents
                                 ELSE 0 END), 0) AS netCents,
               COUNT(r.id) AS recordCount
        FROM accounts a
        LEFT JOIN records r ON r.accountId = a.id
        WHERE a.archived = 0
        GROUP BY a.id
        ORDER BY a.sortOrder, a.id
        """
    )
    fun observeStats(): Flow<List<AccountStat>>
}
