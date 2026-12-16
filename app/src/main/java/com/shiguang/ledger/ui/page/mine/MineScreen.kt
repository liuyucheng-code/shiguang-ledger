package com.shiguang.ledger.ui.page.mine

import android.content.Intent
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiguang.ledger.data.prefs.ProfilePrefs
import com.shiguang.ledger.data.prefs.QuickPrefs
import com.shiguang.ledger.ui.component.CoffeeRing
import com.shiguang.ledger.ui.component.DashedLine
import com.shiguang.ledger.ui.component.PaperCard
import com.shiguang.ledger.ui.component.PolaroidCard
import com.shiguang.ledger.ui.component.StampBadge
import com.shiguang.ledger.ui.component.StickerIcon
import com.shiguang.ledger.ui.component.SubHeader
import com.shiguang.ledger.ui.component.TapeStyle
import com.shiguang.ledger.ui.component.WashiTape
import com.shiguang.ledger.ui.component.paperBackdrop
import com.shiguang.ledger.ui.component.tapable
import com.shiguang.ledger.ui.ledgerViewModel
import com.shiguang.ledger.ui.page.quick.QuickSettingsActivity
import com.shiguang.ledger.ui.theme.BlueBg
import com.shiguang.ledger.ui.theme.ButterBg
import com.shiguang.ledger.ui.theme.CoralDeep
import com.shiguang.ledger.ui.theme.HandFont
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink2
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.LType
import com.shiguang.ledger.ui.theme.LilacBg
import com.shiguang.ledger.ui.theme.Mint
import com.shiguang.ledger.ui.theme.MintBg
import com.shiguang.ledger.ui.theme.PaperDeep
import com.shiguang.ledger.ui.theme.PinkBg
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun MineScreen(
    onToast: (String) -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenData: () -> Unit,
    onOpenLedgers: () -> Unit
) {
    val vm = ledgerViewModel { MineViewModel(it) }
    val state by vm.state.collectAsState()
    val ctx = LocalContext.current
    val quick by QuickPrefs.flow(ctx).collectAsState(initial = QuickPrefs.Ball())
    val profile by ProfilePrefs.flow(ctx).collectAsState(initial = ProfilePrefs.Profile())
    var editingProfile by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize().paperBackdrop(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 74.dp)
    ) {
        item {
            Box(Modifier.fillMaxWidth()) {
                CoffeeRing(
                    modifier = Modifier.align(Alignment.CenterEnd).offset(x = 26.dp, y = 30.dp),
                    size = 66.dp,
                    alpha = 0.13f,
                    rotate = 12f
                )
                SubHeader(
                    title = "我的",
                    action = "设置 ⚙",
                    actionTint = Ink3,
                    actionBg = Color.Transparent,
                    onAction = { onToast("设置页在 M4 做") }
                )
            }
        }

        item {
            val season = when (LocalDate.now().monthValue) {
                12, 1, 2 -> "冬"
                3, 4, 5 -> "春"
                6, 7, 8 -> "夏"
                else -> "秋"
            }
            Box(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp)) {
                PolaroidCard(
                    emoji = profile.avatar,
                    caption = "拾光 · ${LocalDate.now().year} $season",
                    modifier = Modifier.fillMaxWidth(),
                    rotate = -1.4f,
                    photoHeight = 78.dp,
                    decorEmojis = listOf("🍃", "☕")
                )
                WashiTape(
                    style = TapeStyle.Butter,
                    modifier = Modifier.align(Alignment.TopStart).offset(x = (-4).dp, y = (-6).dp),
                    width = 38.dp,
                    height = 14.dp,
                    rotate = -6f
                )
                StampBadge(
                    lines = listOf("已记", "${state.totalDays}天"),
                    modifier = Modifier.align(Alignment.BottomEnd).offset(x = (-6).dp, y = (-14).dp),
                    size = 44.dp,
                    rotate = 9f
                )
            }
        }

        item { Spacer(Modifier.height(8.dp)) }

        // ---- 头像卡：点一下可以改账本名和头像 ----
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFFFF3EE), Color(0xFFFDE8E3))))
                    .border(1.3.dp, Color(0xFFF6C9C0), RoundedCornerShape(18.dp))
                    .tapable { editingProfile = true }
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) { Text(profile.avatar, fontSize = 22.sp) }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                state.ledgerName.ifBlank { profile.ledgerName },
                                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "✎",
                                style = TextStyle(fontSize = 10.sp, color = Color(0xFFC09A90))
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "已记录 ${state.totalDays} 天 · ${state.totalRecords} 笔",
                            style = TextStyle(fontSize = 9.5.sp, color = Color(0xFFB88C82))
                        )
                    }
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xBFFFFFFF))
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            state.streak.toString(),
                            style = TextStyle(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoralDeep,
                                lineHeight = 16.sp
                            )
                        )
                        Text(
                            "连续天数",
                            style = TextStyle(fontSize = 8.sp, color = Color(0xFFB88C82))
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(10.dp)) }

        // ---- 快捷记账：一键记账的入口 ----
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 2.dp, end = 2.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "快捷记账",
                    style = TextStyle(fontFamily = HandFont, fontSize = 15.sp, color = Ink)
                )
                Spacer(Modifier.weight(1f))
                Text("NEW", style = TextStyle(fontSize = 8.sp, color = CoralDeep, fontWeight = FontWeight.Bold))
            }
        }
        item {
            PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .tapable { ctx.startActivity(Intent(ctx, QuickSettingsActivity::class.java)) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StickerIcon(
                        emoji = "📸",
                        tint = LilacBg,
                        size = 37.dp,
                        emojiScale = 0.46f,
                        corner = 12.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "一键记账",
                            style = TextStyle(fontSize = 12.5.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (quick.enabled) "小球已就绪 · 付款后点一下" else "付款后点悬浮球，自动认出金额、商户和支付方式",
                            style = TextStyle(fontSize = 9.sp, color = if (quick.enabled) Mint else Ink3)
                        )
                    }
                    // 开关只做状态展示，点击整行进设置页
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 20.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (quick.enabled) Mint else Color(0xFFE7D8C6))
                    ) {
                        Box(
                            Modifier
                                .padding(top = 2.dp)
                                .padding(start = if (quick.enabled) 18.dp else 2.dp)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(9.dp)) }

        // ---- 第一组菜单 ----
        item {
            PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
                MenuRow("💼", MintBg, "账户管理", "${state.accountCount} 个账户 ›") {
                    onOpenAccounts()
                }
                DashedLine()
                MenuRow("🗂️", PinkBg, "分类管理", "${state.categoryCount} 个分类 ›") {
                    onOpenCategories()
                }
                DashedLine()
                MenuRow("🤖", ButterBg, "自动记账", "未开启 ›") {
                    onToast("自动记账在 M2 上线")
                }
                DashedLine()
                MenuRow("📚", BlueBg, "多账本", "${state.ledgerName.ifBlank { profile.ledgerName }} ›") {
                    onOpenLedgers()
                }
            }
        }

        item { Spacer(Modifier.height(9.dp)) }

        // ---- 第二组菜单 ----
        item {
            PaperCard(corner = 16.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
                MenuRow("☁️", LilacBg, "备份与同步", "未开启 ›") { onToast("备份在 M4 做") }
                DashedLine()
                MenuRow("🔒", PaperDeep, "应用锁", "未开启 ›") { onToast("应用锁在 M4 做") }
                DashedLine()
                MenuRow("📤", PaperDeep, "数据导入导出", "CSV / JSON ›") { onOpenData() }
                DashedLine()
                MenuRow("💬", PaperDeep, "意见反馈", "›") { onToast("反馈入口还没接") }
            }
        }

        item { Spacer(Modifier.height(9.dp)) }

        // ---- 隐私说明 ----
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFF0F7F3))
                    .border(1.3.dp, Color(0xFFCBE3D6), RoundedCornerShape(14.dp))
                    .padding(horizontal = 11.dp, vertical = 9.dp)
            ) {
                Text(
                    "🔐 记账数据只存在这台手机。一键记账默认用 AI 识别：你点球的那一刻，页面文字（以及你允许时的截图）会发给模型，用来判断商户、备注、支付方式和分类；关掉 AI 就一直本地识别，不联网。",
                    style = TextStyle(fontSize = 9.5.sp, lineHeight = 16.sp, color = Color(0xFF6B907E))
                )
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "— 慢慢记，记得久一点 —",
                    style = TextStyle(
                        fontFamily = HandFont,
                        fontSize = 13.sp,
                        color = Color(0xFFB79E86),
                        letterSpacing = 2.sp
                    ),
                    modifier = Modifier.rotate(-1.5f)
                )
                WashiTape(
                    style = TapeStyle.Mint,
                    modifier = Modifier.align(Alignment.BottomCenter).offset(y = 12.dp),
                    width = 40.dp,
                    height = 13.dp,
                    rotate = -3f
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "拾光账本 v${com.shiguang.ledger.BuildConfig.VERSION_NAME}",
                style = TextStyle(fontSize = 8.5.sp, color = Ink3),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
    }

    if (editingProfile) {
        LedgerProfileDialog(
            profile = profile.copy(ledgerName = state.ledgerName.ifBlank { profile.ledgerName }),
            onDismiss = { editingProfile = false },
            onSave = { name, avatar ->
                scope.launch {
                    val err = vm.renameCurrentLedger(name)
                    if (err != null) {
                        onToast(err)
                    } else {
                        ProfilePrefs.setAvatar(ctx, avatar)
                        editingProfile = false
                    }
                }
            }
        )
    }
}

@Composable
private fun MenuRow(
    emoji: String,
    iconBg: Color,
    title: String,
    right: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .tapable { onClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        StickerIcon(
            emoji = emoji,
            tint = iconBg,
            size = 27.dp,
            emojiScale = 0.44f,
            corner = 9.dp
        )
        Spacer(Modifier.width(9.dp))
        Text(title, style = TextStyle(fontSize = 12.sp, color = Ink))
        Spacer(Modifier.weight(1f))
        Text(
            right,
            style = TextStyle(
                fontSize = 9.5.sp,
                color = if (right.contains("已开启")) Mint else Ink3
            )
        )
    }
}
