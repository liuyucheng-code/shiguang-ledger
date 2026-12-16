package com.shiguang.ledger.ui.page.stats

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiguang.ledger.data.Money
import com.shiguang.ledger.data.dao.CategoryRank
import com.shiguang.ledger.ui.component.DonutChart
import com.shiguang.ledger.ui.component.DonutSlice
import com.shiguang.ledger.ui.component.EmptyHint
import com.shiguang.ledger.ui.component.PaperCard
import com.shiguang.ledger.ui.component.SectionTitle
import com.shiguang.ledger.ui.component.SlimBar
import com.shiguang.ledger.ui.component.SmoothAreaChart
import com.shiguang.ledger.ui.component.SubHeader
import com.shiguang.ledger.ui.component.TapeStyle
import com.shiguang.ledger.ui.component.WashiTape
import com.shiguang.ledger.ui.component.paperBackdrop
import com.shiguang.ledger.ui.ledgerViewModel
import com.shiguang.ledger.ui.theme.Butter
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink2
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.LType
import com.shiguang.ledger.ui.theme.Mint
import com.shiguang.ledger.ui.theme.Periwinkle
import com.shiguang.ledger.ui.theme.Pink
import com.shiguang.ledger.ui.theme.Coral

private val donutColors = listOf(Pink, Butter, Mint, Periwinkle)

@Composable
fun StatsScreen() {
    val vm = ledgerViewModel { StatsViewModel(it) }
    val state by vm.state.collectAsState()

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

        // ---- 圆环 + 图例 ----
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DonutChart(
                    slices = donutSlices(state.ranks),
                    size = 118.dp,
                    ringWidth = 15.dp,
                    centerTop = "本月支出",
                    centerValue = Money.format(state.expense).substringBefore('.')
                )
                Spacer(Modifier.width(10.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    legendOf(state.ranks).forEach { (name, ratio, color) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(color)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(name, style = LType.Tiny.copy(fontSize = 10.sp, color = Ink2))
                            Spacer(Modifier.weight(1f))
                            Text(
                                "${(ratio * 100).toInt()}%",
                                style = LType.Tiny.copy(fontSize = 10.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(10.dp)) }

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
                SmoothAreaChart(
                    values = state.week.map { it.toFloat() },
                    modifier = Modifier.fillMaxWidth().height(66.dp)
                )
                Spacer(Modifier.height(5.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text("前 6 天", style = LType.Tiny.copy(fontSize = 8.5.sp))
                    Spacer(Modifier.weight(1f))
                    Text("今天", style = LType.Tiny.copy(fontSize = 8.5.sp))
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
                            color = donutColors[index % donutColors.size],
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

/** 圆环最多画 4 段，超出的并成「其他」 */
private fun donutSlices(ranks: List<CategoryRank>): List<DonutSlice> {
    if (ranks.isEmpty()) return emptyList()
    if (ranks.size <= 4) {
        return ranks.mapIndexed { i, r -> DonutSlice(r.total.toFloat(), donutColors[i % donutColors.size]) }
    }
    val head = ranks.take(3).mapIndexed { i, r -> DonutSlice(r.total.toFloat(), donutColors[i]) }
    val rest = ranks.drop(3).sumOf { it.total }.toFloat()
    return head + DonutSlice(rest, Periwinkle)
}

/** 图例同样最多 4 条 */
private fun legendOf(ranks: List<CategoryRank>): List<Triple<String, Float, Color>> {
    if (ranks.isEmpty()) return emptyList()
    val total = ranks.sumOf { it.total }.toFloat().coerceAtLeast(0.0001f)
    if (ranks.size <= 4) {
        return ranks.mapIndexed { i, r ->
            Triple(r.name, r.total / total, donutColors[i % donutColors.size])
        }
    }
    val head = ranks.take(3).mapIndexed { i, r ->
        Triple(r.name, r.total / total, donutColors[i])
    }
    val rest = ranks.drop(3).sumOf { it.total } / total
    return head + Triple("其他", rest, Periwinkle)
}
