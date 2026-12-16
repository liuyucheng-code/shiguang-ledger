package com.shiguang.ledger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.shiguang.ledger.data.prefs.QuickPrefs
import com.shiguang.ledger.service.QuickBallService
import com.shiguang.ledger.ui.LedgerRoot
import com.shiguang.ledger.ui.theme.AppFontScale
import com.shiguang.ledger.ui.theme.LedgerTheme
import com.shiguang.ledger.ui.theme.Paper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // 手机重启、应用被系统回收后，开关还是「开」的，这里把悬浮球拉起来
        lifecycleScope.launch {
            val cfg = QuickPrefs.flow(this@MainActivity).first()
            if (cfg.enabled) {
                runCatching { QuickBallService.start(this@MainActivity) }
            }
        }

        setContent {
            AppFontScale {
                LedgerTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = Paper) {
                        androidx.compose.foundation.layout.Box(
                            Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.systemBars)
                        ) {
                            LedgerRoot()
                        }
                    }
                }
            }
        }
    }
}
