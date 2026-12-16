package com.shiguang.ledger.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.shiguang.ledger.data.dao.AccountDao
import com.shiguang.ledger.data.dao.CategoryDao
import com.shiguang.ledger.data.dao.LedgerDao
import com.shiguang.ledger.data.dao.RecordDao
import com.shiguang.ledger.data.entity.AccountEntity
import com.shiguang.ledger.data.entity.CategoryEntity
import com.shiguang.ledger.data.entity.LedgerEntity
import com.shiguang.ledger.data.entity.RecordEntity

@Database(
    entities = [RecordEntity::class, CategoryEntity::class, AccountEntity::class, LedgerEntity::class],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun recordDao(): RecordDao
    abstract fun categoryDao(): CategoryDao
    abstract fun accountDao(): AccountDao
    abstract fun ledgerDao(): LedgerDao

    companion object {
        private const val DB_NAME = "shiguang.db"

        /**
         * 1 -> 2：多账本。
         * 建 ledgers 表、插一本默认账本（id 固定 1）、records 加 ledgerId 并把老账单全归到 1。
         * 不重建表、不清库，升级后原来的账单、账户、分类原样保留。
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ledgers` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`emoji` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ledgers_sortOrder` ON `ledgers` (`sortOrder`)"
                )
                db.execSQL(
                    "INSERT INTO `ledgers` (`id`, `name`, `emoji`, `createdAt`, `sortOrder`) " +
                        "VALUES (1, '${SeedData.DEFAULT_LEDGER_NAME}', '${SeedData.DEFAULT_LEDGER_EMOJI}', " +
                        "${System.currentTimeMillis()}, 0)"
                )
                db.execSQL(
                    "ALTER TABLE `records` ADD COLUMN `ledgerId` INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_records_ledgerId` ON `records` (`ledgerId`)"
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context.applicationContext).also { instance = it }
            }

        private fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
