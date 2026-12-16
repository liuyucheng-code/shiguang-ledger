package com.shiguang.ledger.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.shiguang.ledger.data.prefs.SettingsPrefs

/**
 * 把设置页选的字号倍率套到整个 Compose 树上。
 * 全 App 的文字都是 sp，改 LocalDensity.fontScale 就能一处生效；
 * 倍率是乘在系统字号上的，系统调大过字号的用户不会被吃掉设置。
 */
@Composable
fun AppFontScale(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val settings by SettingsPrefs.flow(ctx).collectAsState(initial = SettingsPrefs.Settings())
    val base = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = base.density,
            fontScale = base.fontScale * settings.fontScale
        )
    ) {
        content()
    }
}
