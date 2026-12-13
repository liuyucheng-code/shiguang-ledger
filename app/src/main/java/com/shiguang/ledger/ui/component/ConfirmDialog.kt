package com.shiguang.ledger.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.shiguang.ledger.ui.theme.CardPaper
import com.shiguang.ledger.ui.theme.Coral
import com.shiguang.ledger.ui.theme.CoralDeep
import com.shiguang.ledger.ui.theme.HandFont
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink2
import com.shiguang.ledger.ui.theme.PaperDeep
import com.shiguang.ledger.ui.theme.PinkBg

/**
 * 二次确认弹层。删除账户 / 分类、导入覆盖这类不可逆的动作用它，
 * 和系统 AlertDialog 的观感差太远，自己画一个。
 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "确定",
    cancelText: String = "取消",
    danger: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(CardPaper)
                .padding(16.dp)
        ) {
            Text(title, style = TextStyle(fontFamily = HandFont, fontSize = 17.sp, color = Ink))
            Spacer(Modifier.height(8.dp))
            Text(
                message,
                style = TextStyle(fontSize = 11.5.sp, lineHeight = 18.sp, color = Ink2)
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
                    Text(cancelText, style = TextStyle(fontSize = 12.sp, color = Ink2))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (danger) Coral else Coral.copy(alpha = 0.85f))
                        .tapable { onConfirm() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        confirmText,
                        style = TextStyle(
                            fontSize = 12.sp,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    )
                }
            }
        }
    }
}

/** 统一的输入框底：圆角 10、奶白、内边距 10×9 */
@Composable
fun FieldBox(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(PaperDeep)
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        content()
    }
}

/** 弹层里的小标题（字段名） */
@Composable
fun FieldLabel(text: String, trailing: String? = null) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = TextStyle(fontSize = 10.5.sp, color = Ink2))
        Spacer(Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = TextStyle(fontSize = 8.5.sp, color = com.shiguang.ledger.ui.theme.Ink3))
        }
    }
}

/** 列表 / 网格下方的一行小注 */
@Composable
fun GridHint(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = TextStyle(fontSize = 9.5.sp, color = com.shiguang.ledger.ui.theme.Ink3),
        modifier = modifier.fillMaxWidth(),
        textAlign = TextAlign.Center
    )
}

/** 分段小胶囊（支出/收入、账户类型） */
@Composable
fun TinySegment(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    corner: Int = 9,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(corner.dp))
            .background(if (selected) PinkBg else Color.Transparent)
            .tapable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = TextStyle(
                fontSize = 11.sp,
                color = if (selected) CoralDeep else Ink2,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            ),
            maxLines = 1
        )
    }
}
