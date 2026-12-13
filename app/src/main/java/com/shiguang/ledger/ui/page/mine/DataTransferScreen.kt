package com.shiguang.ledger.ui.page.mine

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiguang.ledger.data.repo.ImportReport
import com.shiguang.ledger.ui.component.DashedLine
import com.shiguang.ledger.ui.component.NoteCard
import com.shiguang.ledger.ui.component.NoteTone
import com.shiguang.ledger.ui.component.PaperCard
import com.shiguang.ledger.ui.component.StatStrip
import com.shiguang.ledger.ui.component.StripItem
import com.shiguang.ledger.ui.component.SubHeader
import com.shiguang.ledger.ui.component.paperBackdrop
import com.shiguang.ledger.ui.component.tapable
import com.shiguang.ledger.ui.ledgerViewModel
import com.shiguang.ledger.ui.theme.HandFont
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.LilacBg
import com.shiguang.ledger.ui.theme.Mint
import com.shiguang.ledger.ui.theme.MintBg
import com.shiguang.ledger.ui.theme.PinkBg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/**
 * 数据导入导出。
 *
 * 用系统文件选择器（SAF）读写，不申请存储权限：导出由用户挑目录，导入由用户挑文件，
 * 权限只在这一来一回里生效。
 * 导入不弹「覆盖/合并」的选择——合并 + 按笔去重本身是幂等的，导两次不会翻倍，
 * 也就没有选错就把账清空的风险。
 */
@Composable
fun DataTransferScreen(onBack: () -> Unit, onToast: (String) -> Unit) {
    val vm = ledgerViewModel { DataTransferViewModel(it) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var count by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) { count = vm.recordCount() }

    fun toast(msg: String) {
        message = msg
        onToast(msg)
    }

    // ---- 导出 CSV ----
    val createCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val ok = writeText(ctx, uri, vm.csvText())
            busy = false
            if (ok) toast("CSV 已导出，可以用 Excel 打开") else toast("导出失败，换个位置再试")
        }
    }

    // ---- 导出 JSON 备份 ----
    val createJson = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val ok = writeText(ctx, uri, vm.jsonText())
            busy = false
            if (ok) toast("完整备份已导出") else toast("导出失败，换个位置再试")
        }
    }

    // ---- 导入（JSON / CSV 自动识别）----
    val openFile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val text = readText(ctx, uri)
            if (text == null) {
                busy = false
                toast("文件读不出来，可能没有访问权限")
                return@launch
            }
            val result = runCatching { vm.importText(text) }
            busy = false
            val report: ImportReport? = result.getOrNull()
            if (report != null) {
                count = vm.recordCount()
                toast("导入完成：" + vm.reportText(report))
            } else {
                toast(result.exceptionOrNull()?.message ?: "导入失败")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .paperBackdrop()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 22.dp)
    ) {
        SubHeader(title = "数据导入导出", onBack = onBack)

        Spacer(Modifier.height(6.dp))

        StatStrip(
            items = listOf(
                StripItem("本机账单", "$count 笔", Ink),
                StripItem("导出格式", "CSV / JSON", Ink),
                StripItem("导入", "自动识别", Ink)
            )
        )

        Spacer(Modifier.height(9.dp))

        SectionLabel("导出")
        Spacer(Modifier.height(4.dp))
        PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
            IoRow(
                emoji = "📊",
                bg = MintBg,
                title = "导出 CSV",
                subtitle = "Excel / WPS 双击就能看，一列一笔",
                enabled = !busy
            ) {
                if (count == 0) toast("还没有账单，导出来只有表头") else createCsv.launch(vm.defaultFileName("csv"))
            }
            DashedLine()
            IoRow(
                emoji = "🗂️",
                bg = LilacBg,
                title = "导出完整备份",
                subtitle = "JSON，含账户余额和分类图标，可原样导回",
                enabled = !busy
            ) {
                if (count == 0) toast("还没有账单，导出来是空备份") else createJson.launch(vm.defaultFileName("json"))
            }
        }

        Spacer(Modifier.height(9.dp))

        SectionLabel("导入")
        Spacer(Modifier.height(4.dp))
        PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
            IoRow(
                emoji = "📥",
                bg = PinkBg,
                title = if (busy) "正在处理…" else "选择文件导入",
                subtitle = "JSON 备份或 CSV 都行，按内容自动判断",
                enabled = !busy
            ) {
                openFile.launch(
                    arrayOf(
                        "application/json",
                        "text/csv",
                        "text/comma-separated-values",
                        "text/plain",
                        "application/octet-stream"
                    )
                )
            }
        }

        if (message != null) {
            Spacer(Modifier.height(9.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFF0F7F3))
                    .padding(horizontal = 11.dp, vertical = 10.dp)
            ) {
                Text(
                    message!!,
                    style = TextStyle(fontSize = 10.sp, lineHeight = 16.sp, color = Color(0xFF6B907E))
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        NoteCard(
            emoji = "🔁",
            text = "导入是合并，不是覆盖：账户和分类按名字对上就复用，账单按「时间 + 金额 + 分类 + 支付方式 + 备注」判重，" +
                "同一个文件导两次不会翻倍。换新手机时，先导出一份 JSON 备份最稳妥。",
            tone = NoteTone.Butter
        )

        Spacer(Modifier.height(8.dp))

        NoteCard(
            emoji = "🔐",
            text = "导入导出全程在本机完成，不经过任何服务器。导出的文件存在你自己选的位置，记得别随手发到群里。",
            tone = NoteTone.Mint
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 2.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, style = TextStyle(fontFamily = HandFont, fontSize = 15.sp, color = Ink))
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun IoRow(
    emoji: String,
    bg: Color,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .tapable(enabled = enabled) { onClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bg),
            contentAlignment = Alignment.Center
        ) { Text(emoji, fontSize = 17.sp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = TextStyle(
                    fontSize = 12.5.sp,
                    color = if (enabled) Ink else Ink3,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = TextStyle(fontSize = 9.sp, color = Ink3))
        }
        Text("›", style = TextStyle(fontSize = 14.sp, color = Color(0xFFDECDB8)))
    }
}

// ---------- 文件读写 ----------

private suspend fun writeText(ctx: Context, uri: Uri, text: String): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            // 用 "w" 而不是 "wt"：文本模式会把 \n 再翻成 \r\n，CSV 里就变成 \r\r\n
            ctx.contentResolver.openOutputStream(uri, "w")?.use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return@runCatching false
            true
        }.getOrDefault(false)
    }

private suspend fun readText(ctx: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@runCatching null
            decodeSmart(bytes)
        }.getOrNull()
    }

/**
 * 先按 UTF-8 严格解码；出现非法字节再退回 GBK。
 * Windows 版 Excel 另存的 CSV 往往是 GBK，直接当 UTF-8 读会把中文读成问号。
 */
private fun decodeSmart(bytes: ByteArray): String {
    if (bytes.isEmpty()) return ""
    val utf8 = runCatching {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    }.getOrNull()
    if (utf8 != null) return utf8
    return runCatching { String(bytes, charset("GBK")) }.getOrDefault(String(bytes, Charsets.ISO_8859_1))
}
