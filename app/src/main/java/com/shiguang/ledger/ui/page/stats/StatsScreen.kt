package com.shiguang.ledger.ui.page.stats

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.background
import java.util.Locale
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.Money
import com.shiguang.ledger.data.dao.RecordItem
import com.shiguang.ledger.data.prefs.SettingsPrefs
import com.shiguang.ledger.ui.component.DashedLine
import com.shiguang.ledger.ui.component.EmptyHint
import com.shiguang.ledger.ui.component.LineChart
import com.shiguang.ledger.ui.component.PaperCard
import com.shiguang.ledger.ui.component.SectionTitle
import com.shiguang.ledger.ui.component.SlimBar
import com.shiguang.ledger.ui.component.SubHeader
import com.shiguang.ledger.ui.component.recordTitle
import com.shiguang.ledger.ui.component.TapeStyle
import com.shiguang.ledger.ui.component.WashiTape
import com.shiguang.ledger.ui.component.paperBackdrop
import com.shiguang.ledger.ui.ledgerViewModel
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink2
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.LType
import com.shiguang.ledger.ui.theme.Mint
import com.shiguang.ledger.ui.theme.Pink
import com.shiguang.ledger.ui.theme.Butter
import com.shiguang.ledger.ui.theme.Coral
import com.shiguang.ledger.ui.theme.CoralDeep
import com.shiguang.ledger.ui.theme.Line
import com.shiguang.ledger.ui.theme.PaperDeep
import com.shiguang.ledger.ui.theme.PinkBg
import com.shiguang.ledger.ui.theme.PinkBgSoft
import com.shiguang.ledger.ui.theme.Periwinkle

/** 折线图上方的金额标签：整数不带小数，非整数最多两位、去掉末尾 0（12.50 -> 12.5） */
private fun weekLabel(cents: Long): String {
    if (cents <= 0L) return "0"
    val yuan = cents / 100
    val fen = cents % 100
    return when {
        fen == 0L -> "%,d".format(Locale.CHINA, yuan)
        fen % 10 == 0L -> "%,d.%d".format(Locale.CHINA, yuan, fen / 10)
        else -> "%,d.%02d".format(Locale.CHINA, yuan, fen)
    }
}

/** 近 6 个月里历史月份的柱子，淡珊瑚；本月用 Coral */
private val MonthPastBar = Color(0xFFF2C6BA)

/** 分类排行的柱子配色 */
private val rankBarColors = listOf(Pink, Butter, Mint, Periwinkle)

@Composable
fun StatsScreen() {
    val vm = ledgerViewModel { StatsViewModel(it) }
    val state by vm.state.collectAsState()
    val ctx = LocalContext.current
    val settings by SettingsPrefs.flow(ctx).collectAsState(initial = SettingsPrefs.Settings())
    val masked = settings.hideAmount

    LazyColumn(
        modifier = Modifier.fillMaxSize().paperBackdrop(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 74.dp)
    ) {
        item {
            Box(Modifier.fillMaxWidth()) {
                SubHeader(title = "统计", action = state.monthLabel)
                WashiTape(
                    style = TapeStyle.Butter,
                    width = 42.dp,
                    height = 12.dp,
                    rotate = -8f,
                    modifier = Modifier.align(Alignment.TopStart).offset(x = (-20).dp, y = (-2).dp)
                )
            }
        }
        item { Spacer(Modifier.height(6.dp)) }

        if (state.expense == 0L && state.loaded) {
            item { EmptyHint(emoji = "🌱", title = "这个月还没有支出", hint = "记几笔就能看到占比和趋势了") }
            return@LazyColumn
        }

        // ---- 近 7 天 ----
        item {
            PaperCard {
                Row(Modifier.fillMaxWidth()) {
                    Text("近 7 天支出", style = LType.Tiny.copy(fontSize = 9.5.sp, color = Ink2))
                    Spacer(Modifier.weight(1f))
                    val pct = state.weekSavePercent
                    Text(
                        when {
                            pct > 0 -> "↓ 比上周节省 $pct%"
                            pct < 0 -> "↑ 比上周多花 ${-pct}%"
                            else -> "与上周持平"
                        },
                        style = LType.Tiny.copy(fontSize = 9.5.sp, color = if (pct >= 0) Mint else Coral)
                    )
                }
                Spacer(Modifier.height(6.dp))
                LineChart(
                    values = state.week.map { it.toFloat() },
                    labels = if (masked) state.week.map { "****" } else state.week.map { weekLabel(it) },
                    modifier = Modifier.fillMaxWidth().height(80.dp)
                )
                Spacer(Modifier.height(5.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    state.weekDates.forEachIndexed { index, date ->
                        val isToday = index == state.weekDates.lastIndex
                        Text(
                            date,
                            style = LType.Tiny.copy(
                                fontSize = 8.5.sp,
                                color = if (isToday) Ink2 else Ink3,
                                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }

        // ---- 单笔消费排行（当月支出按单笔金额排前十，放在分类排行上面） ----
        if (state.topRecords.isNotEmpty()) {
            item { SectionTitle(title = "单笔消费排行", action = "共 ${state.expenseCount} 笔") }
            item { Spacer(Modifier.height(6.dp)) }
            item {
                TopSpendCard(
                    records = state.topRecords,
                    totalCount = state.expenseCount,
                    topSum = state.topSum,
                    sharePercent = state.topSharePercent,
                    masked = masked
                )
            }
            item { Spacer(Modifier.height(14.dp)) }
        }

        // ---- 最近 6 个月（2.3.0） ----
        item {
            SectionTitle(
                title = "最近 6 个月支出",
                action = if (masked) "月均 ****" else "月均 ${Money.format(state.sixMonthAvg)}"
            )
        }
        item { Spacer(Modifier.height(6.dp)) }
        item {
            val maxMonth = state.months.maxOrNull()?.coerceAtLeast(1L) ?: 1L
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                state.months.forEachIndexed { index, total ->
                    val isCurrent = index == state.months.lastIndex
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            state.monthNames.getOrElse(index) { "" },
                            style = LType.Tiny.copy(
                                fontSize = 10.sp,
                                color = if (isCurrent) Ink else Ink2,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            // 63dp = 分类排行里「emoji + 间距 + 名称 38dp」，两根柱子左端对齐
                            modifier = Modifier.width(63.dp),
                            maxLines = 1
                        )
                        SlimBar(
                            ratio = total.toFloat() / maxMonth,
                            color = if (isCurrent) Coral else MonthPastBar,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (masked) "****" else Money.format(total),
                            style = LType.Tiny.copy(
                                fontSize = 10.sp,
                                color = Ink,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.width(52.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }

        // ---- 分类排行 ----
        item { SectionTitle(title = "分类排行", action = "共 ${state.ranks.size} 类") }
        item { Spacer(Modifier.height(6.dp)) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                state.ranks.take(4).forEachIndexed { index, rank ->
                    val ratio = if (state.expense > 0) rank.total.toFloat() / state.expense else 0f
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(rank.emoji, fontSize = 13.sp)
                        Spacer(Modifier.width(5.dp))
                        Text(
                            rank.name,
                            style = LType.Tiny.copy(fontSize = 10.sp, color = Ink2),
                            modifier = Modifier.width(38.dp),
                            maxLines = 1
                        )
                        SlimBar(
                            ratio = ratio,
                            color = rankBarColors[index % rankBarColors.size],
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            Money.format(rank.total),
                            style = LType.Tiny.copy(
                                fontSize = 10.sp,
                                color = Ink,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.width(52.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }

        // ---- 消费洞察 ----
        item {
            PaperCard {
                Text(
                    "💡 消费洞察",
                    style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Ink)
                )
                Spacer(Modifier.height(5.dp))
                val top = state.topRank
                InsightLine(
                    buildString {
                        append("· 最大一类是 ")
                        append(top?.let { "${it.emoji} ${it.name}" } ?: "—")
                        if (top != null && state.expense > 0) {
                            val pct = top.total * 100 / state.expense
                            append("，占了 $pct%")
                        }
                    }
                )
                if (state.topWeekday.isNotBlank()) {
                    InsightLine("· ${state.topWeekday}花得最多，共 ${Money.format(state.topWeekdayTotal)} 元")
                }
                if (state.bigCount > 0) {
                    InsightLine("· 大额支出 ${state.bigCount} 笔，最大一笔 ${Money.format(state.maxRecord)} 元")
                } else {
                    InsightLine("· 没有 200 元以上的支出，挺克制")
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }

        // ---- 本月 vs 上月 ----
        item {
            PaperCard {
                Row(Modifier.fillMaxWidth()) {
                    Text("本月 vs 上月", style = LType.Tiny.copy(fontSize = 9.5.sp, color = Ink2))
                    Spacer(Modifier.weight(1f))
                    val d = state.monthDeltaPercent
                    Text(
                        when {
                            d < 0 -> "支出 ↓ ${-d}%"
                            d > 0 -> "支出 ↑ $d%"
                            else -> "支出持平"
                        },
                        style = LType.Tiny.copy(fontSize = 9.5.sp, color = if (d <= 0) Mint else Coral)
                    )
                }
                Spacer(Modifier.height(7.dp))
                CompareBar("本月", state.expense, maxOf(state.expense, state.lastMonthExpense), Pink)
                Spacer(Modifier.height(5.dp))
                CompareBar("上月", state.lastMonthExpense, maxOf(state.expense, state.lastMonthExpense), Color(0xFFE4CFC2))
            }
        }
    }
}

@Composable
private fun CompareBar(label: String, value: Long, max: Long, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = LType.Tiny.copy(fontSize = 8.5.sp),
            maxLines = 1,
            modifier = Modifier.width(26.dp)
        )
        SlimBar(
            ratio = if (max > 0) value.toFloat() / max else 0f,
            color = color,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            Money.format(value).substringBefore('.'),
            style = LType.Tiny.copy(fontSize = 9.sp, color = Ink),
            maxLines = 1,
            modifier = Modifier.width(50.dp)
        )
    }
}

@Composable
private fun InsightLine(text: String) {
    Text(
        text,
        style = TextStyle(fontSize = 10.sp, lineHeight = 19.sp, color = Ink2)
    )
}

/* ------------------------------------------------------------------ *
 * 单笔消费排行（2.2.0）
 * ------------------------------------------------------------------ */

private val RankCoralTop = Color(0xFFF79E95)
private val RankCoralBottom = Color(0xFFE9776D)
private val RankGoldTop = Color(0xFFF2C67C)
private val RankGoldBottom = Color(0xFFE0A84E)
private val RankMintTop = Color(0xFF7FC9BB)
private val RankMintBottom = Color(0xFF4FAE9B)
private val RankPlainText = Color(0xFFB49C86)

/** 前三名整行底色，跟名次圆标同色系（珊瑚 / 奶油黄 / 薄荷） */
private val TopTint1 = Color(0xFFFFF1EE)
private val TopTint2 = Color(0xFFFFF5E3)
private val TopTint3 = Color(0xFFEAF6F2)
private val SummaryBg = Color(0xFFFFF9EC)
private val SummaryEdge = Color(0xFFEEDCC2)
private val FootText = Color(0xFFA08B7B)

/** 虚线圆角边框，汇总条和底部提示条用 */
private fun Modifier.dashedRoundRect(color: Color, radius: Dp, stroke: Dp = 1.2.dp): Modifier = drawBehind {
    val strokePx = stroke.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(strokePx / 2, strokePx / 2),
        size = Size(size.width - strokePx, size.height - strokePx),
        cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
        style = Stroke(
            width = strokePx,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
        )
    )
}

@Composable
private fun TopSpendCard(
    records: List<RecordItem>,
    totalCount: Int,
    topSum: Long,
    sharePercent: Int,
    masked: Boolean
) {
    // 卡片横向内边距留给各行自己控制：前三名的色块要比普通行更宽一点
    PaperCard(padding = PaddingValues(horizontal = 0.dp, vertical = 9.dp)) {
        // 汇总条：前 10 笔合计 X ｜ 占本月支出 N%
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(SummaryBg)
                .dashedRoundRect(SummaryEdge, 9.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (totalCount > records.size) "前 ${records.size} 笔合计" else "全部 $totalCount 笔合计",
                style = LType.Tiny.copy(fontSize = 10.sp, color = Ink2)
            )
            Text(
                if (masked) " ****" else " ${Money.format(topSum)}",
                style = TextStyle(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoralDeep,
                    letterSpacing = (-0.2).sp
                ),
                maxLines = 1
            )
            Text("  ｜  ", style = LType.Tiny.copy(fontSize = 10.sp, color = SummaryEdge))
            Text("占本月支出", style = LType.Tiny.copy(fontSize = 10.sp, color = Ink2))
            Text(
                if (masked) " ****" else " $sharePercent%",
                style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = CoralDeep),
                maxLines = 1
            )
        }

        Spacer(Modifier.height(2.dp))

        records.forEachIndexed { index, record ->
            val rank = index + 1
            TopSpendRow(rank = rank, record = record, masked = masked)
            if (rank <= 3) {
                // 前三名各有色块底，块与块之间留一点缝
                if (index < records.lastIndex) Spacer(Modifier.height(3.dp))
            } else if (index < records.lastIndex) {
                DashedLine(
                    modifier = Modifier.padding(horizontal = 11.dp),
                    color = Line.copy(alpha = 0.7f),
                    dash = 4.dp,
                    gap = 4.dp
                )
            }
        }

        if (totalCount < 10) {
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 11.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(SummaryBg)
                    .dashedRoundRect(SummaryEdge, 9.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "本月只有 $totalCount 笔支出，有几笔排几笔",
                    style = LType.Tiny.copy(fontSize = 10.sp, color = FootText)
                )
            }
        }
    }
}

@Composable
private fun TopSpendRow(rank: Int, record: RecordItem, masked: Boolean) {
    val tint = when (rank) {
        1 -> TopTint1
        2 -> TopTint2
        3 -> TopTint3
        else -> null
    }
    val first = rank == 1
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // 普通行：6 + 5 = 11dp，和汇总条对齐；前三名色块从 6dp 起铺，比普通行宽 5dp
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tint ?: Color.Transparent)
            .padding(horizontal = 5.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        RankBadge(rank)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    recordTitle(record),
                    style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Ink),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (first) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "最大",
                        style = TextStyle(
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoralDeep
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(PinkBg)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "${record.categoryEmoji} ${record.categoryName} · ${shortDay(record.occurredAt)}",
                style = LType.Tiny.copy(fontSize = 10.sp, color = Ink3),
                maxLines = 1
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            if (masked) "****" else Money.format(record.amountCents),
            style = TextStyle(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
                letterSpacing = (-0.2).sp
            ),
            maxLines = 1,
            modifier = Modifier.padding(top = 1.dp)
        )
    }
}

@Composable
private fun RankBadge(rank: Int) {
    val gradient = when (rank) {
        1 -> listOf(RankCoralTop, RankCoralBottom)
        2 -> listOf(RankGoldTop, RankGoldBottom)
        3 -> listOf(RankMintTop, RankMintBottom)
        else -> null
    }
    Box(
        modifier = Modifier
            .padding(top = 1.dp)
            .size(22.dp)
            .clip(CircleShape)
            .then(
                if (gradient != null) Modifier.background(Brush.verticalGradient(gradient))
                else Modifier.background(PaperDeep)
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            rank.toString(),
            style = TextStyle(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (gradient != null) Color.White else RankPlainText
            )
        )
    }
}

private fun shortDay(millis: Long): String {
    val d = ATime.localDate(millis)
    return "%02d-%02d".format(d.monthValue, d.dayOfMonth)
}
