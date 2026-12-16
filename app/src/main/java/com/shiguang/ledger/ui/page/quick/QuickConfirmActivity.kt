package com.shiguang.ledger.ui.page.quick

import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiguang.ledger.LedgerApp
import com.shiguang.ledger.data.ATime
import com.shiguang.ledger.data.Money
import com.shiguang.ledger.data.RecordSource
import com.shiguang.ledger.data.RecordType
import com.shiguang.ledger.data.repo.LedgerRepository
import com.shiguang.ledger.service.QuickBus
import com.shiguang.ledger.ui.component.CoralButton
import com.shiguang.ledger.ui.component.DashedLine
import com.shiguang.ledger.ui.component.PayBadge
import com.shiguang.ledger.ui.component.pickDateTime
import com.shiguang.ledger.ui.component.tapable
import com.shiguang.ledger.ui.theme.ButterBg
import com.shiguang.ledger.ui.theme.CardPaper
import com.shiguang.ledger.ui.theme.CoralDeep
import com.shiguang.ledger.ui.theme.HandFont
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink2
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.LineDeep
import com.shiguang.ledger.ui.theme.Mint
import com.shiguang.ledger.ui.theme.Paper
import com.shiguang.ledger.ui.theme.PaperDeep
import com.shiguang.ledger.ui.theme.PinkBg
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 一键记账的确认卡。浮在付款页上面，能改任何一项，点保存才真正入账。
 */
class QuickConfirmActivity : ComponentActivity() {

    override fun onDestroy() {
        // 卡片关掉了，把悬浮球放回去
        QuickBus.showBall?.invoke()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_AMOUNT = "amount"
        const val EXTRA_MERCHANT = "merchant"
        const val EXTRA_NOTE = "note"
        const val EXTRA_PAY = "pay"
        const val EXTRA_TIME = "time"
        const val EXTRA_SOURCE = "source"
        const val EXTRA_CATEGORY = "category"
        const val EXTRA_TYPE = "type"
        const val EXTRA_CONF = "conf"
        const val EXTRA_USED_OCR = "used_ocr"
        const val EXTRA_AI_MODE = "ai_mode"
        const val EXTRA_FAIL = "fail"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))

        val repo = (application as LedgerApp).repo
        val amount = intent.getLongExtra(EXTRA_AMOUNT, -1L)
        val merchant = intent.getStringExtra(EXTRA_MERCHANT)
        val note = intent.getStringExtra(EXTRA_NOTE)
        val pay = intent.getStringExtra(EXTRA_PAY)
        val time = intent.getLongExtra(EXTRA_TIME, System.currentTimeMillis())
        val source = intent.getStringExtra(EXTRA_SOURCE)
        val suggest = intent.getStringExtra(EXTRA_CATEGORY)
        val type = intent.getIntExtra(EXTRA_TYPE, RecordType.EXPENSE)
        val conf = intent.getIntExtra(EXTRA_CONF, 0)
        val usedOcr = intent.getBooleanExtra(EXTRA_USED_OCR, false)
        val aiMode = intent.getIntExtra(EXTRA_AI_MODE, 0)
        val fail = intent.getStringExtra(EXTRA_FAIL)

        setContent {
            com.shiguang.ledger.ui.theme.AppFontScale {
            ConfirmScreen(
                repo = repo,
                initAmount = amount,
                initMerchant = merchant,
                initNote = note,
                initPay = pay,
                timeMillis = time,
                source = source,
                suggest = suggest,
                initType = type,
                conf = conf,
                usedOcr = usedOcr,
                aiMode = aiMode,
                fail = fail,
                onClose = { finish() }
            )
            }
        }
    }
}

@Composable
private fun ConfirmScreen(
    repo: LedgerRepository,
    initAmount: Long,
    initMerchant: String?,
    initNote: String?,
    initPay: String?,
    timeMillis: Long,
    source: String?,
    suggest: String?,
    initType: Int,
    conf: Int,
    usedOcr: Boolean,
    aiMode: Int,
    fail: String?,
    onClose: () -> Unit
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    var amountText by remember { mutableStateOf(if (initAmount > 0) fmtCents(initAmount) else "") }
    var merchant by remember { mutableStateOf(initMerchant ?: "") }
    var note by remember { mutableStateOf(initNote ?: "") }
    var type by remember { mutableStateOf(initType) }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var accountId by remember { mutableStateOf<Long?>(null) }
    var occurredAt by remember { mutableStateOf(timeMillis) }
    var picking by remember { mutableStateOf(false) }
    var payPicking by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    // 顶部把手可下拉关闭：跟手位移，超过一半就关掉
    val offsetAnim = remember { Animatable(0f) }
    val dismissPx = with(LocalDensity.current) { 130.dp.toPx() }

    val cats by remember(type) { repo.observeCategories(type) }.collectAsState(initial = emptyList())
    val accounts by remember { repo.observeAccounts() }.collectAsState(initial = emptyList())

    // 认不出分类时落到「其他」，而不是列表第一个——默认「餐饮」会让人以为识别错了却看不出来
    fun defaultCatId(): Long? =
        cats.firstOrNull { it.name == suggest }?.id
            ?: cats.firstOrNull { it.name == "其他" }?.id
            ?: cats.firstOrNull()?.id

    LaunchedEffect(cats, suggest) {
        if (categoryId == null && cats.isNotEmpty()) {
            categoryId = defaultCatId()
        }
    }
    LaunchedEffect(type) {
        // 收支切换后原分类不适用，重新给一个默认
        if (cats.isNotEmpty() && cats.none { it.id == categoryId }) {
            categoryId = defaultCatId()
        }
    }

    // 支付方式：模型给的是「微信 / 支付宝 / 银行卡」这类名字，映射到已有的账户上；
    // 对不上（比如用户自己加了「招商信用卡」）就退回第一个账户
    LaunchedEffect(accounts, initPay) {
        if (accountId == null && accounts.isNotEmpty()) {
            val p = initPay?.trim().orEmpty()
            accountId = accounts.firstOrNull { p.isNotBlank() && (it.name == p || p.contains(it.name)) }?.id
                ?: accounts.first().id
        }
    }

    val selectedCat = cats.firstOrNull { it.id == categoryId }
    val selectedAcc = accounts.firstOrNull { it.id == accountId }
    val canSave = Money.parseInput(amountText) != null && categoryId != null

    fun save() {
        val cents = Money.parseInput(amountText) ?: return
        if (saving) return
        saving = true
        scope.launch {
            runCatching {
                val accId = accountId ?: accounts.firstOrNull()?.id ?: repo.defaultAccountId()
                val catId = categoryId ?: repo.defaultCategoryId(type)
                val m = merchant.trim()
                val n = note.trim()
                repo.addRecord(
                    amountCents = cents,
                    type = type,
                    categoryId = catId,
                    accountId = accId,
                    // 备注写「买了什么」；用户没填就退回商户名，账单列表里至少不是空白
                    note = n.ifBlank { m }.ifBlank { "一键记账" },
                    occurredAt = occurredAt,
                    source = RecordSource.AUTO,
                    merchant = m.takeIf { it.isNotBlank() }
                )
            }.onSuccess {
                Toast.makeText(ctx, "已记一笔 ${Money.format(cents)}", Toast.LENGTH_SHORT).show()
                onClose()
            }.onFailure {
                saving = false
                Toast.makeText(ctx, "保存失败：${it.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        // 点空白处关掉
        Box(
            Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color(0x7A3C2C24))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onClose() }
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .offset { IntOffset(0, offsetAnim.value.roundToInt()) }
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(Paper)
                // 吃掉卡片内部的点击，避免穿透到背后的遮罩被误关
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)
        ) {
            // ---- 顶部把手：按住往下拖就能关 ----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .pointerInput(dismissPx) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dy ->
                                scope.launch {
                                    offsetAnim.snapTo(
                                        (offsetAnim.value + dy).coerceIn(0f, dismissPx * 1.6f)
                                    )
                                }
                            },
                            onDragEnd = {
                                if (offsetAnim.value > dismissPx * 0.5f) {
                                    onClose()
                                } else {
                                    scope.launch {
                                        offsetAnim.animateTo(
                                            0f,
                                            spring(stiffness = Spring.StiffnessMediumLow)
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch { offsetAnim.animateTo(0f) }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(width = 34.dp, height = 4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(LineDeep)
                )
            }
            Spacer(Modifier.height(6.dp))

            // ---- 标题 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (fail != null) "手动补一笔" else "识别到一笔${if (type == 1) "收入" else "支出"}",
                    style = TextStyle(fontFamily = HandFont, fontSize = 17.sp, color = Ink)
                )
                Spacer(Modifier.weight(1f))
                if (fail == null && conf > 0) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (conf >= 70) androidx.compose.ui.graphics.Color(0xFFEAF6EF) else ButterBg)
                            .padding(horizontal = 7.dp, vertical = 2.5.dp)
                    ) {
                        Text(
                            "信用 $conf%",
                            style = TextStyle(
                                fontSize = 9.sp,
                                color = if (conf >= 70) Mint else androidx.compose.ui.graphics.Color(0xFFC08E33),
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                // 明确的关闭入口：下拉把手以外，卡在屏幕下半截时这个最顺手
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(PaperDeep)
                        .tapable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("✕", style = TextStyle(fontSize = 11.sp, color = Ink2))
                }
            }

            if (fail != null) {
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ButterBg)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        "🤔 $fail\n时间我先记成现在，补个金额就能存。",
                        style = TextStyle(fontSize = 10.sp, lineHeight = 16.sp, color = androidx.compose.ui.graphics.Color(0xFF9A7B4E))
                    )
                }
            }

            // ---- 金额 ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text("¥", style = TextStyle(fontSize = 15.sp, color = CoralDeep, fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.width(3.dp))
                Box {
                    if (amountText.isEmpty()) {
                        Text(
                            "0.00",
                            style = TextStyle(fontSize = 30.sp, color = Ink3, fontWeight = FontWeight.Bold)
                        )
                    }
                    BasicTextField(
                        value = amountText,
                        onValueChange = { v ->
                            amountText = v.filter { it.isDigit() || it == '.' }.take(10)
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoralDeep,
                            letterSpacing = (-0.8).sp
                        ),
                        cursorBrush = SolidColor(CoralDeep),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.width(150.dp)
                    )
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.6.dp)
                    .background(androidx.compose.ui.graphics.Color(0xFFF1E1CC))
            )

            // ---- 类型 ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SegmentChip("支出", type == RecordType.EXPENSE) { type = RecordType.EXPENSE; categoryId = null }
                SegmentChip("收入", type == RecordType.INCOME) { type = RecordType.INCOME; categoryId = null }
                Spacer(Modifier.weight(1f))
                Text(
                    "点哪里都能改",
                    style = TextStyle(fontSize = 9.sp, color = Ink3),
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }

            if (payPicking) {
                // ---- 支付方式选择 ----
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("这笔是怎么付的", style = TextStyle(fontSize = 11.sp, color = Ink2))
                    Spacer(Modifier.weight(1f))
                    Text(
                        "收起",
                        style = TextStyle(fontSize = 10.sp, color = CoralDeep),
                        modifier = Modifier.tapable { payPicking = false }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Column(Modifier.fillMaxWidth()) {
                    accounts.forEach { acc ->
                        val on = acc.id == accountId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (on) PinkBg else androidx.compose.ui.graphics.Color.Transparent)
                                .tapable { accountId = acc.id; payPicking = false }
                                .padding(horizontal = 8.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PayBadge(name = acc.name, emoji = acc.emoji, size = 22.dp)
                            Spacer(Modifier.width(9.dp))
                            Text(
                                acc.name,
                                style = TextStyle(
                                    fontSize = 11.5.sp,
                                    color = if (on) CoralDeep else Ink,
                                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal
                                )
                            )
                            Spacer(Modifier.weight(1f))
                            if (on) Text("✓", style = TextStyle(fontSize = 11.sp, color = CoralDeep))
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            } else if (picking) {
                // ---- 分类选择 ----
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("选个分类", style = TextStyle(fontSize = 11.sp, color = Ink2))
                    Spacer(Modifier.weight(1f))
                    Text(
                        "收起",
                        style = TextStyle(fontSize = 10.sp, color = CoralDeep),
                        modifier = Modifier.tapable { picking = false }
                    )
                }
                Spacer(Modifier.height(6.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(cats) { c ->
                        val on = c.id == categoryId
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (on) PinkBg else androidx.compose.ui.graphics.Color.Transparent)
                                .tapable { categoryId = c.id; picking = false }
                                .padding(vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(PaperDeep),
                                contentAlignment = Alignment.Center
                            ) { Text(c.emoji, fontSize = 16.sp) }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                c.name,
                                style = TextStyle(
                                    fontSize = 9.sp,
                                    color = if (on) CoralDeep else Ink2,
                                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal
                                )
                            )
                        }
                    }
                }
            } else {
                // ---- 商户 / 备注 / 分类 / 支付方式 / 时间 ----
                FormRow("商户") {
                    BasicTextField(
                        value = merchant,
                        onValueChange = { merchant = it.take(30) },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 11.5.sp, color = Ink, fontWeight = FontWeight.Medium),
                        cursorBrush = SolidColor(CoralDeep),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (merchant.isBlank()) {
                        Text("点这里填商户名", style = TextStyle(fontSize = 11.5.sp, color = Ink3))
                    }
                }
                DashedLine()

                // 备注是「买了什么」，和商户分开。模型一般会从商品标题里读出来
                FormRow("备注") {
                    BasicTextField(
                        value = note,
                        onValueChange = { note = it.take(40) },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 11.5.sp, color = Ink),
                        cursorBrush = SolidColor(CoralDeep),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (note.isBlank()) {
                        Text("商品名称或消费内容", style = TextStyle(fontSize = 11.5.sp, color = Ink3))
                    }
                }
                DashedLine()

                FormRow("分类") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tapable { picking = true },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selectedCat != null) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(PinkBg)
                                    .padding(horizontal = 7.dp, vertical = 2.5.dp)
                            ) {
                                Text(
                                    "${selectedCat.emoji} ${selectedCat.name}",
                                    style = TextStyle(fontSize = 10.sp, color = CoralDeep, fontWeight = FontWeight.SemiBold)
                                )
                            }
                        } else {
                            Text("选一个", style = TextStyle(fontSize = 11.5.sp, color = Ink3))
                        }
                        Spacer(Modifier.weight(1f))
                        Text("⌄", style = TextStyle(fontSize = 12.sp, color = Ink3))
                    }
                }
                DashedLine()

                FormRow("支付方式") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tapable { payPicking = true },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selectedAcc != null) {
                            PayBadge(name = selectedAcc.name, emoji = selectedAcc.emoji, size = 18.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                selectedAcc.name,
                                style = TextStyle(fontSize = 11.5.sp, color = Ink, fontWeight = FontWeight.Medium)
                            )
                        } else {
                            Text("选一个", style = TextStyle(fontSize = 11.5.sp, color = Ink3))
                        }
                        Spacer(Modifier.weight(1f))
                        Text("⌄", style = TextStyle(fontSize = 12.sp, color = Ink3))
                    }
                }
                DashedLine()

                FormRow("时间") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tapable { pickDateTime(ctx, occurredAt) { occurredAt = it } },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${ATime.formatDay(occurredAt)} ${ATime.formatTime(occurredAt)}",
                            style = TextStyle(fontSize = 11.5.sp, color = Ink, fontWeight = FontWeight.Medium)
                        )
                        Spacer(Modifier.weight(1f))
                        Text("改", style = TextStyle(fontSize = 10.sp, color = CoralDeep))
                    }
                }
            }

            // ---- 来源说明 ----
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(4.dp).clip(CircleShape).background(Mint))
                Spacer(Modifier.width(5.dp))
                Text(
                    buildString {
                        append("来源：")
                        append(source ?: "当前屏幕")
                        append(
                            when {
                                aiMode == 2 -> " · 截图已上传模型识别"
                                aiMode == 1 -> " · 页面文字交给模型识别"
                                usedOcr -> " · 截图本地识别"
                                else -> " · 页面文字"
                            }
                        )
                        if (fail == null && aiMode != 2) append(" · 截图未保存")
                    },
                    style = TextStyle(fontSize = 8.5.sp, color = Ink3)
                )
            }

            // ---- 按钮 ----
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(84.dp)
                        .height(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(PaperDeep)
                        .tapable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("丢弃", style = TextStyle(fontSize = 11.sp, color = Ink2))
                }
                Spacer(Modifier.width(8.dp))
                CoralButton(
                    text = if (fail != null) "填好保存" else "保存这一笔",
                    modifier = Modifier.weight(1f),
                    height = 42.dp,
                    corner = 14.dp,
                    enabled = canSave && !saving
                ) { save() }
            }
        }
    }
}

/** 分 -> "32.00"，纯整数运算，不碰浮点 */
private fun fmtCents(c: Long): String {
    val yuan = c / 100
    val fen = c % 100
    return "$yuan.${fen.toString().padStart(2, '0')}"
}

@Composable
private fun SegmentChip(text: String, selected: Boolean, onClick: () -> Unit) {    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) CardPaper else androidx.compose.ui.graphics.Color.Transparent)
            .border(
                1.dp,
                if (selected) LineDeep else androidx.compose.ui.graphics.Color.Transparent,
                RoundedCornerShape(9.dp)
            )
            .tapable { onClick() }
            .padding(horizontal = 13.dp, vertical = 5.dp)
    ) {
        Text(
            text,
            style = TextStyle(
                fontSize = 11.sp,
                color = if (selected) CoralDeep else Ink2,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        )
    }
}

@Composable
private fun FormRow(label: String, content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 46dp 是为了容得下「支付方式」四个字：38dp 会折成两行，把整行撑高
        Text(
            label,
            style = TextStyle(fontSize = 10.5.sp, color = Ink2),
            maxLines = 1,
            modifier = Modifier.width(46.dp)
        )
        Box(Modifier.weight(1f)) { content() }
    }
}
