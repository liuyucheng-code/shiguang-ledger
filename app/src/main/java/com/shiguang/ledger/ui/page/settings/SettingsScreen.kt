package com.shiguang.ledger.ui.page.settings

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shiguang.ledger.BuildConfig
import com.shiguang.ledger.data.prefs.SettingsPrefs
import com.shiguang.ledger.ui.component.DashedLine
import com.shiguang.ledger.ui.component.LeafSwitch
import com.shiguang.ledger.ui.component.PaperCard
import com.shiguang.ledger.ui.component.StickerIcon
import com.shiguang.ledger.ui.component.SubHeader
import com.shiguang.ledger.ui.component.paperBackdrop
import com.shiguang.ledger.ui.component.tapable
import com.shiguang.ledger.ui.theme.BlueBg
import com.shiguang.ledger.ui.theme.ButterBg
import com.shiguang.ledger.ui.theme.Coral
import com.shiguang.ledger.ui.theme.CoralDeep
import com.shiguang.ledger.ui.theme.HandFont
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink2
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.LilacBg
import com.shiguang.ledger.ui.theme.MintBg
import com.shiguang.ledger.ui.theme.PaperDeep
import com.shiguang.ledger.ui.theme.PinkBg
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val FEEDBACK_URL = "https://github.com/liuyucheng-code/shiguang-ledger/issues"

private const val PRIVACY_TEXT =
    "🔐 记账数据只存在这台手机。一键记账默认用 AI 识别：你点球的那一刻，页面文字（以及你允许时的截图）会发给模型，" +
        "用来判断商户、备注、支付方式和分类；关掉 AI 就一直本地识别，不联网。"

private const val MIT_LICENSE = """MIT License

Copyright (c) 2026 liuyucheng

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE."""

/**
 * 设置页：字号、周起始日、隐藏金额、关于（隐私说明 / 开源许可 / 意见反馈）。
 * 偏好改完立即生效，没有「保存」按钮。
 */
@Composable
fun SettingsScreen(onBack: () -> Unit, onToast: (String) -> Unit) {
    val ctx = LocalContext.current
    val settings by SettingsPrefs.flow(ctx).collectAsState(initial = SettingsPrefs.Settings())
    val scope = rememberCoroutineScope()

    var showPrivacy by remember { mutableStateOf(false) }
    var showLicense by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().paperBackdrop(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 22.dp)
    ) {
        item { SubHeader(title = "设置", onBack = onBack) }
        item { Spacer(Modifier.height(6.dp)) }

        // ---- 外观 ----
        item { GroupLabel("外观") }
        item {
            PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 11.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StickerIcon(emoji = "🔤", tint = ButterBg, size = 32.dp, emojiScale = 0.44f, corner = 10.dp)
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "字体大小",
                            style = TextStyle(fontSize = 12.5.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "调整后全 App 立即生效",
                            style = TextStyle(fontSize = 9.sp, color = Ink3)
                        )
                    }
                }
                Spacer(Modifier.height(9.dp))
                val labels = SettingsPrefs.FONT_OPTIONS.map { it.second }
                val selectedIndex = SettingsPrefs.FONT_OPTIONS
                    .indexOfFirst { abs(it.first - settings.fontScale) < 0.01f }
                    .let { if (it < 0) 1 else it }
                ChoiceRow(options = labels, selected = selectedIndex) { index ->
                    scope.launch { SettingsPrefs.setFontScale(ctx, SettingsPrefs.FONT_OPTIONS[index].first) }
                }
                Spacer(Modifier.height(9.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFFFF9EC))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        "预览：今天记一笔，生活有迹可循 · ¥28.50",
                        style = TextStyle(fontSize = 11.sp, color = Ink2)
                    )
                }
            }
        }

        item { Spacer(Modifier.height(9.dp)) }

        // ---- 日历 ----
        item { GroupLabel("日历") }
        item {
            PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 11.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StickerIcon(emoji = "📅", tint = MintBg, size = 32.dp, emojiScale = 0.44f, corner = 10.dp)
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "周起始日",
                            style = TextStyle(fontSize = 12.5.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "日历表头从周几开始排",
                            style = TextStyle(fontSize = 9.sp, color = Ink3)
                        )
                    }
                }
                Spacer(Modifier.height(9.dp))
                ChoiceRow(
                    options = listOf("周一", "周日"),
                    selected = if (settings.weekStart == SettingsPrefs.WEEK_MONDAY) 0 else 1
                ) { index ->
                    scope.launch {
                        SettingsPrefs.setWeekStart(
                            ctx,
                            if (index == 0) SettingsPrefs.WEEK_MONDAY else SettingsPrefs.WEEK_SUNDAY
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(9.dp)) }

        // ---- 隐私 ----
        item { GroupLabel("隐私") }
        item {
            PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tapable {
                            scope.launch { SettingsPrefs.setHideAmount(ctx, !settings.hideAmount) }
                        }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StickerIcon(emoji = "🙈", tint = LilacBg, size = 32.dp, emojiScale = 0.44f, corner = 10.dp)
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "隐藏金额",
                            style = TextStyle(fontSize = 12.5.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "首页、账单金额显示 ****，点一下临时显示 5 秒",
                            style = TextStyle(fontSize = 9.sp, color = Ink3, lineHeight = 13.sp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    LeafSwitch(checked = settings.hideAmount)
                }
            }
        }

        item { Spacer(Modifier.height(9.dp)) }

        // ---- 关于 ----
        item { GroupLabel("关于") }
        item {
            PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
                AboutRow(
                    emoji = "📦",
                    iconBg = BlueBg,
                    title = "版本",
                    right = "v${BuildConfig.VERSION_NAME}"
                ) {}
                DashedLine()
                AboutRow(
                    emoji = "🔐",
                    iconBg = MintBg,
                    title = "隐私说明",
                    right = "›"
                ) { showPrivacy = true }
                DashedLine()
                AboutRow(
                    emoji = "📜",
                    iconBg = PaperDeep,
                    title = "开源许可",
                    right = "MIT ›"
                ) { showLicense = true }
                DashedLine()
                AboutRow(
                    emoji = "💬",
                    iconBg = ButterBg,
                    title = "意见反馈",
                    right = "GitHub Issues ›"
                ) {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(FEEDBACK_URL))
                    runCatching { ctx.startActivity(intent) }
                        .onFailure { onToast("没找到浏览器，地址：$FEEDBACK_URL") }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }

        item {
            Text(
                "设置改完即生效，只存在这台手机里",
                style = TextStyle(fontSize = 9.sp, color = Ink3),
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }

    if (showPrivacy) {
        InfoDialog(
            title = "隐私说明",
            body = PRIVACY_TEXT,
            onDismiss = { showPrivacy = false }
        )
    }

    if (showLicense) {
        InfoDialog(
            title = "开源许可",
            body = "$MIT_LICENSE\n\n内置字体：Ma Shan Zheng（马善政毛笔楷书），SIL Open Font License 1.1。\n" +
                "其余第三方库（AndroidX、Room、ML Kit 等）遵循各自的开源许可。",
            onDismiss = { showLicense = false }
        )
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text,
        style = TextStyle(fontFamily = HandFont, fontSize = 15.sp, color = Ink),
        modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
    )
}

/** 等宽分段选择：选中的一档压珊瑚色边 + 粉底 */
@Composable
private fun ChoiceRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selected
            val shape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(shape)
                    .background(if (isSelected) PinkBg else PaperDeep)
                    .border(1.dp, if (isSelected) Coral else Color.Transparent, shape)
                    .tapable { onSelect(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = TextStyle(
                        fontSize = 11.5.sp,
                        color = if (isSelected) CoralDeep else Ink2,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                )
            }
        }
    }
}

@Composable
private fun AboutRow(
    emoji: String,
    iconBg: Color,
    title: String,
    right: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .tapable { onClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        StickerIcon(emoji = emoji, tint = iconBg, size = 27.dp, emojiScale = 0.44f, corner = 9.dp)
        Spacer(Modifier.width(9.dp))
        Text(title, style = TextStyle(fontSize = 12.sp, color = Ink))
        Spacer(Modifier.weight(1f))
        Text(right, style = TextStyle(fontSize = 9.5.sp, color = Ink3))
    }
}

@Composable
private fun InfoDialog(title: String, body: String, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(com.shiguang.ledger.ui.theme.CardPaper)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = TextStyle(fontFamily = HandFont, fontSize = 17.sp, color = Ink))
                Spacer(Modifier.weight(1f))
                Text(
                    "✕",
                    style = TextStyle(fontSize = 13.sp, color = Ink3),
                    modifier = Modifier.padding(4.dp).tapable { onDismiss() }
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                body,
                style = TextStyle(fontSize = 10.5.sp, lineHeight = 17.sp, color = Ink2),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(PinkBg)
                    .tapable { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "知道了",
                    style = TextStyle(fontSize = 11.5.sp, color = CoralDeep, fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}
