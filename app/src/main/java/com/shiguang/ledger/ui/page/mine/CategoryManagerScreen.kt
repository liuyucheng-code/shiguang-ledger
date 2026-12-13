package com.shiguang.ledger.ui.page.mine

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shiguang.ledger.data.RecordType
import com.shiguang.ledger.data.dao.CategoryStat
import com.shiguang.ledger.ui.component.ConfirmDialog
import com.shiguang.ledger.ui.component.CoralButton
import com.shiguang.ledger.ui.component.EmojiField
import com.shiguang.ledger.ui.component.EmojiPickerDialog
import com.shiguang.ledger.ui.component.FieldBox
import com.shiguang.ledger.ui.component.FieldLabel
import com.shiguang.ledger.ui.component.GridHint
import com.shiguang.ledger.ui.component.NoteCard
import com.shiguang.ledger.ui.component.NoteTone
import com.shiguang.ledger.ui.component.PaperCard
import com.shiguang.ledger.ui.component.StickerIcon
import com.shiguang.ledger.ui.component.SubHeader
import com.shiguang.ledger.ui.component.TinySegment
import com.shiguang.ledger.ui.component.paperBackdrop
import com.shiguang.ledger.ui.component.tapable
import com.shiguang.ledger.ui.ledgerViewModel
import com.shiguang.ledger.ui.theme.CardPaper
import com.shiguang.ledger.ui.theme.Coral
import com.shiguang.ledger.ui.theme.CoralDeep
import com.shiguang.ledger.ui.theme.HandFont
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink2
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.MintDeep
import com.shiguang.ledger.ui.theme.PaperDeep
import com.shiguang.ledger.ui.theme.pastelFor
import kotlinx.coroutines.launch

/**
 * 分类管理。支出 / 收入分两栏，格子里直接显示用了几笔；
 * 改动只影响「以后记账选什么」，历史账单的分类名和图标不会变（归档不删除）。
 */
@Composable
fun CategoryManagerScreen(onBack: () -> Unit, onToast: (String) -> Unit) {
    val vm = ledgerViewModel { CategoryManagerViewModel(it) }
    val state by vm.state.collectAsState()
    val scope = rememberCoroutineScope()

    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CategoryStat?>(null) }
    var deleting by remember { mutableStateOf<CategoryStat?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().paperBackdrop(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 22.dp)
    ) {
        item {
            SubHeader(
                title = "分类管理",
                onBack = onBack,
                action = "＋ 新增",
                onAction = { creating = true }
            )
        }

        item { Spacer(Modifier.height(6.dp)) }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(PaperDeep)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TinySegment(
                    text = "支出",
                    selected = state.type == RecordType.EXPENSE,
                    modifier = Modifier.weight(1f),
                    corner = 9
                ) { vm.switchType(RecordType.EXPENSE) }
                TinySegment(
                    text = "收入",
                    selected = state.type == RecordType.INCOME,
                    modifier = Modifier.weight(1f),
                    corner = 9
                ) { vm.switchType(RecordType.INCOME) }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }

        item {
            PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)) {
                val accent = if (state.type == RecordType.EXPENSE) Coral else MintDeep
                val cells: List<CategoryStat?> = state.items + listOf(null)
                cells.chunked(4).forEach { rowCells ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        rowCells.forEach { item ->
                            if (item == null) {
                                AddCategoryTile(modifier = Modifier.weight(1f)) { creating = true }
                            } else {
                                CategoryGridTile(
                                    item = item,
                                    accent = accent,
                                    modifier = Modifier.weight(1f)
                                ) { editing = item }
                            }
                        }
                        repeat(4 - rowCells.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                if (state.loaded && state.items.isEmpty()) {
                    Text(
                        "这一类还没有分类，点右下角 ＋ 加一个",
                        style = TextStyle(fontSize = 10.sp, color = Ink3),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        item { Spacer(Modifier.height(9.dp)) }

        item {
            GridHint(text = "共 ${state.items.size} 个分类 · 点格子改名或换图标")
        }

        item { Spacer(Modifier.height(9.dp)) }

        item {
            NoteCard(
                emoji = "🏷️",
                text = "删掉分类只是让它不再出现在记账页，已经记过的账单仍然保留原来的分类名和图标。" +
                    "每类至少留一个，不然记不了这类账。",
                tone = NoteTone.Pink
            )
        }
    }

    if (creating) {
        CategoryEditorDialog(
            initial = null,
            type = state.type,
            defaultType = state.type,
            onDismiss = { creating = false },
            onSave = { name, emoji, type ->
                scope.launch {
                    val err = vm.save(0L, name, emoji, type)
                    if (err == null) {
                        creating = false
                        onToast("分类已添加")
                    } else {
                        onToast(err)
                    }
                }
            }
        )
    }

    editing?.let { cat ->
        CategoryEditorDialog(
            initial = cat,
            type = cat.type,
            defaultType = state.type,
            onDismiss = { editing = null },
            onDelete = { deleting = cat; editing = null },
            onSave = { name, emoji, _ ->
                scope.launch {
                    val err = vm.save(cat.id, name, emoji, cat.type)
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

    deleting?.let { cat ->
        ConfirmDialog(
            title = "删除「${cat.name}」？",
            message = if (cat.recordCount > 0) {
                "已有 ${cat.recordCount} 笔账单用了它。删除后不再出现在记账页，历史账单照旧保留，不会丢。"
            } else {
                "删除后不再出现在记账页。"
            },
            confirmText = "删除",
            onConfirm = {
                scope.launch {
                    val err = vm.delete(cat.id)
                    deleting = null
                    onToast(err ?: "已删除「${cat.name}」")
                }
            },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun CategoryGridTile(
    item: CategoryStat,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .tapable { onClick() }
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StickerIcon(
            emoji = item.emoji,
            tint = pastelFor(item.id),
            size = 37.dp,
            emojiScale = 0.46f
        )
        Spacer(Modifier.height(3.dp))
        Text(
            item.name,
            style = TextStyle(fontSize = 9.5.sp, color = Ink, fontWeight = FontWeight.Medium),
            maxLines = 1
        )
        Text(
            "${item.recordCount} 笔",
            style = TextStyle(
                fontSize = 8.5.sp,
                color = if (item.recordCount > 0) accent.copy(alpha = 0.9f) else Ink3
            )
        )
    }
}

@Composable
private fun AddCategoryTile(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .tapable { onClick() }
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(37.dp)
                .clip(CircleShape)
                .background(PaperDeep)
                .border(1.3.dp, Color(0xFFE3D2BE), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("＋", style = TextStyle(fontSize = 14.sp, color = Ink2))
        }
        Spacer(Modifier.height(3.dp))
        Text("新增", style = TextStyle(fontSize = 9.5.sp, color = Ink2), maxLines = 1)
        Text(" ", style = TextStyle(fontSize = 8.5.sp))
    }
}

/** 新增 / 编辑分类 */
@Composable
private fun CategoryEditorDialog(
    initial: CategoryStat?,
    type: Int,
    defaultType: Int,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (name: String, emoji: String, type: Int) -> Unit
) {
    val isEdit = initial != null
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var emoji by remember {
        mutableStateOf(initial?.emoji ?: if (defaultType == RecordType.INCOME) "💰" else "🏷️")
    }
    // 新建时允许选支出/收入，编辑时类型固定（动了会让老账单写着「支出分类」却挂在收入下）
    var kind by remember { mutableStateOf(if (isEdit) type else defaultType) }
    var picking by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .imePadding()
                .clip(RoundedCornerShape(20.dp))
                .background(CardPaper)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (isEdit) "编辑分类" else "新增分类",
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
                    Text("点图标换一个", style = TextStyle(fontSize = 10.5.sp, color = Ink2))
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (kind == RecordType.INCOME) "收入分类" else "支出分类",
                        style = TextStyle(fontSize = 9.5.sp, color = Ink3)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            FieldLabel("分类名称", "${name.length}/8")
            Spacer(Modifier.height(5.dp))
            FieldBox {
                if (name.isEmpty()) {
                    Text("比如：水果、打车、奶粉", style = TextStyle(fontSize = 12.5.sp, color = Ink3))
                }
                BasicTextField(
                    value = name,
                    onValueChange = { name = it.take(8) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.5.sp, color = Ink, fontWeight = FontWeight.Medium),
                    cursorBrush = SolidColor(CoralDeep),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (!isEdit) {
                Spacer(Modifier.height(11.dp))
                FieldLabel("记在哪一类")
                Spacer(Modifier.height(5.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(PaperDeep)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TinySegment(
                        text = "支出",
                        selected = kind == RecordType.EXPENSE,
                        modifier = Modifier.weight(1f),
                        corner = 9
                    ) { kind = RecordType.EXPENSE }
                    TinySegment(
                        text = "收入",
                        selected = kind == RecordType.INCOME,
                        modifier = Modifier.weight(1f),
                        corner = 9
                    ) { kind = RecordType.INCOME }
                }
            }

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
                    enabled = name.isNotBlank(),
                    onClick = { onSave(name.trim(), emoji, kind) }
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
