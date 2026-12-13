package com.shiguang.ledger.ui.page.record

import android.content.Context
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.RecordType
import com.shiguang.ledger.data.entity.AccountEntity
import com.shiguang.ledger.ui.component.CategoryTile
import com.shiguang.ledger.ui.component.CoralButton
import com.shiguang.ledger.ui.component.DashedLine
import com.shiguang.ledger.ui.component.FilterChip
import com.shiguang.ledger.ui.component.Keypad
import com.shiguang.ledger.ui.component.PaperCard
import com.shiguang.ledger.ui.component.PayBadge
import com.shiguang.ledger.ui.component.SubHeader
import com.shiguang.ledger.ui.component.pickDateTime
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
import com.shiguang.ledger.ui.theme.Line
import com.shiguang.ledger.ui.theme.Mint
import com.shiguang.ledger.ui.theme.Paper
import com.shiguang.ledger.ui.theme.PaperDeep
import com.shiguang.ledger.ui.theme.PinkBgSoft
import com.shiguang.ledger.ui.theme.PinkLine

/** 常用备注，点一下直接填进备注栏（原型 03 屏底部那排 chip） */
private val quickNotes = listOf("早餐", "午饭", "打车", "咖啡")

/** 分类网格第 8 格「更多」的标记对象 */
private object MORE

@Composable
fun RecordScreen(
    recordId: Long,
    onClose: () -> Unit,
    onSaved: (String) -> Unit
) {
    val vm = ledgerViewModel { RecordViewModel(it) }
    val ctx = LocalContext.current
    val categories = vm.categories

    var expanded by remember { mutableStateOf(false) }
    var showAccountPicker by remember { mutableStateOf(false) }

    LaunchedEffect(recordId) { vm.loadForEdit(recordId) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .paperBackdrop()
            .imePadding()
    ) {
        SubHeader(
            title = if (vm.isEditing) "改一笔" else "记一笔",
            onBack = onClose,
            action = if (vm.isEditing) "删除" else "模板",
            onAction = {
                if (vm.isEditing) {
                    vm.delete { ok -> if (ok) onSaved("已删除") }
                } else {
                    android.widget.Toast
                        .makeText(ctx, "模板功能还没做，M2 补", android.widget.Toast.LENGTH_SHORT)
                        .show()
                }
            }
        )

        // ---- 支出 / 收入 分段器 ----
        Column(Modifier.padding(horizontal = 16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(PaperDeep)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SegmentItem(
                    text = "支出",
                    selected = vm.type == RecordType.EXPENSE,
                    modifier = Modifier.weight(1f)
                ) { vm.switchType(RecordType.EXPENSE) }
                SegmentItem(
                    text = "收入",
                    selected = vm.type == RecordType.INCOME,
                    modifier = Modifier.weight(1f)
                ) { vm.switchType(RecordType.INCOME) }
            }
        }

        AmountLine(amountText = vm.amountText)

        // ---- 中间可滚区：分类 / 三行表单 / 常用词 ----
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(10.dp))

            val accent = if (vm.type == RecordType.EXPENSE) Coral else Mint
            // 原型里分类只铺 8 格（7 个分类 + 更多），这里补第 8 格做展开开关
            val collapsed = categories.take(7)
            val cells: List<Any> = if (expanded) categories else collapsed + MORE
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                cells.chunked(4).forEach { rowCells ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowCells.forEach { cell ->
                            if (cell === MORE) {
                                MoreTile(expanded = expanded, modifier = Modifier.weight(1f)) {
                                    expanded = true
                                }
                            } else {
                                @Suppress("UNCHECKED_CAST")
                                val cat = cell as com.shiguang.ledger.data.entity.CategoryEntity
                                CategoryTile(
                                    emoji = cat.emoji,
                                    name = cat.name,
                                    selected = cat.id == vm.categoryId,
                                    accent = accent,
                                    modifier = Modifier.weight(1f)
                                ) { vm.selectCategory(cat.id) }
                            }
                        }
                        // 最后一行不足 4 格时补占位，保证列宽一致
                        repeat(4 - rowCells.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                if (expanded && categories.size > 7) {
                    Row(Modifier.fillMaxWidth()) {
                        Spacer(Modifier.weight(1f))
                        Text(
                            "收起分类 ↑",
                            style = LType.Tiny.copy(fontSize = 10.sp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .tapable { expanded = false }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // 商户（钱付给谁）
            FormRow(label = "商户", showChevron = false) {
                Box(Modifier.weight(1f)) {
                    if (vm.merchant.isEmpty()) {
                        Text("点这里填商户名", style = LType.Body.copy(color = Ink3))
                    }
                    BasicTextField(
                        value = vm.merchant,
                        onValueChange = { vm.updateMerchant(it) },
                        textStyle = LType.Body.copy(color = Ink),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 备注（买了什么：商品名 / 消费内容，和商户分开）
            FormRow(label = "备注", showChevron = false) {
                Box(Modifier.weight(1f)) {
                    if (vm.note.isEmpty()) {
                        Text("点这里补充点什么…", style = LType.Body.copy(color = Ink3))
                    }
                    BasicTextField(
                        value = vm.note,
                        onValueChange = { vm.updateNote(it) },
                        textStyle = LType.Body.copy(color = Ink),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 支付方式（底层还是 accounts 表，微信 / 支付宝 / 银行卡 / 现金）
            val acc = vm.accounts.firstOrNull { it.id == vm.accountId }
            FormRow(label = "支付方式", onClick = { showAccountPicker = true }) {
                if (acc != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PayBadge(name = acc.name, emoji = acc.emoji, size = 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            acc.name,
                            style = LType.Body.copy(color = Ink),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                } else {
                    Text(
                        "选一个支付方式",
                        style = LType.Body.copy(color = Ink3),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 时间
            FormRow(
                label = "时间",
                onClick = { pickDateTime(ctx, vm.occurredAt) { vm.updateTime(it) } }
            ) {
                Text(
                    "${ATime.formatDay(vm.occurredAt)} ${ATime.formatTime(vm.occurredAt)}",
                    style = LType.Body.copy(color = Ink),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(9.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text("常用：", style = LType.Tiny.copy(fontSize = 10.sp), modifier = Modifier.padding(top = 4.dp))
                quickNotes.forEach { q ->
                    FilterChip(text = q, selected = vm.note == q) { vm.updateNote(q) }
                }
            }

            Spacer(Modifier.height(10.dp))
        }

        // ---- 保存（固定在键盘上方，原型 .btn-save 也是贴底） ----
        Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            CoralButton(
                text = "保存这一笔",
                modifier = Modifier.fillMaxWidth(),
                height = 42.dp,
                corner = 15.dp,
                hand = true,
                enabled = vm.canSave
            ) { vm.save { ok, msg -> if (ok) onSaved(msg) } }
        }

        // ---- 键盘 ----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Paper)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Keypad(onKey = { vm.onKey(it) }, onBackspace = { vm.onBackspace() })
        }
    }

    if (showAccountPicker) {
        AccountPickerDialog(
            accounts = vm.accounts,
            selectedId = vm.accountId,
            onPick = {
                vm.selectAccount(it)
                showAccountPicker = false
            },
            onDismiss = { showAccountPicker = false }
        )
    }
}

/** 金额行：¥ + 大号数字 + .00 + 闪动的光标，底部一条实线 */
@Composable
private fun AmountLine(amountText: String) {
    val txt = if (amountText == "0") "0" else amountText
    val intPart = txt.substringBefore('.')
    val hasDot = txt.contains('.')
    val decPart = if (hasDot) "." + txt.substringAfter('.') else ".00"

    val alpha by rememberInfiniteTransition(label = "caret")
        .animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "caretAlpha"
        )

    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                "¥",
                style = TextStyle(fontSize = 15.sp, color = Coral, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(bottom = 7.dp, end = 3.dp)
            )
            val size = when {
                txt.length <= 5 -> 36.sp
                txt.length <= 7 -> 30.sp
                else -> 25.sp
            }
            Text(
                intPart,
                style = TextStyle(
                    fontSize = size,
                    color = CoralDeep,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.5).sp
                ),
                maxLines = 1
            )
            run {
                Text(
                    decPart,
                    style = TextStyle(
                        fontSize = 20.sp,
                        color = Color(0xFFF3B5B0),
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            Box(
                Modifier
                    .padding(bottom = 6.dp, start = 1.dp)
                    .size(width = 1.6.dp, height = 22.dp)
                    .background(Coral.copy(alpha = alpha * 0.85f))
            )
        }
        Canvas(Modifier.fillMaxWidth().height(7.dp)) {
            val y = size.height * 0.5f
            val w = size.width
            val amp = 1.7.dp.toPx()
            val seg = w / 5f
            val path = Path().apply {
                moveTo(0f, y)
                var x = 0f
                repeat(5) { i ->
                    val dir = if (i % 2 == 0) -1f else 1f
                    cubicTo(
                        x + seg * 0.35f, y + amp * dir,
                        x + seg * 0.65f, y + amp * dir,
                        x + seg, y
                    )
                    x += seg
                }
            }
            drawPath(
                path = path,
                color = Color(0xFFE7C29A),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun MoreTile(expanded: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .tapable { onClick() }
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(CardPaper)
                .drawBehind {
                    drawCircle(
                        color = Color(0x66C0AE9D),
                        radius = size.minDimension / 2 - 1.dp.toPx(),
                        style = Stroke(
                            width = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(3.dp.toPx(), 2.5.dp.toPx())
                            )
                        )
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text("⋯", style = TextStyle(fontSize = 16.sp, color = Ink2))
        }
        Spacer(Modifier.height(3.dp))
        Text("更多", style = TextStyle(fontSize = 9.5.sp, color = Ink2))
    }
}

@Composable
private fun SegmentItem(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) CardPaper else Color.Transparent)
            .then(
                if (selected) Modifier.border(1.dp, PinkLine, RoundedCornerShape(9.dp))
                else Modifier
            )
            .tapable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = TextStyle(
                fontSize = 12.sp,
                color = if (selected) CoralDeep else Ink2,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        )
    }
}

/** 商户 / 备注 / 支付方式 / 时间共用的一行：左标签 46 + 内容 + › */
@Composable
private fun FormRow(
    label: String,
    onClick: (() -> Unit)? = null,
    showChevron: Boolean = onClick != null,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .then(if (onClick != null) Modifier.tapable { onClick() } else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = LType.Body.copy(color = Ink2),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(46.dp)
        )
        Spacer(Modifier.width(4.dp))
        content()
        if (showChevron) {
            Text("›", style = TextStyle(fontSize = 15.sp, color = Color(0xFFDECDB8)))
            Spacer(Modifier.width(4.dp))
        }
    }
    DashedLine()
}

@Composable
private fun AccountPickerDialog(
    accounts: List<AccountEntity>,
    selectedId: Long,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        PaperCard(corner = 18.dp, padding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)) {
            Text("选支付方式", style = LType.HandSection)
            Spacer(Modifier.height(8.dp))
            accounts.forEach { acc ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (acc.id == selectedId) PinkBgSoft else Color.Transparent)
                        .tapable { onPick(acc.id) }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PayBadge(name = acc.name, emoji = acc.emoji, size = 22.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        acc.name,
                        style = LType.Body.copy(
                            color = if (acc.id == selectedId) CoralDeep else Ink,
                            fontWeight = if (acc.id == selectedId) FontWeight.SemiBold else FontWeight.Normal
                        )
                    )
                    Spacer(Modifier.weight(1f))
                    if (acc.id == selectedId) {
                        Text("✓", style = TextStyle(fontSize = 12.sp, color = CoralDeep))
                    }
                }
            }
        }
    }
}

/** 循环闪烁的「已保存」提示用不到这里，删掉旧版 CircleButton 免得留死代码 */
