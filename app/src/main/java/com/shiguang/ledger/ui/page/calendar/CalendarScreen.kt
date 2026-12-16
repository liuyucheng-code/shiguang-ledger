package com.shiguang.ledger.ui.page.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.Money
import com.shiguang.ledger.data.dao.RecordItem
import com.shiguang.ledger.ui.component.LedgerRow
import com.shiguang.ledger.ui.component.recordMeta
import com.shiguang.ledger.ui.component.recordTitle
import com.shiguang.ledger.ui.component.PaperCard
import com.shiguang.ledger.ui.component.StatStrip
import com.shiguang.ledger.ui.component.StripItem
import com.shiguang.ledger.ui.component.SubHeader
import com.shiguang.ledger.ui.component.paperBackdrop
import com.shiguang.ledger.ui.component.tapable
import com.shiguang.ledger.ui.ledgerViewModel
import com.shiguang.ledger.ui.theme.CardPaper
import com.shiguang.ledger.ui.theme.Coral
import com.shiguang.ledger.ui.theme.CoralDeep
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink2
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.LType
import com.shiguang.ledger.ui.theme.Mint
import com.shiguang.ledger.ui.theme.PinkBg
import com.shiguang.ledger.ui.theme.pastelFor

@Composable
fun CalendarScreen() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val vm = ledgerViewModel { CalendarViewModel(it, com.shiguang.ledger.data.prefs.SettingsPrefs.weekStartFlow(ctx)) }
    val state by vm.state.collectAsState()

    // ViewModel 可能跨天存活：回到前台时刷新「今天」，停留页面时每 30 秒再对一次表
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.refreshToday()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            vm.refreshToday()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().paperBackdrop(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 74.dp)
    ) {
        item { SubHeader(title = "记账日历", action = state.monthLabel) }

        item { Spacer(Modifier.height(4.dp)) }

        // 表头跟着「周起始日」走：周一在前或周日在前的两种排法
        item {
            val weekLabels = if (state.weekStart == com.shiguang.ledger.data.prefs.SettingsPrefs.WEEK_MONDAY) {
                listOf("一", "二", "三", "四", "五", "六", "日")
            } else {
                listOf("日", "一", "二", "三", "四", "五", "六")
            }
            Row(Modifier.fillMaxWidth()) {
                weekLabels.forEach {
                    Text(
                        it,
                        style = LType.Tiny.copy(fontSize = 8.5.sp),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item { Spacer(Modifier.height(3.dp)) }

        item {
            MonthGrid(
                firstOffset = state.firstOffset,
                daysInMonth = state.daysInMonth,
                today = state.todayDayOfMonth,
                selected = state.selectedDay,
                dayTotals = state.dayTotals,
                prevTail = state.prevTail,
                nextHead = state.nextHead,
                onSelect = { vm.selectDay(it) }
            )
        }

        item { Spacer(Modifier.height(10.dp)) }

        // 选中那天的明细
        item {
            PaperCard(padding = PaddingValues(horizontal = 11.dp, vertical = 9.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        state.selectedLabel,
                        style = LType.Title.copy(fontSize = 12.5.sp)
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (state.selectedExpense > 0) "支出 ${Money.format(state.selectedExpense)}" else "无支出",
                        style = LType.Tiny.copy(fontSize = 11.sp, color = Ink3)
                    )
                }
                Spacer(Modifier.height(4.dp))
                if (state.selectedRecords.isEmpty()) {
                    Text(
                        "这天没有记账，点上面「记一笔」可以补",
                        style = LType.Tiny.copy(fontSize = 9.5.sp, color = Ink3),
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    state.selectedRecords.forEachIndexed { index, record ->
                        DayRecord(record, showDivider = index != state.selectedRecords.lastIndex)
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(7.dp))
            Text(
                "有 · 的日期当天有记账",
                style = LType.Tiny.copy(fontSize = 10.5.sp, color = Ink3),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }

        item { Spacer(Modifier.height(8.dp)) }

        item {
            StatStrip(
                items = listOf(
                    StripItem("本月记了", "${state.recordDays} 天", Ink),
                    StripItem("漏记", "${state.missedDays} 天", CoralDeep),
                    StripItem("本月支出", Money.format(state.monthExpense).substringBefore('.'), CoralDeep)
                )
            )
        }
    }
}

@Composable
private fun MonthGrid(
    firstOffset: Int,
    daysInMonth: Int,
    today: Int,
    selected: Int,
    dayTotals: Map<Int, Long>,
    prevTail: List<Int>,
    nextHead: List<Int>,
    onSelect: (Int) -> Unit
) {
    val cells = buildList {
        prevTail.forEach { add(-it) }                    // 负数表示上月
        for (d in 1..daysInMonth) add(d)
        nextHead.forEach { add(100 + it) }               // 100+ 表示下月
    }
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { cell ->
                    when {
                        cell < 0 -> GhostCell((-cell).toString(), Modifier.weight(1f))
                        cell >= 100 -> GhostCell((cell - 100).toString(), Modifier.weight(1f))
                        else -> {
                            val isToday = cell == today
                            val isSelected = cell == selected
                            val hasRecord = (dayTotals[cell] ?: 0L) > 0
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .tapable { onSelect(cell) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isToday -> Coral
                                                isSelected -> PinkBg
                                                else -> Color.Transparent
                                            }
                                        )
                                ) {
                                    Text(
                                        cell.toString(),
                                        style = TextStyle(
                                            fontSize = 11.sp,
                                            color = when {
                                                isToday -> CardPaper
                                                isSelected -> CoralDeep
                                                else -> Ink
                                            },
                                            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(bottom = if (hasRecord) 3.dp else 0.dp)
                                    )
                                    if (hasRecord) {
                                        Box(
                                            Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 3.dp)
                                                .size(3.dp)
                                                .clip(CircleShape)
                                                .background(if (isToday) CardPaper else Color(0xFFEFB44A))
                                        )
                                    }
                                }
                                Spacer(Modifier.height(1.dp))
                            }
                        }
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun GhostCell(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.height(38.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = TextStyle(fontSize = 11.sp, color = Color(0xFFDDCBB6))
        )
    }
}

@Composable
private fun DayRecord(record: RecordItem, showDivider: Boolean) {
    val isExpense = record.type != 1
    LedgerRow(
        emoji = record.categoryEmoji,
        emojiBg = pastelFor(record.categoryId),
        title = recordTitle(record),
        meta = recordMeta(record),
        amount = Money.formatSigned(record.amountCents, isExpense),
        amountColor = if (isExpense) CoralDeep else Mint,
        showDivider = showDivider
    )
}
