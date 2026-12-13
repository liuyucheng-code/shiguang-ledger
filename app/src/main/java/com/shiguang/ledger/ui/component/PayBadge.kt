package com.shiguang.ledger.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiguang.ledger.R
import com.shiguang.ledger.ui.theme.PaperDeep

/**
 * 支付方式的图标。
 *
 * 微信 / 支付宝用各自的品牌 logo（矢量图，按品牌色着色），其余（银行卡、现金、自定义账户）
 * 继续用 emoji —— 那两个 emoji（💚💙）之前认不出来是什么，换成真实 logo 之后一眼就能看懂。
 */
private enum class Brand { WECHAT, ALIPAY }

private fun brandOf(name: String?): Brand? {
    val n = name?.trim() ?: return null
    return when {
        n.contains("微信") || n.contains("WeChat", ignoreCase = true) -> Brand.WECHAT
        n.contains("支付宝") || n.contains("Alipay", ignoreCase = true) -> Brand.ALIPAY
        else -> null
    }
}

private val WECHAT_GREEN = Color(0xFF07C160)
private val WECHAT_BG = Color(0xFFE6F8EC)
private val ALIPAY_BLUE = Color(0xFF1677FF)
private val ALIPAY_BG = Color(0xFFE8F1FF)

/**
 * 品牌角标。[size] 是外框边长，[tile] 为 true 时带浅色底块（列表里用），
 * 为 false 时只有图标本身（和文字同一行时用）。
 */
@Composable
fun PayBadge(
    name: String?,
    emoji: String? = null,
    size: Dp = 22.dp,
    tile: Boolean = true
) {
    val brand = brandOf(name)
    val shape = if (tile) RoundedCornerShape(size * 0.3f) else CircleShape
    val bg = when (brand) {
        Brand.WECHAT -> WECHAT_BG
        Brand.ALIPAY -> ALIPAY_BG
        null -> if (tile) PaperDeep else Color.Transparent
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        when (brand) {
            Brand.WECHAT -> Image(
                painter = painterResource(R.drawable.ic_brand_wechat),
                contentDescription = "微信",
                colorFilter = ColorFilter.tint(WECHAT_GREEN),
                modifier = Modifier.size(size * 0.74f)
            )
            Brand.ALIPAY -> Image(
                painter = painterResource(R.drawable.ic_brand_alipay),
                contentDescription = "支付宝",
                colorFilter = ColorFilter.tint(ALIPAY_BLUE),
                modifier = Modifier.size(size * 0.82f)
            )
            null -> Text(
                emoji ?: "💳",
                style = TextStyle(fontSize = (size.value * 0.55f).sp)
            )
        }
    }
}
