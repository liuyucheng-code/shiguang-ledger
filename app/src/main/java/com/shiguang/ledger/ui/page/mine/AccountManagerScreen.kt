package com.shiguang.ledger.ui.page.mine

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shiguang.ledger.data.AccountType
import com.shiguang.ledger.data.Money
import com.shiguang.ledger.data.dao.AccountStat
import com.shiguang.ledger.ui.component.ConfirmDialog
import com.shiguang.ledger.ui.component.CoralButton
import com.shiguang.ledger.ui.component.DashedLine
import com.shiguang.ledger.ui.component.EmojiCircle
import com.shiguang.ledger.ui.component.EmojiField
import com.shiguang.ledger.ui.component.EmojiPickerDialog
import com.shiguang.ledger.ui.component.FieldBox
import com.shiguang.ledger.ui.component.FieldLabel
import com.shiguang.ledger.ui.component.NoteCard
import com.shiguang.ledger.ui.component.NoteTone
import com.shiguang.ledger.ui.component.PaperCard
import com.shiguang.ledger.ui.component.StatStrip
import com.shiguang.ledger.ui.component.StripItem
import com.shiguang.ledger.ui.component.SubHeader
import com.shiguang.ledger.ui.component.TinySegment
import com.shiguang.ledger.ui.component.paperBackdrop
import com.shiguang.ledger.ui.component.tapable
import com.shiguang.ledger.ui.ledgerViewModel
import com.shiguang.ledger.ui.theme.CardPaper
import com.shiguang.ledger.ui.theme.CoralDeep
import com.shiguang.ledger.ui.theme.HandFont
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink2
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.LType
import com.shiguang.ledger.ui.theme.Mint
import com.shiguang.ledger.ui.theme.PaperDeep
import com.shiguang.ledger.ui.theme.pastelFor
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 账户管理。原来「我的」页里那句「账户管理在 M2 开放」的坑，现在填上：
 * 增删改、选图标、改初始余额，删除只归档不物理删（历史账单还得靠它显示名字）。
 */
@Composable
fun AccountManagerScreen(onBack: () -> Unit, onToast: (String) -> Unit) {
    val vm = ledgerViewModel { AccountManagerViewModel(it) }
    val state by vm.state.collectAsState()
    val scope = rememberCoroutineScope()

    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AccountStat?>(null) }
    var deleting by remember { mutableStateOf<AccountStat?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().paperBackdrop(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 22.dp)
    ) {
        item {
            SubHeader(
                title = "账户管理",
                onBack = onBack,
                action = "＋ 新增",
                onAction = { creating = true }
            )
        }

        item { Spacer(Modifier.height(6.dp)) }

        item {
            StatStrip(
                items = listOf(
                    StripItem("总资产", "¥" + Money.format(state.totalBalanceCents), Ink),
                    StripItem("账户", "${state.accounts.size} 个", Ink),
                    StripItem("账单", "${state.totalRecords} 笔", Ink)
                )
            )
        }

        item { Spacer(Modifier.height(9.dp)) }

        item {
            PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
                if (state.accounts.isEmpty()) {
                    Text(
                        "还没有账户，先加一个吧",
                        style = LType.Tiny,
                        modifier = Modifier.padding(vertical = 18.dp).fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                }
                state.accounts.forEachIndexed { index, acc ->
                    AccountRow(acc) { editing = acc }
                    if (index != state.accounts.lastIndex) DashedLine()
                }
            }
        }

        item { Spacer(Modifier.height(9.dp)) }

        item {
            PaperCard(
                corner = 14.dp,
                padding = PaddingValues(vertical = 12.dp),
                onClick = { creating = true }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("＋", style = TextStyle(fontSize = 12.sp, color = CoralDeep))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "新建账户",
                        style = TextStyle(fontSize = 11.5.sp, color = CoralDeep, fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }

        item { Spacer(Modifier.height(9.dp)) }

        item {
            NoteCard(
                emoji = "🧮",
                text = "余额 = 初始余额 + 收入 − 支出，实时算的，删改任何一笔都不会算错。" +
                    "删掉账户只会从记账页隐藏，历史账单照旧保留它原来的名字。",
                tone = NoteTone.Mint
            )
        }
    }

    if (creating) {
        AccountEditorDialog(
            initial = null,
            onDismiss = { creating = false },
            onSave = { name, emoji, type, cents ->
                scope.launch {
                    val err = vm.save(0L, name, emoji, type, cents)
                    if (err == null) {
                        creating = false
                        onToast("账户已添加")
                    } else {
                        onToast(err)
                    }
                }
            }
        )
    }

    editing?.let { acc ->
        AccountEditorDialog(
            initial = acc,
            onDismiss = { editing = null },
            onDelete = { deleting = acc; editing = null },
            onSave = { name, emoji, type, cents ->
                scope.launch {
                    val err = vm.save(acc.id, name, emoji, type, cents)
                    if (err == null) {
                        editing = null
                        onToast("已保存")
                    } else {
                        onToast(err)
                    }
                }
            }
        )
    }

    deleting?.let { acc ->
        ConfirmDialog(
            title = "删除「${acc.name}」？",
            message = if (acc.recordCount > 0) {
                "这个账户下有 ${acc.recordCount} 笔账单。删除后它不再出现在记账页，历史账单照旧保留，不会丢。"
            } else {
                "这个账户还没有账单，删除后不再出现在记账页。"
            },
            confirmText = "删除",
            onConfirm = {
                scope.launch {
                    val err = vm.delete(acc.id)
                    deleting = null
                    onToast(err ?: "已删除「${acc.name}」")
                }
            },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun AccountRow(acc: AccountStat, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tapable { onClick() }
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EmojiCircle(acc.emoji, size = 36.dp, bg = pastelFor(acc.id))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                acc.name,
                style = LType.Title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "${AccountType.label(acc.type)} · ${acc.recordCount} 笔",
                style = LType.Meta
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            "¥" + Money.format(acc.balanceCents),
            style = LType.Amount.copy(
                color = if (acc.balanceCents < 0) CoralDeep else Ink
            ),
            maxLines = 1
        )
        Spacer(Modifier.width(4.dp))
        Text("›", style = TextStyle(fontSize = 14.sp, color = Color(0xFFDECDB8)))
    }
}

/**
 * 新增 / 编辑账户。
 * [onDelete] 只在编辑态给，新建时没有删除按钮。
 */
@Composable
private fun AccountEditorDialog(
    initial: AccountStat?,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (name: String, emoji: String, type: Int, initialCents: Long) -> Unit
) {
    val isEdit = initial != null
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var emoji by remember {
        mutableStateOf(initial?.emoji ?: AccountType.defaultEmoji(AccountType.VIRTUAL))
    }
    var type by remember { mutableStateOf(initial?.type ?: AccountType.VIRTUAL) }
    var balanceText by remember {
        mutableStateOf(initial?.let { signedInput(it.initialCents) } ?: "0")
    }
    var picking by remember { mutableStateOf(false) }

    val cents = parseSignedCents(balanceText)
    val canSave = name.isNotBlank() && (cents != null)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .imePadding()
                .clip(RoundedCornerShape(20.dp))
                .background(CardPaper)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (isEdit) "编辑账户" else "新建账户",
                    style = TextStyle(fontFamily = HandFont, fontSize = 17.sp, color = Ink)
                )
                Spacer(Modifier.weight(1f))
                if (onDelete != null) {
                    Text(
                        "删除",
                        style = TextStyle(fontSize = 10.5.sp, color = CoralDeep),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .tapable { onDelete() }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
                Text(
                    "✕",
                    style = TextStyle(fontSize = 13.sp, color = Ink3),
                    modifier = Modifier.padding(4.dp).tapable { onDismiss() }
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                EmojiField(emoji = emoji) { picking = true }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        "点图标换一个",
                        style = TextStyle(fontSize = 10.5.sp, color = Ink2)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        AccountType.label(type),
                        style = TextStyle(fontSize = 9.5.sp, color = Ink3)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            FieldLabel("账户名称", "${name.length}/12")
            Spacer(Modifier.height(5.dp))
            FieldBox {
                if (name.isEmpty()) {
                    Text("比如：招行卡、微信零钱", style = TextStyle(fontSize = 12.5.sp, color = Ink3))
                }
                BasicTextField(
                    value = name,
                    onValueChange = { name = it.take(12) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.5.sp, color = Ink, fontWeight = FontWeight.Medium),
                    cursorBrush = SolidColor(CoralDeep),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(11.dp))

            FieldLabel("账户类型")
            Spacer(Modifier.height(5.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                AccountType.ALL.chunked(2).forEach { rowTypes ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(PaperDeep)
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        rowTypes.forEach { t ->
                            TinySegment(
                                text = AccountType.label(t),
                                selected = type == t,
                                modifier = Modifier.weight(1f)
                            ) { type = t }
                        }
                    }
                }
            }

            Spacer(Modifier.height(11.dp))

            FieldLabel("初始余额", if (cents == null) "填数字，可带负号" else null)
            Spacer(Modifier.height(5.dp))
            FieldBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("¥", style = TextStyle(fontSize = 12.sp, color = Ink2))
                    Spacer(Modifier.width(4.dp))
                    Box(Modifier.weight(1f)) {
                        if (balanceText.isEmpty()) {
                            Text("0.00", style = TextStyle(fontSize = 12.5.sp, color = Ink3))
                        }
                        BasicTextField(
                            value = balanceText,
                            onValueChange = { v ->
                                if (v.isEmpty() || v.matches(Regex("^-?\\d{0,8}(\\.\\d{0,2})?$"))) {
                                    balanceText = v
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = TextStyle(
                                fontSize = 12.5.sp,
                                color = if (cents == null) CoralDeep else Ink,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(CoralDeep),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                "信用卡欠款填负数，比如 -1200",
                style = TextStyle(fontSize = 9.sp, color = Ink3)
            )

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(PaperDeep)
                        .tapable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("取消", style = TextStyle(fontSize = 12.sp, color = Ink2))
                }
                CoralButton(
                    text = "保存",
                    modifier = Modifier.weight(1f),
                    height = 38.dp,
                    enabled = canSave,
                    onClick = { onSave(name.trim(), emoji, type, cents ?: 0L) }
                )
            }
        }
    }

    if (picking) {
        EmojiPickerDialog(
            current = emoji,
            onPick = { emoji = it; picking = false },
            onDismiss = { picking = false }
        )
    }
}

/** 分 -> 输入框文本，负数带负号（Money.toInput 会丢符号，这里自己来） */
private fun signedInput(cents: Long): String {
    val neg = cents < 0
    val abs = if (neg) -cents else cents
    val yuan = abs / 100
    val fen = abs % 100
    val body = if (fen == 0L) yuan.toString() else "$yuan." + fen.toString().padStart(2, '0')
    return if (neg) "-$body" else body
}

/** 空串按 0 处理；"-" / "1.2.3" 这类返回 null，保存按钮保持禁用 */
private fun parseSignedCents(text: String): Long? {
    val t = text.trim()
    if (t.isEmpty()) return 0L
    return runCatching {
        BigDecimal(t).setScale(2, RoundingMode.HALF_UP)
            .multiply(BigDecimal(100))
            .longValueExact()
    }.getOrNull()
}
