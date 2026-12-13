package com.shiguang.ledger.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shiguang.ledger.LedgerApp

/**
 * M1 阶段用手写容器代替 Hilt：整个 app 只有一个 Repository，注入点多不到五处，
 * 引 Hilt 的收益还抵不上它带来的构建复杂度。M2 接入无障碍/通知/短信三个服务时
 * 再换成 Hilt——那时 Service、BroadcastReceiver 也要拿 Repository，才是它该上场的时候。
 */
@Composable
inline fun <reified T : ViewModel> ledgerViewModel(
    crossinline create: (com.shiguang.ledger.data.repo.LedgerRepository) -> T
): T {
    val app = LocalContext.current.applicationContext as LedgerApp
    return viewModel(
        factory = viewModelFactory {
            initializer { create(app.repo) }
        }
    )
}
