package com.shiguang.ledger.ui.page.backup

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shiguang.ledger.LedgerApp
import com.shiguang.ledger.data.io.BackupFile
import com.shiguang.ledger.data.io.BackupText
import com.shiguang.ledger.data.prefs.BackupPrefs
import com.shiguang.ledger.ui.component.ConfirmDialog
import com.shiguang.ledger.ui.component.DashedLine
import com.shiguang.ledger.ui.component.LeafSwitch
import com.shiguang.ledger.ui.component.NoteCard
import com.shiguang.ledger.ui.component.NoteTone
import com.shiguang.ledger.ui.component.PaperCard
import com.shiguang.ledger.ui.component.StatStrip
import com.shiguang.ledger.ui.component.StickerIcon
import com.shiguang.ledger.ui.component.StripItem
import com.shiguang.ledger.ui.component.SubHeader
import com.shiguang.ledger.ui.component.TapeStyle
import com.shiguang.ledger.ui.component.WashiTape
import com.shiguang.ledger.ui.component.paperBackdrop
import com.shiguang.ledger.ui.component.tapable
import com.shiguang.ledger.ui.theme.ButterBg
import com.shiguang.ledger.ui.theme.ButterDeep
import com.shiguang.ledger.ui.theme.CardPaper
import com.shiguang.ledger.ui.theme.Coral
import com.shiguang.ledger.ui.theme.CoralDeep
import com.shiguang.ledger.ui.theme.CoralLight
import com.shiguang.ledger.ui.theme.HandFont
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink2
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.LilacBg
import com.shiguang.ledger.ui.theme.MintBg
import com.shiguang.ledger.ui.theme.MintDeep
import com.shiguang.ledger.ui.theme.PaperDeep
import com.shiguang.ledger.ui.theme.PinkBg
import java.util.Locale
import kotlinx.coroutines.launch

/** 选文件夹之前想做的那件事：选完回来接着做 */
private enum class Pending { NONE, ENABLE_AUTO, BACKUP_NOW, CHANGE_FOLDER }

private val HintBg = Color(0xFFFFF9EC)
private val HintEdge = Color(0xFFEEDCC2)
private val TabEdge = Color(0xFFEEDCC2)
private val Chevron = Color(0xFFDBC8B2)

/**
 * 备份与同步：备份页签做本地自动备份（开关 + 频率 + 立即备份 + 文件夹 + 保留份数 + 记录），
 * 同步页签先占位。备份文件走 SAF 写进用户选的文件夹，不申请存储权限、不上传服务器。
 */
@Composable
fun BackupScreen(onBack: () -> Unit, onToast: (String) -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.applicationContext as LedgerApp
    val vm: BackupViewModel = viewModel(
        factory = viewModelFactory { initializer { BackupViewModel(app) } }
    )
    val state by vm.state.collectAsState()
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf(0) }
    var pending by remember { mutableStateOf(Pending.NONE) }
    var restoreTarget by remember { mutableStateOf<BackupFile?>(null) }
    var deleteTarget by remember { mutableStateOf<BackupFile?>(null) }

    // 系统文件夹选择器：选一次、长期记住（takePersistableUriPermission）
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val action = pending
        pending = Pending.NONE
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        scope.launch {
            vm.setFolder(uri.toString())
            when (action) {
                Pending.ENABLE_AUTO -> {
                    vm.setAutoEnabled(true)
                    onToast("自动备份已开启")
                }
                Pending.BACKUP_NOW -> onToast(vm.backupNow())
                else -> Unit
            }
        }
    }

    fun toggleAuto() {
        if (state.working) return
        if (state.config.autoEnabled) {
            scope.launch { vm.setAutoEnabled(false) }
        } else if (state.config.folderUri.isBlank()) {
            pending = Pending.ENABLE_AUTO
            pickFolder.launch(null)
        } else {
            scope.launch { vm.setAutoEnabled(true) }
        }
    }

    fun backupNow() {
        if (state.working) return
        if (state.config.folderUri.isBlank()) {
            pending = Pending.BACKUP_NOW
            pickFolder.launch(null)
        } else {
            scope.launch { onToast(vm.backupNow()) }
        }
    }

    fun chooseFolder() {
        if (state.working) return
        pending = Pending.CHANGE_FOLDER
        val initial = state.config.folderUri.takeIf { it.isNotBlank() }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
        pickFolder.launch(initial)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .paperBackdrop()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp)
    ) {
        SubHeader(title = "备份与同步", onBack = onBack)
        BackupTabs(tab = tab, onSelect = { tab = it })

        if (tab == 0) {
            val cfg = state.config
            val now = System.currentTimeMillis()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 2.dp, bottom = 22.dp)
            ) {
                // ---- 统计条 ----
                item {
                    StatStrip(
                        items = listOf(
                            StripItem(
                                "上次备份",
                                if (cfg.lastBackupAt > 0L) BackupText.relative(cfg.lastBackupAt, now) else "还没备份",
                                Ink
                            ),
                            StripItem("备份份数", if (state.loaded) "${state.files.size} 份" else "…", Ink),
                            StripItem("占用空间", BackupText.size(state.files.sumOf { it.sizeBytes }), Ink)
                        )
                    )
                    Spacer(Modifier.height(9.dp))
                }

                // ---- 自动备份 + 频率 ----
                item {
                    val autoOn = cfg.autoEnabled
                    val due = BackupText.nextDue(cfg)
                    PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 11.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().tapable { toggleAuto() },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StickerIcon(
                                emoji = "☁️",
                                tint = if (autoOn) LilacBg else Color(0xFFF2EDE4),
                                size = 34.dp,
                                emojiScale = 0.46f,
                                corner = 11.dp
                            )
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "自动备份",
                                    style = TextStyle(fontSize = 12.5.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    if (autoOn) "${BackupText.freqLabel(cfg.frequencyDays)}自动备份一次，只存本机"
                                    else "关闭中 · 只能手动备份",
                                    style = TextStyle(fontSize = 9.sp, color = Ink3)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            LeafSwitch(checked = autoOn)
                        }
                        Spacer(Modifier.height(10.dp))
                        DashedLine()
                        Spacer(Modifier.height(9.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "备份频率",
                                style = TextStyle(
                                    fontSize = 10.sp,
                                    color = if (autoOn) Ink2 else Ink3,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                if (autoOn) "到点后打开 App 时执行" else "开启后才能选",
                                style = TextStyle(fontSize = 8.5.sp, color = Ink3)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        ChoiceRow(
                            options = BackupPrefs.FREQ_OPTIONS.map { it.second },
                            selected = BackupPrefs.FREQ_OPTIONS
                                .indexOfFirst { it.first == cfg.frequencyDays }.coerceAtLeast(0),
                            enabled = autoOn && !state.working
                        ) { index ->
                            scope.launch { vm.setFrequencyDays(BackupPrefs.FREQ_OPTIONS[index].first) }
                        }
                        Spacer(Modifier.height(9.dp))
                        HintBox(
                            when {
                                !autoOn -> "💤 开启自动备份后，到点打开 App 会自动存一份"
                                due <= 0L -> "⏰ 下次打开 App 时自动备份"
                                due <= now -> "⏰ 已到时间 · 下次打开 App 时自动备份"
                                else -> "⏰ 下次自动备份：${BackupText.dueDate(due)}"
                            }
                        )
                    }
                    Spacer(Modifier.height(9.dp))
                }

                // ---- 立即备份 ----
                item {
                    BackupNowButton(busy = state.working) { backupNow() }
                    Spacer(Modifier.height(9.dp))
                }

                // ---- 备份文件夹 + 保留份数 ----
                item {
                    PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tapable(enabled = !state.working) { chooseFolder() }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StickerIcon(emoji = "📁", tint = ButterBg, size = 34.dp, emojiScale = 0.46f, corner = 11.dp)
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "备份文件夹",
                                    style = TextStyle(fontSize = 12.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    BackupText.folderLabel(cfg.folderUri),
                                    style = TextStyle(fontSize = 8.5.sp, color = Ink3),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text("›", style = TextStyle(fontSize = 14.sp, color = Chevron))
                        }
                        DashedLine()
                        Spacer(Modifier.height(9.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "保留份数",
                                style = TextStyle(fontSize = 10.sp, color = Ink2, fontWeight = FontWeight.SemiBold)
                            )
                            Spacer(Modifier.weight(1f))
                            Text("只清自动备份，手动的不删", style = TextStyle(fontSize = 8.5.sp, color = Ink3))
                        }
                        Spacer(Modifier.height(6.dp))
                        ChoiceRow(
                            options = BackupPrefs.KEEP_OPTIONS.map { "$it 份" },
                            selected = BackupPrefs.KEEP_OPTIONS.indexOf(cfg.keepCount).coerceAtLeast(0),
                            enabled = !state.working
                        ) { index ->
                            scope.launch { vm.setKeepCount(BackupPrefs.KEEP_OPTIONS[index]) }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    Spacer(Modifier.height(9.dp))
                }

                // ---- 备份记录 ----
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("备份记录", style = TextStyle(fontFamily = HandFont, fontSize = 15.sp, color = Ink))
                        Spacer(Modifier.weight(1f))
                        if (state.files.isNotEmpty()) {
                            Text("共 ${state.files.size} 份 · 最新在最上面", style = TextStyle(fontSize = 9.sp, color = Ink3))
                        }
                    }
                }
                if (state.files.isEmpty()) {
                    item {
                        PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 18.dp)) {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("📭", fontSize = 24.sp)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    if (state.loaded) "还没有备份" else "正在看看文件夹…",
                                    style = TextStyle(fontSize = 12.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "点上面的「立即备份」，或开启自动备份",
                                    style = TextStyle(fontSize = 9.5.sp, color = Ink3)
                                )
                            }
                        }
                    }
                } else {
                    item {
                        PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
                            state.files.forEachIndexed { index, file ->
                                if (index > 0) DashedLine()
                                BackupRow(
                                    file = file,
                                    isLatest = index == 0,
                                    enabled = !state.working,
                                    onRestore = { restoreTarget = file },
                                    onDelete = { deleteTarget = file }
                                )
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(9.dp))
                    NoteCard(
                        emoji = "🔐",
                        text = "备份文件存在你选的文件夹里，不上传任何服务器。重装或换手机时，选这份文件就能恢复。",
                        tone = NoteTone.Mint
                    )
                }
            }
        } else {
            SyncPlaceholder(onBackToBackup = { tab = 0 })
        }
    }

    restoreTarget?.let { file ->
        RestoreDialog(
            file = file,
            folderLabel = BackupText.folderLabel(state.config.folderUri),
            onDismiss = { restoreTarget = null },
            onConfirm = {
                restoreTarget = null
                scope.launch { onToast(vm.restore(file)) }
            }
        )
    }

    deleteTarget?.let { file ->
        ConfirmDialog(
            title = "删除这份备份？",
            message = "只删这份备份文件，账本里的数据不受影响。删了就找不回来。",
            confirmText = "删除",
            onConfirm = {
                deleteTarget = null
                scope.launch { onToast(vm.delete(file)) }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

/* ------------------------------------------------------------------ *
 * 页签
 * ------------------------------------------------------------------ */

@Composable
private fun BackupTabs(tab: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 9.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        TabItem("备份", selected = tab == 0) { onSelect(0) }
        Spacer(Modifier.width(6.dp))
        TabItem("同步", selected = tab == 1, soon = true) { onSelect(1) }
    }
}

@Composable
private fun TabItem(label: String, selected: Boolean, soon: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(topStart = 9.dp, topEnd = 9.dp, bottomStart = 2.dp, bottomEnd = 2.dp)
    Box {
        Row(
            modifier = Modifier
                .clip(shape)
                .background(if (selected) CardPaper else HintBg)
                .border(1.dp, TabEdge, shape)
                .tapable { onClick() }
                .padding(start = 15.dp, end = 15.dp, top = 6.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                style = TextStyle(
                    fontSize = 11.sp,
                    color = if (selected) CoralDeep else Ink2,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    letterSpacing = 0.5.sp
                )
            )
            if (soon) {
                Spacer(Modifier.width(4.dp))
                Text(
                    "待上线",
                    style = TextStyle(fontSize = 7.5.sp, color = Color(0xFFB99F84)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFF5E6D0))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
        if (selected) {
            WashiTape(
                style = TapeStyle.Coral,
                modifier = Modifier.align(Alignment.TopCenter).offset(y = (-6).dp),
                width = 26.dp,
                height = 9.dp,
                rotate = -6f
            )
        }
    }
}

/* ------------------------------------------------------------------ *
 * 备份页里的零件
 * ------------------------------------------------------------------ */

/** 等宽分段选择：选中的压珊瑚色边 + 粉底；关掉时整行压暗 */
@Composable
private fun ChoiceRow(
    options: List<String>,
    selected: Int,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selected
            val shape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .alpha(if (enabled) 1f else 0.42f)
                    .clip(shape)
                    .background(if (isSelected) PinkBg else PaperDeep)
                    .border(1.dp, if (isSelected) Coral else Color.Transparent, shape)
                    .tapable(enabled = enabled) { onSelect(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = TextStyle(
                        fontSize = 11.sp,
                        color = if (isSelected) CoralDeep else Ink2,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                )
            }
        }
    }
}

@Composable
private fun HintBox(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(HintBg)
            .border(1.dp, HintEdge, RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 7.dp)
    ) {
        Text(text, style = TextStyle(fontSize = 9.5.sp, color = Color(0xFFA08B7B)))
    }
}

@Composable
private fun BackupNowButton(busy: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .shadow(
                elevation = 7.dp,
                shape = shape,
                clip = false,
                ambientColor = Color(0x44EC7B75),
                spotColor = Color(0x55EC7B75)
            )
            .clip(shape)
            .background(
                if (busy) Brush.verticalGradient(listOf(Color(0xFFEBD9C8), Color(0xFFE4D0BE)))
                else Brush.verticalGradient(listOf(CoralLight, Coral))
            )
            .tapable(enabled = !busy) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (busy) {
            Text(
                "正在备份…",
                style = TextStyle(fontSize = 14.sp, color = Ink3, fontWeight = FontWeight.Bold)
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(19.dp).clip(CircleShape).background(Color(0xEBFFFFFF)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("↓", style = TextStyle(fontSize = 12.sp, color = Coral, fontWeight = FontWeight.Bold))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "立即备份",
                    style = TextStyle(fontFamily = HandFont, fontSize = 17.sp, color = Color.White, letterSpacing = 2.sp)
                )
            }
        }
    }
}

@Composable
private fun MiniTag(text: String, bg: Color, fg: Color) {
    Text(
        text,
        style = TextStyle(fontSize = 8.5.sp, color = fg, fontWeight = FontWeight.SemiBold),
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 4.dp, vertical = 1.dp)
    )
}

@Composable
private fun BackupRow(
    file: BackupFile,
    isLatest: Boolean,
    enabled: Boolean,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StickerIcon(
            emoji = if (file.isAuto) "🔄" else "✋",
            tint = if (file.isAuto) MintBg else ButterBg,
            size = 27.dp,
            emojiScale = 0.44f,
            corner = 9.dp
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    BackupText.fileTime(file.timeMillis),
                    style = TextStyle(fontSize = 11.sp, color = Ink, fontWeight = FontWeight.SemiBold),
                    maxLines = 1
                )
                Spacer(Modifier.width(4.dp))
                if (file.isAuto) MiniTag("自动", MintBg, MintDeep) else MiniTag("手动", ButterBg, ButterDeep)
                if (isLatest) {
                    Spacer(Modifier.width(3.dp))
                    MiniTag("最新", PinkBg, CoralDeep)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                buildString {
                    file.recordCount?.let { append("${String.format(Locale.CHINA, "%,d", it)} 笔 · ") }
                    append(BackupText.size(file.sizeBytes))
                },
                style = TextStyle(fontSize = 8.5.sp, color = Ink3)
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            "恢复",
            style = TextStyle(fontSize = 9.sp, color = CoralDeep, fontWeight = FontWeight.SemiBold),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(PinkBg)
                .tapable(enabled = enabled) { onRestore() }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
        Spacer(Modifier.width(2.dp))
        Text(
            "🗑️",
            fontSize = 11.sp,
            modifier = Modifier
                .tapable(enabled = enabled) { onDelete() }
                .padding(start = 3.dp, top = 2.dp, bottom = 2.dp)
        )
    }
}

/* ------------------------------------------------------------------ *
 * 弹窗与占位页
 * ------------------------------------------------------------------ */

@Composable
private fun RestoreDialog(
    file: BackupFile,
    folderLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(CardPaper)
                .padding(15.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StickerIcon(emoji = "📥", tint = PinkBg, size = 32.dp, emojiScale = 0.46f, corner = 10.dp)
                Spacer(Modifier.width(8.dp))
                Text("恢复这份备份？", style = TextStyle(fontFamily = HandFont, fontSize = 18.sp, color = Ink))
            }
            Spacer(Modifier.height(11.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(HintBg)
                    .border(1.dp, HintEdge, RoundedCornerShape(11.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    "${BackupText.fileTime(file.timeMillis)} · ${if (file.isAuto) "自动备份" else "手动备份"}",
                    style = TextStyle(fontSize = 11.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    buildString {
                        file.recordCount?.let { append("${String.format(Locale.CHINA, "%,d", it)} 笔 · ") }
                        append(BackupText.size(file.sizeBytes))
                        append(" · 存在 $folderLabel 文件夹")
                    },
                    style = TextStyle(fontSize = 9.sp, color = Ink2)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                buildAnnotatedString {
                    append("恢复是")
                    withStyle(SpanStyle(color = CoralDeep, fontWeight = FontWeight.SemiBold)) { append("合并") }
                    append("，不是覆盖：备份里缺的账本、账户、分类会补上，同一笔只留一份，不会删掉现在的账单。")
                },
                style = TextStyle(fontSize = 10.5.sp, lineHeight = 17.sp, color = Ink2)
            )
            Spacer(Modifier.height(13.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(PaperDeep)
                        .tapable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("取消", style = TextStyle(fontSize = 11.5.sp, color = Ink2, fontWeight = FontWeight.SemiBold))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Brush.verticalGradient(listOf(CoralLight, Coral)))
                        .tapable { onConfirm() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("合并恢复", style = TextStyle(fontSize = 11.5.sp, color = Color.White, fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}

@Composable
private fun SyncPlaceholder(onBackToBackup: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box {
                StickerIcon(emoji = "☁️", tint = LilacBg, size = 66.dp, emojiScale = 0.46f)
                WashiTape(
                    style = TapeStyle.Lilac,
                    modifier = Modifier.align(Alignment.TopStart).offset(x = (-12).dp, y = (-8).dp),
                    width = 38.dp,
                    height = 14.dp,
                    rotate = -8f
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "云同步还在路上",
                style = TextStyle(fontFamily = HandFont, fontSize = 21.sp, color = Ink, letterSpacing = 1.5.sp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "先把备份做扎实：文件存在你自己的文件夹里，\n重装、换机都能导回来。",
                style = TextStyle(fontSize = 10.5.sp, lineHeight = 19.sp, color = Ink2),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "云同步上线后，用同一个账号把多台设备接起来，这边留个位置。",
                style = TextStyle(fontSize = 9.5.sp, lineHeight = 17.sp, color = Color(0xFFA08B7B)),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .clip(RoundedCornerShape(13.dp))
                    .background(HintBg)
                    .border(1.dp, HintEdge, RoundedCornerShape(13.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "← 先用本地备份",
                style = TextStyle(fontSize = 10.5.sp, color = CoralDeep, fontWeight = FontWeight.SemiBold),
                modifier = Modifier
                    .clip(RoundedCornerShape(11.dp))
                    .background(PinkBg)
                    .tapable { onBackToBackup() }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }
    }
}
