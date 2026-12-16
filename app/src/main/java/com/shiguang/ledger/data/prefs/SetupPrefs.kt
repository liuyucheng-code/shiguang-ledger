package com.shiguang.ledger.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * 只放「一次性升级做了没有」这类开关。
 * 单独一个 DataStore：不跟账本资料、一键记账配置搅在一起，
 * 以后加新的默认数据版本只在这里加 key。
 */
private val Context.setupStore: DataStore<Preferences> by preferencesDataStore(name = "setup")

object SetupPrefs {

    private val K_DEFAULTS_V2 = booleanPreferencesKey("defaults_v2_done")
    private val K_LEDGER_BOOTSTRAPPED = booleanPreferencesKey("ledger_bootstrapped")

    /** M1.8 追加分类是否已经补种过。补过一次就不再补，用户删掉的不会被强塞回来 */
    suspend fun defaultsV2Done(ctx: Context): Boolean =
        ctx.setupStore.data.map { it[K_DEFAULTS_V2] ?: false }.first()

    suspend fun markDefaultsV2Done(ctx: Context) =
        ctx.setupStore.edit { it[K_DEFAULTS_V2] = true }

    /**
     * 多账本首次启动是否已经把「账本资料」里原来的名字搬到第一本账上。
     * 只跑一次：之后用户把第一本改名，不会再被旧名字覆盖回去。
     */
    suspend fun ledgerBootstrapped(ctx: Context): Boolean =
        ctx.setupStore.data.map { it[K_LEDGER_BOOTSTRAPPED] ?: false }.first()

    suspend fun markLedgerBootstrapped(ctx: Context) =
        ctx.setupStore.edit { it[K_LEDGER_BOOTSTRAPPED] = true }
}
