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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shiguang.ledger.data.dao.LedgerStat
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
import com.shiguang.ledger.ui.component.PillTag
import com.shiguang.ledger.ui.component.StatStrip
import com.shiguang.ledger.ui.component.StripItem
import com.shiguang.ledger.ui.component.SubHeader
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
import com.shiguang.ledger.ui.theme.PaperDeep
import com.shiguang.ledger.ui.theme.PinkBg
import com.shiguang.ledger.ui.theme.pastelFor
import kotlinx.coroutines.launch

/**
 * 多账本管理：新建、改名换图标、删除、切换当前账本。
 * 账单按账本隔离，账户和分类全局共用。
 */
@Composable
fun LedgerManagerScreen(onBack: () -> Unit, onToast: (String) -> Unit) {
    val vm = ledgerViewModel { LedgerManagerViewModel(it) }
    val state by vm.state.collectAsState()
    val scope = rememberCoroutineScope()

    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LedgerStat?>(null) }
    var deleting by remember { mutableStateOf<LedgerStat?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().paperBackdrop(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 22.dp)
    ) {
        item {
            SubHeader(
                title = "多账本",
                onBack = onBack,
                action = "＋ 新建",
                onAction = { creating = true }
            )
        }

        item { Spacer(Modifier.height(6.dp)) }

        item {
            StatStrip(
                items = listOf(
                    StripItem("账本", "${state.ledgers.size} 本", Ink),
                    StripItem("当前", state.current?.name ?: "—", Ink),
                    StripItem("本账本账单", "${state.currentRecordCount} 笔", Ink)
                )
            )
        }

        item { Spacer(Modifier.height(9.dp)) }

        item {
            PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
                if (state.ledgers.isEmpty()) {
                    Text(
                        "还没有账本，先新建一本吧",
                        style = LType.Tiny,
                        modifier = Modifier.padding(vertical = 18.dp).fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                }
                state.ledgers.forEachIndexed { index, item ->
                    val isCurrent = item.id == state.currentId
                    LedgerRow(
                        item = item,
                        isCurrent = isCurrent,
                        onSwitch = {
                            if (!isCurrent) {
                                scope.launch {
                                    val err = vm.switch(item.id)
                                    onToast(err ?: "已切换到「${item.name}」")
                                }
                            }
                        },
                        onEdit = { editing = item }
                    )
                    if (index != state.ledgers.lastIndex) DashedLine()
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
                        "新建账本",
                        style = TextStyle(fontSize = 11.5.sp, color = CoralDeep, fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }

        item { Spacer(Modifier.height(9.dp)) }

        item {
            NoteCard(
                emoji = "📚",
                text = "首页、账单、统计、日历和「我的」都只看当前账本，出差、装修这类临时开销单独记，不和生活账混在一起。" +
                    "账户和分类是共用的——出差刷的也是那张卡，余额按全部账单算。",
                tone = NoteTone.Mint
            )
        }

        item { Spacer(Modifier.height(8.dp)) }

        item {
            NoteCard(
                emoji = "🗑️",
                text = "删除账本会把里面的账单一起删掉，删了找不回来；账户和分类不受影响。至少得留一个账本。",
                tone = NoteTone.Butter
            )
        }
    }

    if (creating) {
        LedgerEditorDialog(
            initial = null,
            canDelete = false,
            onDismiss = { creating = false },
            onSave = { name, emoji ->
                scope.launch {
                    val err = vm.create(name, emoji)
                    if (err == null) {
                        creating = false
                        onToast("已新建并切换到「$name」")
                    } else {
                        onToast(err)
                    }
                }
            }
        )
    }

    editing?.let { item ->
        LedgerEditorDialog(
            initial = item,
            canDelete = state.canDelete,
            onDismiss = { editing = null },
            onDelete = { deleting = item; editing = null },
            onSave = { name, emoji ->
                scope.launch {
                    val err = vm.update(item.id, name, emoji)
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

    deleting?.let { item ->
        val wasCurrent = item.id == state.currentId
        val nextName = state.ledgers.firstOrNull { it.id != item.id }?.name
        ConfirmDialog(
            title = "删除「${item.name}」？",
            message = if (item.recordCount > 0) {
                "里面的 ${item.recordCount} 笔账单会一起删掉，删了找不回来。账户和分类不受影响。" +
                    if (wasCurrent && nextName != null) "\n删完会切到「$nextName」。" else ""
            } else {
                "这个账本还没有账单，删掉不影响别的账本。" +
                    if (wasCurrent && nextName != null) "\n删完会切到「$nextName」。" else ""
            },
            confirmText = "删除",
            onConfirm = {
                scope.launch {
                    val err = vm.delete(item.id)
                    deleting = null
                    onToast(err ?: if (wasCurrent && nextName != null) "已删除「${item.name}」，已切到「$nextName」" else "已删除「${item.name}」")
                }
            },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun LedgerRow(
    item: LedgerStat,
    isCurrent: Boolean,
    onSwitch: () -> Unit,
    onEdit: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tapable { onSwitch() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EmojiCircle(item.emoji, size = 38.dp, bg = pastelFor(item.id))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.name,
                    style = LType.Title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isCurrent) {
                    Spacer(Modifier.width(6.dp))
                    PillTag("当前", bg = PinkBg, fg = CoralDeep, fontSize = 8)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                if (isCurrent) "正在使用 · ${item.recordCount} 笔账单" else "${item.recordCount} 笔账单 · 点一下切过去",
                style = LType.Meta
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            "✎",
            style = TextStyle(fontSize = 14.sp, color = CoralDeep),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .tapable { onEdit() }
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

/**
 * 新建 / 编辑账本。[onDelete] 只在编辑态且不止一本账本时给。
 */
@Composable
private fun LedgerEditorDialog(
    initial: LedgerStat?,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (name: String, emoji: String) -> Unit
) {
    val isEdit = initial != null
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var emoji by remember { mutableStateOf(initial?.emoji ?: "📒") }
    var picking by remember { mutableStateOf(false) }
    val canSave = name.isNotBlank()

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
                    if (isEdit) "编辑账本" else "新建账本",
                    style = TextStyle(fontFamily = HandFont, fontSize = 17.sp, color = Ink)
                )
                Spacer(Modifier.weight(1f))
                if (onDelete != null && canDelete) {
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
                    Text("点图标换一个", style = TextStyle(fontSize = 10.5.sp, color = Ink2))
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (isEdit) "改完只影响这一本" else "新账本会自动切过去",
                        style = TextStyle(fontSize = 9.5.sp, color = Ink3)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            FieldLabel("账本名称", "${name.length}/14")
            Spacer(Modifier.height(5.dp))
            FieldBox {
                if (name.isEmpty()) {
                    Text("比如：出差账本、装修账本", style = TextStyle(fontSize = 12.5.sp, color = Ink3))
                }
                BasicTextField(
                    value = name,
                    onValueChange = { name = it.take(14) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.5.sp, color = Ink, fontWeight = FontWeight.Medium),
                    cursorBrush = SolidColor(CoralDeep),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(5.dp))
            Text(
                "出差、旅行、装修这类临时开销单独记一本，账单和统计互不干扰",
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
                    text = if (isEdit) "保存" else "创建",
                    modifier = Modifier.weight(1f),
                    height = 38.dp,
                    enabled = canSave,
                    onClick = { onSave(name.trim(), emoji) }
                )
            }
        }
    }

    if (picking) {
        EmojiPickerDialog(
            current = emoji,
            title = "挑个账本图标",
            onPick = { emoji = it; picking = false },
            onDismiss = { picking = false }
        )
    }
}
