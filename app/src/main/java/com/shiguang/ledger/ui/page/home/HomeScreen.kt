package com.shiguang.ledger.ui.page.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.Money
import com.shiguang.ledger.data.dao.RecordItem
import com.shiguang.ledger.data.prefs.SettingsPrefs
import com.shiguang.ledger.ui.component.CoralButton
import com.shiguang.ledger.ui.component.EmptyHint
import com.shiguang.ledger.ui.component.LedgerRow
import com.shiguang.ledger.ui.component.recordMetaWithDay
import com.shiguang.ledger.ui.component.recordTitle
import com.shiguang.ledger.ui.component.MiniStatCard
import com.shiguang.ledger.ui.component.PaperCard
import com.shiguang.ledger.ui.component.PillTag
import com.shiguang.ledger.ui.component.SectionTitle
import com.shiguang.ledger.ui.component.CoffeeRing
import com.shiguang.ledger.ui.component.MarkerHighlight
import com.shiguang.ledger.ui.component.StampBadge
import com.shiguang.ledger.ui.component.StickyNoteCard
import com.shiguang.ledger.ui.component.TapeStyle
import com.shiguang.ledger.ui.component.WashiTape
import com.shiguang.ledger.ui.component.dogEar
import com.shiguang.ledger.ui.component.paperBackdrop
import com.shiguang.ledger.ui.component.tapable
import com.shiguang.ledger.ui.ledgerViewModel
import com.shiguang.ledger.ui.theme.ButterBg
import com.shiguang.ledger.ui.theme.CoralDeep
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.LType
import com.shiguang.ledger.ui.theme.Mint
import com.shiguang.ledger.ui.theme.MintBg
import com.shiguang.ledger.ui.theme.PinkBg
import com.shiguang.ledger.ui.theme.pastelFor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import androidx.compose.ui.text.style.TextOverflow

@Composable
fun HomeScreen(
    onAdd: () -> Unit,
    onOpenBills: () -> Unit,
    onOpenRecord: (Long) -> Unit
) {
    val vm = ledgerViewModel { HomeViewModel(it) }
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

    val monthLabel = ATime.formatMonth(System.currentTimeMillis())
    val monthNum = LocalDate.now().monthValue

    LazyColumn(
        modifier = Modifier.fillMaxSize().paperBackdrop(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 74.dp)
    ) {
        item { HomeHeader(state.ledgerName.ifBlank { "拾光账本" }) }
        item { Spacer(Modifier.height(6.dp)) }

        item {
            Box(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    PillTag(text = monthLabel, fontSize = 10)
                }
                StampBadge(
                    lines = listOf("${monthNum}月", "已记账"),
                    size = 44.dp,
                    rotate = -9f,
                    modifier = Modifier.align(Alignment.CenterStart).offset(x = 4.dp, y = 2.dp)
                )
            }
        }

        item { Spacer(Modifier.height(8.dp)) }

        item {
            HeroAmount(
                expense = state.monthExpense,
                caption = "本月支出",
                masked = masked,
                onReveal = { reveal() }
            )
        }

        item { Spacer(Modifier.height(11.dp)) }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                MiniStatCard(
                    emoji = "💰",
                    label = "本月收入",
                    value = if (masked) "****" else Money.format(state.monthIncome),
                    emojiBg = MintBg,
                    valueColor = Mint,
                    modifier = Modifier.weight(1f).rotate(-1.1f).tapable(enabled = masked) { reveal() }
                )
                MiniStatCard(
                    emoji = "📊",
                    label = "本月结余",
                    value = if (masked) "****" else Money.format(state.monthBalance),
                    emojiBg = PinkBg,
                    valueColor = if (state.monthBalance >= 0) Mint else CoralDeep,
                    modifier = Modifier.weight(1f).rotate(0.7f).tapable(enabled = masked) { reveal() }
                )
                MiniStatCard(
                    emoji = "🍰",
                    label = "日均支出",
                    value = if (masked) "****" else Money.format(state.dailyAvg),
                    emojiBg = ButterBg,
                    valueColor = Ink,
                    modifier = Modifier.weight(1f).rotate(1.3f).tapable(enabled = masked) { reveal() }
                )
            }
        }

        item { Spacer(Modifier.height(13.dp)) }

        item {
            CoralButton(
                text = "记一笔",
                modifier = Modifier.fillMaxWidth(),
                height = 44.dp,
                corner = 22.dp,
                hand = true,
                leadingPlus = true
            ) { onAdd() }
        }

        item { Spacer(Modifier.height(18.dp)) }

        item {
            SectionTitle(title = "最近支出", action = "查看更多 ›", onAction = { onOpenBills() })
        }

        item { Spacer(Modifier.height(12.dp)) }

        if (state.recent.isEmpty() && state.loaded) {
            item {
                EmptyHint(
                    emoji = "🧾",
                    title = "账本还是空的",
                    hint = "点上面的「记一笔」，三十秒就能记好"
                )
            }
        }

        val shown = state.recent.take(8)
        if (shown.isNotEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(top = 3.dp)) {
                    PaperCard(
                        modifier = Modifier.fillMaxWidth().rotate(-0.6f),
                        corner = 15.dp,
                        padding = PaddingValues(start = 11.dp, end = 11.dp, top = 9.dp, bottom = 3.dp)
                    ) {
                        shown.forEachIndexed { index, record ->
                            RecordLine(
                                record = record,
                                showDivider = index != shown.lastIndex,
                                masked = masked,
                                onReveal = { reveal() },
                                onClick = { onOpenRecord(record.id) }
                            )
                        }
                    }
                    // 顶部左边缘压一条胶带、右下角折一下
                    WashiTape(
                        style = TapeStyle.Coral,
                        width = 46.dp,
                        height = 14.dp,
                        rotate = -7f,
                        modifier = Modifier.align(Alignment.TopStart).offset(x = (-13).dp, y = (-8).dp)
                    )
                    Box(Modifier.align(Alignment.BottomEnd).offset(x = 1.dp, y = 1.dp).size(16.dp).dogEar())
                }
            }
        }

        item {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WashiTape(style = TapeStyle.Mint, width = 30.dp, height = 12.dp, rotate = -4f)
                Spacer(Modifier.width(9.dp))
                Text(
                    "— 今天也要好好记账 —",
                    style = com.shiguang.ledger.ui.theme.LType.Tiny.copy(
                        fontFamily = com.shiguang.ledger.ui.theme.HandFont,
                        fontSize = 11.5.sp,
                        color = com.shiguang.ledger.ui.theme.Ink3,
                        letterSpacing = 1.5.sp
                    )
                )
                Spacer(Modifier.width(9.dp))
                WashiTape(style = TapeStyle.Butter, width = 28.dp, height = 12.dp, rotate = 3f)
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun HomeHeader(ledgerName: String) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // 右上那张便签固定占 104dp（还有个 4dp 外偏移），标题只能用左边剩下的宽度。
        // 名字长了按可用宽度反算字号：14 字以内都能一行放下，不再被截成「大哥的账…」
        val avail = (maxWidth - 116.dp).coerceAtLeast(60.dp)
        val len = ledgerName.length.coerceAtLeast(1)
        // 手写体中文接近 1em 宽，0.96 留一点余量给标点
        val size = (avail.value / len * 0.96f).coerceIn(13f, 34f)
        val titleStyle = LType.HandDisplay.copy(
            fontSize = size.sp,
            lineHeight = (size * 1.15f).sp,
            letterSpacing = if (size < 24f) 0.sp else 1.sp
        )

        CoffeeRing(
            modifier = Modifier.align(Alignment.BottomEnd).offset(x = 34.dp, y = 34.dp),
            size = 78.dp,
            alpha = 0.12f
        )
        WashiTape(
            style = TapeStyle.Coral,
            modifier = Modifier.align(Alignment.CenterStart).offset(x = (-32).dp),
            width = 46.dp,
            height = 14.dp,
            rotate = 90f
        )
        WashiTape(
            style = TapeStyle.Mint,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = (-40).dp, y = 58.dp),
            width = 40.dp,
            height = 12.dp,
            rotate = 6f
        )
        Text(
            ledgerName,
            style = titleStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(top = 8.dp)
                .fillMaxWidth(avail / maxWidth)
        )
        StickyNoteCard(
            lines = listOf("记录生活", "也在积攒幸福"),
            rotate = 3f,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = 6.dp)
        )
    }
}

/** 大金额：整数部分大号加粗，小数部分小一号，跟原型 .hero-num 一致 */
@Composable
private fun HeroAmount(
    expense: Long,
    caption: String,
    masked: Boolean = false,
    onReveal: (() -> Unit)? = null
) {
    val text = Money.format(expense)
    val intPart = text.substringBefore('.')
    val decPart = "." + text.substringAfter('.')

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MarkerHighlight {
            if (masked) {
                Text(
                    "****",
                    style = LType.Hero,
                    maxLines = 1,
                    modifier = Modifier
                        .tapable { onReveal?.invoke() }
                        .padding(horizontal = 10.dp)
                )
            } else {
                Row {
                    Text(intPart, style = LType.Hero, maxLines = 1)
                    Text(
                        decPart,
                        style = LType.Hero.copy(
                            fontSize = 21.sp,
                            letterSpacing = (-1).sp,
                            color = com.shiguang.ledger.ui.theme.PinkSoft
                        ),
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline()
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            caption,
            style = LType.Tiny.copy(fontSize = 9.5.sp, color = com.shiguang.ledger.ui.theme.Ink2, letterSpacing = 3.sp),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        if (masked) {
            Spacer(Modifier.height(2.dp))
            Text(
                "点金额临时显示 5 秒",
                style = LType.Tiny.copy(fontSize = 8.5.sp, color = com.shiguang.ledger.ui.theme.Ink3),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun RecordLine(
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
        title = recordTitle(record),
        meta = recordMetaWithDay(record),
        amount = if (masked) "****" else Money.formatSigned(record.amountCents, isExpense),
        amountColor = if (isExpense) CoralDeep else Mint,
        showChevron = true,
        showDivider = showDivider,
        badge = if (record.source == 1) "自动" else null,
        onClick = onClick,
        onAmountClick = if (masked) onReveal else null
    )
}

private val shortFmt = DateTimeFormatter.ofPattern("MM-dd", Locale.CHINA)

private fun shortDate(millis: Long): String {
    val date: LocalDate = ATime.localDate(millis)
    return date.format(shortFmt)
}
