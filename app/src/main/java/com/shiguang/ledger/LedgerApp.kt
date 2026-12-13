package com.shiguang.ledger

import android.app.Application
import com.shiguang.ledger.data.AppDatabase
import com.shiguang.ledger.data.prefs.SetupPrefs
import com.shiguang.ledger.data.repo.LedgerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LedgerApp : Application() {

    lateinit var repo: LedgerRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        repo = LedgerRepository(AppDatabase.get(this))
        // 首次启动播种分类和账户，老库补 M1.8 追加的默认分类。放 IO 线程，别拖冷启动。
        appScope.launch {
            repo.seedIfEmpty()
            if (!SetupPrefs.defaultsV2Done(this@LedgerApp)) {
                repo.addExtraDefaultCategories()
                SetupPrefs.markDefaultsV2Done(this@LedgerApp)
            }
        }
    }
}
