package com.shiguang.ledger.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** 当前正在用哪本账。账本本身存在 Room 的 ledgers 表里，这里只记一个 id */
private val Context.ledgerStore: DataStore<Preferences> by preferencesDataStore(name = "ledger")

object LedgerPrefs {

    /** 升级上来的老库第一本账固定是 id = 1（迁移脚本里写死） */
    const val DEFAULT_ID = 1L

    private val K_CURRENT = longPreferencesKey("current_id")

    fun currentFlow(ctx: Context): Flow<Long> = ctx.ledgerStore.data.map { p ->
        p[K_CURRENT] ?: DEFAULT_ID
    }

    suspend fun currentNow(ctx: Context): Long = currentFlow(ctx).first()

    suspend fun setCurrent(ctx: Context, id: Long) =
        ctx.ledgerStore.edit { it[K_CURRENT] = id }
}
