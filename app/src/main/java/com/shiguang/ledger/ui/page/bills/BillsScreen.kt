package com.shiguang.ledger.ui.page.bills

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.Money
import com.shiguang.ledger.data.dao.RecordItem
import com.shiguang.ledger.data.prefs.SettingsPrefs
import com.shiguang.ledger.ui.component.CoffeeRing
import com.shiguang.ledger.ui.component.EmptyHint
import com.shiguang.ledger.ui.component.LedgerRow
import com.shiguang.ledger.ui.component.PaperCard
import com.shiguang.ledger.ui.component.StatStrip
import com.shiguang.ledger.ui.component.StripItem
import com.shiguang.ledger.ui.component.TapeStyle
import com.shiguang.ledger.ui.component.WashiTape
import com.shiguang.ledger.ui.component.dogEar
import com.shiguang.ledger.ui.component.paperBackdrop
import com.shiguang.ledger.ui.component.recordMeta
import com.shiguang.ledger.ui.component.recordTitle
import com.shiguang.ledger.ui.component.tapable
import com.shiguang.ledger.ui.ledgerViewModel
import com.shiguang.ledger.ui.theme.CardEdge
import com.shiguang.ledger.ui.theme.CardPaper
import com.shiguang.ledger.ui.theme.CoralDeep
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink2
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.LType
import com.shiguang.ledger.ui.theme.Line
import com.shiguang.ledger.ui.theme.Mint
import com.shiguang.ledger.ui.theme.pastelFor
import java.time.LocalDate
import kotlinx.coroutines.delay

@Composable
fun BillsScreen(onBack: () -> Unit, onOpenRecord: (Long) -> Unit) {
    val vm = ledgerViewModel { BillsViewModel(it) }
    val state by vm.state.collectAsState()
    val ctx = LocalContext.current
    val settings by SettingsPrefs.flow(ctx).collectAsState(initial = SettingsPrefs.Settings())

    // 隐藏金额：点一下临时显示 5 秒，再点重新计时
    var peek by remember { mutableStateOf(false) }
    var peekTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(peekTick) {
        if (peek) {
            delay(5_000)
            peek = false
        }
    }
    val masked = settings.hideAmount && !peek
    val reveal = {
        peek = true
        peekTick++
    }

    // 选中的分类筛选项，null = 全部
    var filterCategoryId by remember { mutableStateOf<Long?>(null) }

    // 分类筛选：只列本月出现过的分类，避免一排全是 0
    val cats = remember(state.records) {
        state.records.filter { it.type == 0 }
            .distinctBy { it.categoryId }
            .map { Triple(it.categoryId, it.categoryName, it.categoryEmoji) }
    }

    val grouped = remember(state.records, filterCategoryId) {
        val filtered = if (filterCategoryId == null) {
            state.records
        } else {
            state.records.filter { it.categoryId == filterCategoryId }
        }
        filtered.groupBy { ATime.localDate(it.occurredAt) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().paperBackdrop(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 22.dp)
    ) {
        item {
            BillsHeader(
                monthLabel = state.monthLabel,
                canGoNext = !state.isCurrentMonth,
                onBack = onBack,
                onPrev = {
                    filterCategoryId = null
                    vm.previousMonth()
                },
                onNext = {
                    filterCategoryId = null
                    vm.nextMonth()
                }
            )
        }

        item { Spacer(Modifier.height(8.dp)) }

        item {
            StatStrip(
                modifier = Modifier.tapable(enabled = masked) { reveal() },
                items = listOf(
                    StripItem("收入", if (masked) "****" else "+" + Money.format(state.income), Mint),
                    StripItem("支出", if (masked) "****" else Money.format(state.expense), CoralDeep),
                    StripItem("结余", if (masked) "****" else (if (state.balance >= 0) "+" else "") + Money.format(state.balance), Ink)
                )
            )
        }

        item { Spacer(Modifier.height(9.dp)) }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                IndexTab(text = "全部", selected = filterCategoryId == null) {
                    filterCategoryId = null
                }
                cats.forEach { (id, name, emoji) ->
                    IndexTab(
                        text = "$emoji $name",
                        selected = filterCategoryId == id
                    ) { filterCategoryId = id }
                }
            }
        }

        item { Spacer(Modifier.height(4.dp)) }

        if (state.records.isEmpty() && state.loaded) {
            item {
                EmptyHint(
                    emoji = "📭",
                    title = "这个月还没有账",
                    hint = "换个月看看，或者回首页记一笔"
                )
            }
        }

        grouped.entries.forEachIndexed { dayIndex, (date, items) ->
            item(key = "d-$date") {
                DayBlock(
                    date = date,
                    items = items,
                    tape = dayIndex == 0,
                    masked = masked,
                    onReveal = { reveal() },
                    onOpenRecord = onOpenRecord
                )
            }
        }
    }
}

/** 顶栏：‹ + 账单 + 月份胶囊（‹ 2026年12月 ›） */
@Composable
private fun BillsHeader(
    monthLabel: String,
    canGoNext: Boolean,
    onBack: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
        CoffeeRing(
            modifier = Modifier.align(Alignment.CenterEnd).offset(x = 18.dp, y = 26.dp),
            size = 62.dp,
            alpha = 0.13f,
            rotate = -18f
        )
        WashiTape(
            style = TapeStyle.Sky,
            modifier = Modifier.align(Alignment.BottomStart).offset(x = 6.dp, y = 2.dp),
            width = 46.dp,
            height = 11.dp,
            rotate = -4f
        )
        Text(
            "‹",
            style = TextStyle(fontSize = 26.sp, color = Ink2, lineHeight = 26.sp),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(30.dp)
                .tapable { onBack() }
        )
        Text("账单", style = LType.HandPage)
        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .clip(RoundedCornerShape(13.dp))
                .background(CardPaper)
                .padding(start = 6.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "‹",
                style = TextStyle(fontSize = 15.sp, color = Ink2),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .width(22.dp)
                    .tapable { onPrev() }
            )
            Text(
                monthLabel,
                style = TextStyle(fontSize = 10.sp, color = Ink, fontWeight = FontWeight.Medium)
            )
            Text(
                "›",
                style = TextStyle(fontSize = 15.sp, color = if (canGoNext) Ink2 else Ink3),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .width(22.dp)
                    .tapable(enabled = canGoNext) { onNext() }
            )
        }
    }
}

@Composable
private fun DayHeader(date: LocalDate, items: List<RecordItem>, masked: Boolean, onReveal: () -> Unit) {
    val total = items.filter { it.type == 0 }.sumOf { it.amountCents }
    val today = LocalDate.now()
    val label = "${date.monthValue}月${date.dayOfMonth}日"
    val relative = when (date) {
        today -> "今天"
        today.minusDays(1) -> "昨天"
        else -> ATime.weekdayLabel(date)
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        WashiTape(
            style = if (total > 0) TapeStyle.Coral else TapeStyle.Mint,
            width = 24.dp,
            height = 10.dp,
            rotate = -3f,
            modifier = Modifier.padding(bottom = 2.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(label, style = LType.Title.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold))
        Spacer(Modifier.width(5.dp))
        Text(relative, style = LType.Tiny.copy(fontSize = 10.5.sp))
        Spacer(Modifier.weight(1f))
        if (total > 0) {
            Text(
                if (masked) "支出 ****" else "支出 " + Money.format(total),
                style = LType.Tiny.copy(fontSize = 11.sp, color = Ink2),
                modifier = if (masked) Modifier.tapable { onReveal() }.padding(horizontal = 2.dp, vertical = 4.dp) else Modifier
            )
        }
    }
}

/** 一天的流水：日期头 + 一张白卡装下当天所有条目 */
@Composable
private fun DayBlock(
    date: LocalDate,
    items: List<RecordItem>,
    tape: Boolean,
    masked: Boolean,
    onReveal: () -> Unit,
    onOpenRecord: (Long) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        DayHeader(date, items, masked, onReveal)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth()) {
            PaperCard(
                modifier = Modifier.fillMaxWidth().then(if (tape) Modifier.rotate(-0.5f) else Modifier),
                corner = 15.dp,
                padding = PaddingValues(horizontal = 11.dp, vertical = 3.dp)
            ) {
                items.forEachIndexed { index, record ->
                    BillRow(
                        record = record,
                        showDivider = index != items.lastIndex,
                        masked = masked,
                        onReveal = onReveal,
                        onClick = { onOpenRecord(record.id) }
                    )
                }
            }
            if (tape) {
                WashiTape(
                    style = TapeStyle.Mint,
                    width = 46.dp,
                    height = 13.dp,
                    rotate = 2f,
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = (-7).dp)
                )
            }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 1.dp, y = 1.dp)
                    .size(16.dp)
                    .dogEar()
            )
        }
    }
}

/** 手帐索引页签：选中的那张上沿压一小条胶带 */
@Composable
private fun IndexTab(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(
        topStart = 9.dp,
        topEnd = 9.dp,
        bottomStart = 2.dp,
        bottomEnd = 2.dp
    )
    Box(contentAlignment = Alignment.TopCenter) {
        Text(
            text,
            style = TextStyle(
                fontSize = 9.5.sp,
                color = if (selected) CoralDeep else Ink2,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            ),
            maxLines = 1,
            modifier = Modifier
                .clip(shape)
                .background(if (selected) CardPaper else Color(0xFFFFF9EC))
                .border(1.dp, if (selected) CardEdge else Line.copy(alpha = 0.6f), shape)
                .tapable { onClick() }
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
        if (selected) {
            WashiTape(
                style = TapeStyle.Coral,
                width = 22.dp,
                height = 9.dp,
                rotate = -6f,
                modifier = Modifier.offset(y = (-5).dp)
            )
        }
    }
}

@Composable
private fun BillRow(
    record: RecordItem,
    showDivider: Boolean,
    masked: Boolean = false,
    onReveal: () -> Unit = {},
    onClick: () -> Unit
) {
    val isExpense = record.type != 1
    LedgerRow(
        emoji = record.categoryEmoji,
        emojiBg = pastelFor(record.categoryId),
        // 标题是商户，副行按「备注 · 支付方式 · 时间」排
        title = recordTitle(record),
        meta = recordMeta(record),
        amount = if (masked) "****" else Money.formatSigned(record.amountCents, isExpense),
        amountColor = if (isExpense) CoralDeep else Mint,
        showDivider = showDivider,
        onClick = onClick,
        onAmountClick = if (masked) onReveal else null
    )
}
