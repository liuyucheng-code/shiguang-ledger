package com.shiguang.ledger.ui.page.quick

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.shiguang.ledger.data.prefs.QuickPrefs
import com.shiguang.ledger.ocr.AiProvider
import com.shiguang.ledger.ocr.AiProviders
import com.shiguang.ledger.ocr.BalanceKind
import com.shiguang.ledger.ocr.LlmClient
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import com.shiguang.ledger.ui.component.BALL_STYLES
import com.shiguang.ledger.ui.component.BallStyleSpec
import com.shiguang.ledger.service.LedgerAccessibilityService
import com.shiguang.ledger.service.QuickBallService
import com.shiguang.ledger.ui.component.PaperCard
import com.shiguang.ledger.ui.component.paperBackdrop
import com.shiguang.ledger.ui.component.tapable
import com.shiguang.ledger.ui.theme.BlueBg
import com.shiguang.ledger.ui.theme.ButterBg
import com.shiguang.ledger.ui.theme.ChartTrack
import com.shiguang.ledger.ui.theme.Coral
import com.shiguang.ledger.ui.theme.CoralDeep
import com.shiguang.ledger.ui.theme.CoralLight
import com.shiguang.ledger.ui.theme.HandFont
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink2
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.Line
import com.shiguang.ledger.ui.theme.Mint
import com.shiguang.ledger.ui.theme.MintBg
import com.shiguang.ledger.ui.theme.MintSoft
import com.shiguang.ledger.ui.theme.Paper
import com.shiguang.ledger.ui.theme.PaperDeep
import com.shiguang.ledger.ui.theme.PinkBg
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class QuickSettingsActivity : ComponentActivity() {

    private var overlayOk by mutableStateOf(false)
    private var accChecked by mutableStateOf(false)
    private var accLive by mutableStateOf(false)

    private val askNotif = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshPerms()

        setContent {
            com.shiguang.ledger.ui.theme.AppFontScale {
            val scope = rememberCoroutineScope()
            val cfg by QuickPrefs.flow(this).collectAsState(initial = QuickPrefs.Ball())
            val ai by QuickPrefs.aiFlow(this).collectAsState(initial = QuickPrefs.Ai())

            LaunchedEffect(Unit) {
                while (true) {
                    overlayOk = Settings.canDrawOverlays(this@QuickSettingsActivity)
                    accChecked = LedgerAccessibilityService.isEnabled(this@QuickSettingsActivity)
                    accLive = LedgerAccessibilityService.isRunning()
                    delay(1000)
                }
            }

            QuickSettingsScreen(
                cfg = cfg,
                ai = ai,
                overlayOk = overlayOk,
                accChecked = accChecked,
                accLive = accLive,
                onBack = { finish() },
                onSetEnabled = { on ->
                    if (on) {
                        if (!Settings.canDrawOverlays(this)) {
                            toast("先给「悬浮窗」权限")
                            jumpOverlay()
                        } else {
                            scope.launch { QuickPrefs.setEnabled(this@QuickSettingsActivity, true) }
                            QuickBallService.start(this)
                            if (Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    } else {
                        scope.launch { QuickPrefs.setEnabled(this@QuickSettingsActivity, false) }
                        QuickBallService.stop(this)
                    }
                },
                onStyle = { v -> scope.launch { QuickPrefs.setStyle(this@QuickSettingsActivity, v) } },
                onAlpha = { v -> scope.launch { QuickPrefs.setAlpha(this@QuickSettingsActivity, v) } },
                onSize = { v -> scope.launch { QuickPrefs.setSize(this@QuickSettingsActivity, v) } },
                onEdgeHide = { v -> scope.launch { QuickPrefs.setEdgeHide(this@QuickSettingsActivity, v) } },
                onVibrate = { v -> scope.launch { QuickPrefs.setVibrate(this@QuickSettingsActivity, v) } },
                onAiEnabled = { v -> scope.launch { QuickPrefs.setAiEnabled(this@QuickSettingsActivity, v) } },
                onAiKey = { v -> scope.launch { QuickPrefs.setAiKey(this@QuickSettingsActivity, v) } },
                onAiBase = { v -> scope.launch { QuickPrefs.setAiBase(this@QuickSettingsActivity, v) } },
                onAiModel = { v -> scope.launch { QuickPrefs.setAiModel(this@QuickSettingsActivity, v) } },
                onAiVision = { v -> scope.launch { QuickPrefs.setAiVision(this@QuickSettingsActivity, v) } },
                onAiProvider = { id -> scope.launch { QuickPrefs.setAiProvider(this@QuickSettingsActivity, id) } },
                onTestAi = { c ->
                    scope.launch {
                        toast("测试中，请稍等…")
                        val out = com.shiguang.ledger.ocr.LlmClient.chat(
                            c,
                            "你是一个测试助手，只输出 json。",
                            """只输出这个 json：{"ok":true}""",
                            null,
                            32
                        )
                        toast(
                            if (out.error == null) "连接成功，模型回话了"
                            else "没连上：${out.error}"
                        )
                    }
                },
                onJumpOverlay = { jumpOverlay() },
                onJumpAccessibility = {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                },
                onJumpBattery = {
                    startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:$packageName")
                        )
                    )
                },
                onTest = {
                    if (!overlayOk) {
                        toast("先给悬浮窗权限")
                    } else if (!accLive) {
                        toast("先把无障碍服务打开")
                    } else {
                        toast("去付款页面上点一下小球试试")
                        finish()
                    }
                }
            )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPerms()
    }

    private fun refreshPerms() {
        overlayOk = Settings.canDrawOverlays(this)
        accChecked = LedgerAccessibilityService.isEnabled(this)
        accLive = LedgerAccessibilityService.isRunning()
    }

    private fun jumpOverlay() {
        startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
        )
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()
}

@Composable
private fun QuickSettingsScreen(
    cfg: QuickPrefs.Ball,
    ai: QuickPrefs.Ai,
    overlayOk: Boolean,
    accChecked: Boolean,
    accLive: Boolean,
    onBack: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onStyle: (Int) -> Unit,
    onAlpha: (Float) -> Unit,
    onSize: (Int) -> Unit,
    onEdgeHide: (Boolean) -> Unit,
    onVibrate: (Boolean) -> Unit,
    onAiEnabled: (Boolean) -> Unit,
    onAiKey: (String) -> Unit,
    onAiBase: (String) -> Unit,
    onAiModel: (String) -> Unit,
    onAiVision: (Boolean) -> Unit,
    onAiProvider: (String) -> Unit,
    onTestAi: (com.shiguang.ledger.ocr.LlmClient.Cfg) -> Unit,
    onJumpOverlay: () -> Unit,
    onJumpAccessibility: () -> Unit,
    onJumpBattery: () -> Unit,
    onTest: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .paperBackdrop()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        // ---- 顶栏 ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "‹",
                style = TextStyle(fontSize = 22.sp, color = Ink2),
                modifier = Modifier.width(24.dp).tapable { onBack() }
            )
            Text("一键记账", style = TextStyle(fontFamily = HandFont, fontSize = 19.sp, color = Ink))
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (cfg.enabled) PinkBg else PaperDeep)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    if (cfg.enabled) "已开启" else "未开启",
                    style = TextStyle(
                        fontSize = 10.sp,
                        color = if (cfg.enabled) CoralDeep else Ink3,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        Text(
            "开启后屏幕上会有一枚小球。付完款点它一下，自动认出金额、商户、商品、分类和支付方式，确认完才入账。\n" +
                "小球贴边收起时，点第一下只是把它拉出来，再点一下才识别。",
            style = TextStyle(fontSize = 10.sp, lineHeight = 16.sp, color = Ink2)
        )
        Spacer(Modifier.height(10.dp))

        // ---- 权限 ----
        PaperCard(corner = 16.dp, padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
            PermRow("👁️", MintBg, "悬浮窗权限", "让小球显示在别的应用上面",
                if (overlayOk) "已授权" else "去授权", overlayOk, onJumpOverlay)
            DashedLight()
            PermRow("♿", BlueBg, "无障碍服务", if (accLive) "正在运行" else "用来读取当前屏幕",
                when {
                    accLive -> "已开启"
                    accChecked -> "重连中"
                    else -> "去开启"
                }, accChecked, onJumpAccessibility)
            DashedLight()
            PermRow("🔋", ButterBg, "后台运行", "不然锁屏久了小球会消失",
                "去设置", false, onJumpBattery)
        }

        Spacer(Modifier.height(10.dp))

        // ---- 总开关 ----
        PaperCard(corner = 16.dp, padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
            SwRow("一键记账") {
                Toggle(cfg.enabled) { onSetEnabled(it) }
            }
            DashedLight()
            SwRow("点完震动一下") {
                Toggle(cfg.vibrate) { onVibrate(it) }
            }
            DashedLight()
            SwRow("贴边自动隐藏") {
                Toggle(cfg.edgeHide) { onEdgeHide(it) }
            }
        }

        Spacer(Modifier.height(10.dp))

        // ---- AI 识别 ----
        var keyEdit by remember { mutableStateOf<String?>(null) }
        var modelEdit by remember { mutableStateOf<String?>(null) }
        var baseEdit by remember { mutableStateOf<String?>(null) }
        val keyShown = keyEdit ?: ai.apiKey
        val modelShown = modelEdit ?: ai.model
        val baseShown = baseEdit ?: ai.baseUrl
        val provider = AiProviders.byId(ai.provider)

        PaperCard(
            corner = 16.dp,
            padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 2.dp)
        ) {
            SwRow("AI 识别（默认开）") {
                Toggle(ai.enabled) { onAiEnabled(it) }
            }
            if (ai.enabled) {
                DashedLight()
                Column(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                    Text(
                        "识别默认走 AI：商户、商品备注、支付方式和分类都由模型判断。没填 Key、断网或超时会自动退回本地规则。Key 只存在这台手机上。默认 DeepSeek，也可以换通义千问、Kimi、智谱 GLM、硅基流动；换厂商要换成对应平台的 Key。",
                        style = TextStyle(fontSize = 9.sp, lineHeight = 15.sp, color = Ink3)
                    )
                    if (ai.apiKey.isBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(ButterBg)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(
                                "还没填 Key —— 现在用的是本地规则，商户和备注基本认不出来，建议先粘一个。",
                                style = TextStyle(fontSize = 9.sp, lineHeight = 14.sp, color = Color(0xFF9A7B4E))
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("模型厂商", style = TextStyle(fontSize = 9.sp, color = Ink3))
                    Spacer(Modifier.height(4.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AiProviders.all.chunked(3).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                row.forEach { item ->
                                    AiChip(
                                        text = item.name,
                                        selected = item.id == provider.id,
                                        onClick = {
                                            // 换厂商后清掉手动输入，直接显示新厂商的默认地址和模型
                                            modelEdit = null
                                            baseEdit = null
                                            onAiProvider(item.id)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    AiField("API Key", keyShown, provider.keyHint, password = true) {
                        keyEdit = it
                        onAiKey(it)
                    }
                    AiField("模型", modelShown, provider.defaultModel.ifBlank { "模型名称" }) {
                        modelEdit = it
                        onAiModel(it)
                    }
                    if (provider.models.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            provider.models.chunked(2).forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    row.forEach { m ->
                                        AiChip(
                                            text = m,
                                            selected = modelShown == m,
                                            small = true,
                                            onClick = {
                                                modelEdit = null
                                                onAiModel(m)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (row.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            provider.visionNote,
                            style = TextStyle(fontSize = 8.5.sp, color = Ink3)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    AiField("接口地址", baseShown, provider.baseUrl.ifBlank { "https://…/v1" }) {
                        baseEdit = it
                        onAiBase(it)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "允许上传截图兜底",
                                style = TextStyle(fontSize = 11.5.sp, color = Ink)
                            )
                            Text(
                                "只在这页文字读不出金额时才发截图",
                                style = TextStyle(fontSize = 8.5.sp, color = Ink3)
                            )
                        }
                        Toggle(ai.vision) { onAiVision(it) }
                    }

                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (keyShown.isBlank()) PaperDeep else MintBg)
                            .tapable {
                                if (keyShown.isBlank()) return@tapable
                                onTestAi(
                                    com.shiguang.ledger.ocr.LlmClient.Cfg(
                                        baseUrl = baseShown.ifBlank { provider.baseUrl },
                                        apiKey = keyShown,
                                        model = modelShown.ifBlank { provider.defaultModel },
                                        provider = provider.id
                                    )
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (keyShown.isBlank()) "先填 Key 再测连接" else "测试一下连接",
                            style = TextStyle(
                                fontSize = 10.5.sp,
                                color = if (keyShown.isBlank()) Ink3 else Color(0xFF5E9C79),
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    AiBalanceBlock(
                        apiKey = keyShown,
                        baseUrl = baseShown.ifBlank { provider.baseUrl },
                        provider = provider
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- 外观 ----
        SectionTitle("悬浮球外观")
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BALL_STYLES.withIndex().chunked(5).forEach { chunk ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    chunk.forEach { (index, spec) ->
                        StyleItem(spec, index, cfg.style, onStyle, Modifier.weight(1f))
                    }
                    // 最后一行不满 5 个时补占位，保证列宽一致
                    repeat(5 - chunk.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("透明度", style = TextStyle(fontSize = 10.5.sp, color = Ink2))
            Spacer(Modifier.weight(1f))
            Text(
                "${(cfg.alpha * 100).toInt()}%",
                style = TextStyle(fontSize = 10.5.sp, color = CoralDeep, fontWeight = FontWeight.Bold)
            )
        }
        Slider(
            value = cfg.alpha,
            onValueChange = { onAlpha(it) },
            valueRange = 0.25f..1f,
            colors = SliderDefaults.colors(
                thumbColor = Coral,
                activeTrackColor = Coral,
                inactiveTrackColor = ChartTrack
            )
        )

        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("大小", style = TextStyle(fontSize = 10.5.sp, color = Ink2))
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .clip(RoundedCornerShape(11.dp))
                    .background(PaperDeep)
                    .padding(3.dp)
            ) {
                Row {
                    listOf("小", "中", "大").forEachIndexed { i, s ->
                        val on = cfg.size == i
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (on) Color(0xFFFFFDF8) else Color.Transparent)
                                .tapable { onSize(i) }
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                        ) {
                            Text(
                                s,
                                style = TextStyle(
                                    fontSize = 10.5.sp,
                                    color = if (on) CoralDeep else Ink2,
                                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal
                                )
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // ---- 隐私 ----
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFFF0F7F3))
                .border(1.3.dp, Color(0xFFCBE3D6), RoundedCornerShape(14.dp))
                .padding(horizontal = 11.dp, vertical = 9.dp)
        ) {
            Text(
                if (ai.enabled) {
                    val visionNote = if (ai.vision) "文字读不出来时，截图会发给模型。" else "截图不会外传。"
                    "🔐 只在你点小球的那一刻读一次屏幕。截图在内存里识别完就丢；「商户/分类」这些文字会发给 ${ai.model} 判断。$visionNote"
                } else {
                    "🔐 只在你点小球的那一刻读一次屏幕。截图只在内存里识别，识别完立刻丢弃，不保存、不上传、不联网。"
                },
                style = TextStyle(fontSize = 9.sp, lineHeight = 15.sp, color = Color(0xFF6B907E))
            )
        }

        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(PaperDeep)
                .tapable { onTest() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                "去付款页面试一下",
                style = TextStyle(fontSize = 12.sp, color = Ink2, fontWeight = FontWeight.Medium)
            )
        }

        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun PermRow(
    emoji: String,
    bg: Color,
    title: String,
    sub: String,
    action: String,
    ok: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .tapable { onClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(bg),
            contentAlignment = Alignment.Center
        ) { Text(emoji, fontSize = 13.sp) }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = TextStyle(fontSize = 11.5.sp, color = Ink, fontWeight = FontWeight.Medium))
            Text(sub, style = TextStyle(fontSize = 8.5.sp, color = Ink3))
        }
        Box(
            Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(if (ok) Color(0xFFEAF6EF) else Color(0xFFFCF3DC))
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                action,
                style = TextStyle(
                    fontSize = 9.sp,
                    color = if (ok) Color(0xFF5E9C79) else Color(0xFFC08E33),
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

@Composable
private fun SwRow(title: String, right: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = TextStyle(fontSize = 11.5.sp, color = Ink))
        Spacer(Modifier.weight(1f))
        right()
    }
}

@Composable
private fun Toggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    val p by animateFloatAsState(if (checked) 1f else 0f, label = "t")
    Box(
        modifier = Modifier
            .size(width = 40.dp, height = 22.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (checked) Brush.horizontalGradient(listOf(MintSoft, Mint))
                else Brush.horizontalGradient(listOf(Color(0xFFE7D8C6), Color(0xFFE7D8C6)))
            )
            .tapable { onChange(!checked) }
    ) {
        Box(
            Modifier
                .offset(x = (2 + p * 18).dp, y = 2.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
private fun StyleItem(
    spec: BallStyleSpec,
    index: Int,
    current: Int,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val on = current == index
    val shape = if (spec.round) CircleShape else RoundedCornerShape(spec.cornerDp.dp)
    Column(
        modifier = modifier.tapable { onPick(index) },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(shape)
                .background(
                    // 单色样式（光点/极简/朱印）不能走渐变，不然 Compose 直接抛
                    if (spec.colors.size >= 2) Brush.verticalGradient(spec.colors.map { Color(it) })
                    else SolidColor(Color(spec.colors.first()))
                )
                .border(
                    width = when {
                        on -> 2.dp
                        spec.strokeDp > 0f -> spec.strokeDp.dp
                        else -> 0.dp
                    },
                    color = when {
                        on -> Coral
                        spec.strokeDp > 0f -> Color(spec.strokeColor)
                        else -> Color.Transparent
                    },
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (spec.glyph.isNotEmpty()) {
                Text(
                    spec.glyph,
                    style = TextStyle(
                        fontSize = (15 * spec.textScale).sp,
                        fontWeight = if (spec.bold) FontWeight.Bold else FontWeight.Normal,
                        color = Color(spec.textColor)
                    )
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            spec.name,
            style = TextStyle(
                fontSize = 8.5.sp,
                color = if (on) CoralDeep else Ink2,
                fontWeight = if (on) FontWeight.Bold else FontWeight.Normal
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun SectionTitle(t: String) {
    Text(t, style = TextStyle(fontFamily = HandFont, fontSize = 15.sp, color = Ink))
}

@Composable
private fun DashedLight() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Line.copy(alpha = 0.6f))
    )
}

/** 厂商 / 模型选择用的小圆角片 */
@Composable
private fun AiChip(
    text: String,
    selected: Boolean,
    small: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(if (small) 26.dp else 30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) PinkBg else Color(0xFFFFFDF8))
            .border(
                1.dp,
                if (selected) Coral else Line.copy(alpha = 0.8f),
                RoundedCornerShape(9.dp)
            )
            .tapable { onClick() }
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = TextStyle(
                fontSize = if (small) 8.5.sp else 10.sp,
                color = if (selected) CoralDeep else Ink2,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            ),
            maxLines = 1
        )
    }
}

/** 手帐风的输入框：一行标签 + 一个圆角纸片 */
@Composable
private fun AiField(
    label: String,
    value: String,
    placeholder: String,
    password: Boolean = false,
    onChange: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = TextStyle(fontSize = 9.sp, color = Ink3))
        Spacer(Modifier.height(3.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFFFFDF8))
                .border(1.dp, Line.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                .padding(horizontal = 9.dp, vertical = 8.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 10.5.sp, color = Ink),
                cursorBrush = SolidColor(Coral),
                visualTransformation = if (password) PasswordVisualTransformation()
                else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (password) KeyboardType.Password else KeyboardType.Uri
                ),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) {
                            Text(placeholder, style = TextStyle(fontSize = 10.5.sp, color = Ink3))
                        }
                        inner()
                    }
                }
            )
        }
    }
}

/** AI 配置里的余额块：按厂商查 / 刷新实时余额；没有公开接口的厂商只显示一句说明 */
@Composable
private fun AiBalanceBlock(apiKey: String, baseUrl: String, provider: AiProvider) {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var balance by remember { mutableStateOf<LlmClient.BalanceOut?>(null) }
    var updatedAt by remember { mutableStateOf("") }

    // Key / 接口地址 / 厂商改了，旧余额就不再可信，先清掉
    LaunchedEffect(apiKey, baseUrl, provider.id) {
        balance = null
        updatedAt = ""
    }

    if (provider.balance == BalanceKind.NONE) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(11.dp))
                .background(Color(0xFFFFFDF8))
                .border(1.dp, Line.copy(alpha = 0.8f), RoundedCornerShape(11.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text("模型账户余额", style = TextStyle(fontSize = 9.sp, color = Ink3))
            Spacer(Modifier.height(3.dp))
            Text(
                "${provider.name}没有公开的余额查询接口，请到官网控制台查看",
                style = TextStyle(fontSize = 10.sp, lineHeight = 14.sp, color = Ink2)
            )
        }
        return
    }

    val keyOk = apiKey.isNotBlank()
    val query: () -> Unit = {
        if (!loading && keyOk) {
            loading = true
            scope.launch {
                val out = LlmClient.balance(
                    LlmClient.Cfg(
                        baseUrl = baseUrl,
                        apiKey = apiKey.trim(),
                        model = "",
                        provider = provider.id
                    )
                )
                balance = out
                loading = false
                updatedAt = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
            }
        }
    }

    val current = balance
    val ok = current != null && current.error == null && current.infos.isNotEmpty()

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(Color(0xFFFFFDF8))
            .border(1.dp, Line.copy(alpha = 0.8f), RoundedCornerShape(11.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("模型账户余额", style = TextStyle(fontSize = 9.sp, color = Ink3))
                Spacer(Modifier.height(2.dp))
                when {
                    loading -> Text(
                        "正在查询…",
                        style = TextStyle(fontSize = 10.5.sp, color = Ink2)
                    )
                    current == null -> Text(
                        if (keyOk) "点右侧查一下还剩多少钱" else "先填 Key 才能查余额",
                        style = TextStyle(fontSize = 10.5.sp, color = Ink3)
                    )
                    current.error != null -> Text(
                        current.error,
                        style = TextStyle(fontSize = 10.sp, lineHeight = 14.sp, color = CoralDeep)
                    )
                    else -> {
                        val main = current.infos.first()
                        Text(
                            currencyPrefix(main.currency) + main.total,
                            style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                        )
                    }
                }
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (!keyOk || loading) PaperDeep else MintBg)
                    .tapable(enabled = keyOk && !loading) { query() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    when {
                        loading -> "查询中…"
                        ok -> "刷新"
                        else -> "查看余额"
                    },
                    style = TextStyle(
                        fontSize = 10.sp,
                        color = if (!keyOk) Ink3 else Color(0xFF5E9C79),
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
        if (current != null && current.error == null && current.infos.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                if (current.available) "余额可用" else "余额不足，可能无法继续调用",
                style = TextStyle(
                    fontSize = 9.sp,
                    color = if (current.available) Mint else CoralDeep,
                    fontWeight = FontWeight.Medium
                )
            )
            current.infos.forEachIndexed { index, info ->
                if (index > 0) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${currencyPrefix(info.currency)}${info.total}",
                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                    )
                }
                Text(
                    "充值 ${info.toppedUp} · 赠送 ${info.granted}",
                    style = TextStyle(fontSize = 9.sp, color = Ink2)
                )
            }
            if (updatedAt.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    "更新于 $updatedAt",
                    style = TextStyle(fontSize = 8.5.sp, color = Ink3)
                )
            }
        }
    }
}

private fun currencyPrefix(currency: String): String = when (currency.uppercase()) {
    "CNY", "RMB" -> "¥"
    "USD" -> "$"
    else -> if (currency.isBlank()) "" else "$currency "
}
