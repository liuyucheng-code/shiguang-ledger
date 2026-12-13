package com.shiguang.ledger.ui.page.mine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.shiguang.ledger.data.prefs.ProfilePrefs
import com.shiguang.ledger.ui.component.tapable
import com.shiguang.ledger.ui.theme.Coral
import com.shiguang.ledger.ui.theme.CoralDeep
import com.shiguang.ledger.ui.theme.HandFont
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink2
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.PaperDeep
import com.shiguang.ledger.ui.theme.PinkBg

/**
 * 改账本名和头像。头像用表情池，点一下即时预览，保存才落盘。
 */
@Composable
fun LedgerProfileDialog(
    profile: ProfilePrefs.Profile,
    onDismiss: () -> Unit,
    onSave: (name: String, avatar: String) -> Unit
) {
    var name by remember { mutableStateOf(profile.ledgerName) }
    var avatar by remember { mutableStateOf(profile.avatar) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFFFFFDF8))
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("账本资料", style = TextStyle(fontFamily = HandFont, fontSize = 17.sp, color = Ink))
                Spacer(Modifier.width(6.dp))
                Text("✎", style = TextStyle(fontSize = 11.sp, color = Coral))
                Spacer(Modifier.weight(1f))
                Text(
                    "✕",
                    style = TextStyle(fontSize = 13.sp, color = Ink3),
                    modifier = Modifier.padding(4.dp).tapable { onDismiss() }
                )
            }

            Spacer(Modifier.height(12.dp))

            Text("挑个头像", style = TextStyle(fontSize = 10.5.sp, color = Ink2))
            Spacer(Modifier.height(7.dp))
            ProfilePrefs.AVATARS.chunked(6).forEachIndexed { rowIndex, rowAvatars ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    rowAvatars.forEach { a ->
                        val on = a == avatar
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .background(if (on) PinkBg else PaperDeep)
                                .border(
                                    width = if (on) 2.dp else 0.dp,
                                    color = if (on) Coral else Color.Transparent,
                                    shape = CircleShape
                                )
                                .tapable { avatar = a },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(a, fontSize = 19.sp)
                        }
                    }
                    // 最后一行不满 6 个时补占位，保证圆圈一样大
                    repeat(6 - rowAvatars.size) { Spacer(Modifier.weight(1f)) }
                }
                if (rowIndex != ProfilePrefs.AVATARS.chunked(6).lastIndex) {
                    Spacer(Modifier.height(7.dp))
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("账本名称", style = TextStyle(fontSize = 10.5.sp, color = Ink2))
                Spacer(Modifier.weight(1f))
                Text("${name.length}/14", style = TextStyle(fontSize = 8.5.sp, color = Ink3))
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(PaperDeep)
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            ) {
                if (name.isBlank()) {
                    Text("给账本起个名字", style = TextStyle(fontSize = 13.sp, color = Ink3))
                }
                BasicTextField(
                    value = name,
                    onValueChange = { name = it.take(14) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 13.sp, color = Ink, fontWeight = FontWeight.Medium),
                    cursorBrush = SolidColor(CoralDeep),
                    modifier = Modifier.fillMaxWidth()
                )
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
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (name.isBlank()) PinkBg else Coral)
                        .tapable(enabled = name.isNotBlank()) { onSave(name.trim(), avatar) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "保存",
                        style = TextStyle(
                            fontSize = 12.sp,
                            color = if (name.isBlank()) Ink3 else Color.White,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    )
                }
            }
        }
    }
}
