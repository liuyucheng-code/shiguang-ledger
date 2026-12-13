package com.shiguang.ledger.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.shiguang.ledger.data.dao.AccountDao
import com.shiguang.ledger.data.dao.CategoryDao
import com.shiguang.ledger.data.dao.RecordDao
import com.shiguang.ledger.data.entity.AccountEntity
import com.shiguang.ledger.data.entity.CategoryEntity
import com.shiguang.ledger.data.entity.RecordEntity

@Database(
    entities = [RecordEntity::class, CategoryEntity::class, AccountEntity::class],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun recordDao(): RecordDao
    abstract fun categoryDao(): CategoryDao
    abstract fun accountDao(): AccountDao

    companion object {
        private const val DB_NAME = "shiguang.db"

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context.applicationContext).also { instance = it }
            }

        private fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, DB_NAME)
                // M1 阶段还没发过版，改结构直接重建，省掉迁移样板。
                // M2 起必须改成 addMigrations(...)，否则用户数据会被清空。
                .fallbackToDestructiveMigration()
                .build()
    }
}
