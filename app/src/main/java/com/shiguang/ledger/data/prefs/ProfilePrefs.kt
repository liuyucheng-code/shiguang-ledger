package com.shiguang.ledger.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 账本自己的资料：名字和头像。和一键记账的配置分开存，互不影响 */
private val Context.profileStore: DataStore<Preferences> by preferencesDataStore(name = "profile")

object ProfilePrefs {

    const val DEFAULT_NAME = "大哥的账本"
    const val DEFAULT_AVATAR = "🐰"

    /** 默认头像池：都是表情，跨设备渲染一致，不用打包图片资源 */
    val AVATARS = listOf(
        "🐰", "🐱", "🐻", "🦊", "🐼", "🐧",
        "🐨", "🌻", "🍑", "☕", "🌙", "🌵"
    )

    private val K_NAME = stringPreferencesKey("ledger_name")
    private val K_AVATAR = stringPreferencesKey("avatar")

    data class Profile(
        val ledgerName: String = DEFAULT_NAME,
        val avatar: String = DEFAULT_AVATAR
    )

    fun flow(ctx: Context): Flow<Profile> = ctx.profileStore.data.map { p ->
        Profile(
            ledgerName = p[K_NAME]?.takeIf { it.isNotBlank() } ?: DEFAULT_NAME,
            avatar = p[K_AVATAR]?.takeIf { it.isNotBlank() } ?: DEFAULT_AVATAR
        )
    }

    suspend fun setLedgerName(ctx: Context, v: String) =
        ctx.profileStore.edit {
            it[K_NAME] = v.trim().take(14).ifBlank { DEFAULT_NAME }
        }

    suspend fun setAvatar(ctx: Context, v: String) =
        ctx.profileStore.edit {
            it[K_AVATAR] = v.ifBlank { DEFAULT_AVATAR }
        }
}
