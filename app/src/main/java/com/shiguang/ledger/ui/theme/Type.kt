package com.shiguang.ledger.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.shiguang.ledger.R

/**
 * 手写标题字体。
 *
 * 这里打包了 Ma Shan Zheng（马善政毛笔楷书，SIL OFL 授权，可商用），
 * 而不是依赖系统字体——安卓各家的系统里基本都没有手写中文字体，
 * 靠 FontFamily("cursive") 会回落到黑体，手帐感就没了。
 */
val HandFont = FontFamily(Font(R.font.ma_shan_zheng, FontWeight.Normal))

/**
 * 字号按原型的 320px 画布等比放大到 360dp 屏（约 1.12 倍），
 * 不照抄 px，否则在真机上偏小。
 */
object LType {

    /** 首页手写大标题「我的账本」 */
    val HandDisplay = TextStyle(
        fontFamily = HandFont,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = 1.sp,
        color = Ink
    )

    /** 二级页手写标题「记一笔」「账单」 */
    val HandPage = TextStyle(
        fontFamily = HandFont,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = 1.sp,
        color = Ink
    )

    /** 手写区块标题「最近支出」「分类排行」 */
    val HandSection = TextStyle(
        fontFamily = HandFont,
        fontSize = 17.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.5.sp,
        color = Ink
    )

    /** 首页那个大金额 */
    val Hero = TextStyle(
        fontSize = 40.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-1.5).sp,
        color = CoralDeep
    )

    /** 分类排行 / 汇总条里的数字 */
    val Amount = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        color = Ink
    )

    /** 列表主标题 */
    val Title = TextStyle(
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.SemiBold,
        color = Ink
    )

    /** 正文 */
    val Body = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = Ink
    )

    /** 次要说明 */
    val Caption = TextStyle(
        fontSize = 11.sp,
        lineHeight = 16.sp,
        color = Ink2
    )

    /** 列表副标题、时间、账户 */
    val Meta = TextStyle(
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        color = Ink3
    )

    /** 最小的注脚 / 标签 */
    val Tiny = TextStyle(
        fontSize = 9.5.sp,
        lineHeight = 12.sp,
        color = Ink3
    )
}
