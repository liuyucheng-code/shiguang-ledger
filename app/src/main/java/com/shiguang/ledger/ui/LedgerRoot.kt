package com.shiguang.ledger.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.shiguang.ledger.ui.component.TapeStyle
import com.shiguang.ledger.ui.component.WashiTape
import com.shiguang.ledger.ui.component.tapable
import com.shiguang.ledger.ui.page.backup.BackupScreen
import com.shiguang.ledger.ui.page.bills.BillsScreen
import com.shiguang.ledger.ui.page.calendar.CalendarScreen
import com.shiguang.ledger.ui.page.home.HomeScreen
import com.shiguang.ledger.ui.page.mine.AccountManagerScreen
import com.shiguang.ledger.ui.page.mine.CategoryManagerScreen
import com.shiguang.ledger.ui.page.mine.DataTransferScreen
import com.shiguang.ledger.ui.page.mine.LedgerManagerScreen
import com.shiguang.ledger.ui.page.mine.MineScreen
import com.shiguang.ledger.ui.page.record.RecordScreen
import com.shiguang.ledger.ui.page.settings.SettingsScreen
import com.shiguang.ledger.ui.page.stats.StatsScreen
import com.shiguang.ledger.ui.theme.CardPaper
import com.shiguang.ledger.ui.theme.CoralDeep
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.Paper

object Route {
    const val HOME = "home"
    const val BILLS = "bills"
    const val RECORD = "record?recordId={recordId}"
    const val STATS = "stats"
    const val CALENDAR = "calendar"
    const val MINE = "mine"

    /** 我的页的二级页 */
    const val ACCOUNTS = "accounts"
    const val CATEGORIES = "categories"
    const val DATA = "data"
    const val LEDGERS = "ledgers"
    const val BACKUP = "backup"

    /** 设置页 */
    const val SETTINGS = "settings"

    fun record(recordId: Long = 0L) = "record?recordId=$recordId"
}

private data class TabItem(val route: String, val emoji: String, val label: String)

private val tabs = listOf(
    TabItem(Route.HOME, "🏠", "首页"),
    TabItem(Route.STATS, "📊", "统计"),
    TabItem(Route.CALENDAR, "📅", "日历"),
    TabItem(Route.MINE, "👤", "我的")
)

@Composable
fun LedgerRoot() {
    val nav = rememberNavController()
    val backStackEntry by nav.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showTabBar = currentRoute in tabs.map { it.route }

    val ctx = LocalContext.current
    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    Scaffold(
        containerColor = Paper,
        bottomBar = {
            if (showTabBar) {
                LedgerTabBar(current = currentRoute) { nav.switchTab(it) }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Route.HOME,
            modifier = Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())
        ) {
            composable(Route.HOME) {
                HomeScreen(
                    onAdd = { nav.navigate(Route.record()) },
                    onOpenBills = { nav.switchTab(Route.BILLS) },
                    onOpenRecord = { nav.navigate(Route.record(it)) }
                )
            }
            composable(Route.BILLS) {
                BillsScreen(
                    onBack = { nav.popBackStack() },
                    onOpenRecord = { nav.navigate(Route.record(it)) }
                )
            }
            composable(
                route = Route.RECORD,
                arguments = listOf(navArgument("recordId") {
                    type = NavType.LongType
                    defaultValue = 0L
                })
            ) { entry ->
                val id = entry.arguments?.getLong("recordId") ?: 0L
                RecordScreen(
                    recordId = id,
                    onClose = { nav.popBackStack() },
                    onSaved = { msg ->
                        // 保存成功后回到上一页；如果是从深链直接进来的，兜底回首页
                        val popped = nav.popBackStack()
                        if (!popped) nav.navigate(Route.HOME) { popUpTo(0) }
                        toast(msg)
                    }
                )
            }
            composable(Route.STATS) { StatsScreen() }
            composable(Route.CALENDAR) { CalendarScreen() }
            composable(Route.MINE) {
                MineScreen(
                    onToast = { toast(it) },
                    onOpenAccounts = { nav.navigate(Route.ACCOUNTS) },
                    onOpenCategories = { nav.navigate(Route.CATEGORIES) },
                    onOpenData = { nav.navigate(Route.DATA) },
                    onOpenLedgers = { nav.navigate(Route.LEDGERS) },
                    onOpenSettings = { nav.navigate(Route.SETTINGS) },
                    onOpenBackup = { nav.navigate(Route.BACKUP) }
                )
            }
            composable(Route.SETTINGS) {
                SettingsScreen(
                    onBack = { nav.popBackStack() },
                    onToast = { toast(it) }
                )
            }
            composable(Route.LEDGERS) {
                LedgerManagerScreen(
                    onBack = { nav.popBackStack() },
                    onToast = { toast(it) }
                )
            }
            composable(Route.ACCOUNTS) {
                AccountManagerScreen(
                    onBack = { nav.popBackStack() },
                    onToast = { toast(it) }
                )
            }
            composable(Route.CATEGORIES) {
                CategoryManagerScreen(
                    onBack = { nav.popBackStack() },
                    onToast = { toast(it) }
                )
            }
            composable(Route.DATA) {
                DataTransferScreen(
                    onBack = { nav.popBackStack() },
                    onToast = { toast(it) }
                )
            }
            composable(Route.BACKUP) {
                BackupScreen(
                    onBack = { nav.popBackStack() },
                    onToast = { toast(it) }
                )
            }
        }
    }
}

/** 底部 Tab：整条奶白卡片，顶部圆角 24，往上打一层柔光（原型 .tabbar） */
@Composable
private fun LedgerTabBar(current: String?, onSelect: (String) -> Unit) {
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Paper)
            .navigationBarsPadding()
    ) {
        Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 8.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color(0x2EC6A68C),
                    spotColor = Color(0x2EC6A68C)
                )
                .clip(shape)
                .background(CardPaper)
                .padding(start = 4.dp, end = 4.dp, top = 7.dp, bottom = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val selected = current == tab.route
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .tapable { onSelect(tab.route) }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (selected) {
                            Box(
                                Modifier
                                    .size(width = 38.dp, height = 27.dp)
                                    .rotate(-3f)
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(Color(0xFFFFE4DF))
                            )
                        }
                        Text(
                            tab.emoji,
                            fontSize = 18.sp,
                            modifier = if (selected) Modifier else Modifier.alpha(0.55f)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        tab.label,
                        style = TextStyle(
                            fontSize = 9.5.sp,
                            color = if (selected) CoralDeep else Ink3,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    )
                }
            }
        }
        WashiTape(
            style = TapeStyle.Coral,
            modifier = Modifier.align(Alignment.TopStart).offset(x = 2.dp, y = (-7).dp),
            width = 40.dp,
            height = 13.dp,
            rotate = -8f
        )
        }
    }
}

private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        popUpTo(graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
