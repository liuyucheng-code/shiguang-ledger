package com.shiguang.ledger.ui.component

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shiguang.ledger.ui.theme.Coral
import com.shiguang.ledger.ui.theme.HandFont
import com.shiguang.ledger.ui.theme.Ink
import com.shiguang.ledger.ui.theme.Ink2
import com.shiguang.ledger.ui.theme.Ink3
import com.shiguang.ledger.ui.theme.PaperDeep
import com.shiguang.ledger.ui.theme.PinkBg

/**
 * 图标池：全部用系统表情，不打包图片，跨机型渲染一致。
 * 分组只是给人找起来方便，选哪组都行。
 */
object EmojiPool {

    data class Group(val label: String, val emojis: List<String>)

    val groups: List<Group> = listOf(
        Group(
            "吃吃喝喝",
            listOf(
                "🍜", "🍚", "🍞", "🍔", "🍕", "🍣", "🥗", "🍎",
                "🍇", "🍉", "🍿", "🍪", "🍰", "☕", "🍵", "🥤",
                "🍺", "🍷", "🛵", "🥬", "🍳", "🧁"
            )
        ),
        Group(
            "出行",
            listOf(
                "🚇", "🚌", "🚕", "🚗", "🚲", "🛴", "✈️", "🚄",
                "⛽", "🅿️", "🗺️", "🏨", "🎫", "🚢", "🛣️", "🧭"
            )
        ),
        Group(
            "居家日用",
            listOf(
                "🏠", "🛋️", "🛏️", "🧻", "🧴", "🧹", "🔧", "💡",
                "💧", "🔌", "🖨️", "📮", "📦", "🗑️", "🔑", "🧺",
                "🪴", "🕯️", "🧯", "🪣"
            )
        ),
        Group(
            "穿戴美容",
            listOf(
                "👕", "👗", "👟", "👠", "👜", "💄", "💇", "💍",
                "👓", "🧢", "🧣", "🪮", "💅", "🕶️"
            )
        ),
        Group(
            "娱乐运动",
            listOf(
                "🎮", "🎬", "🎵", "🎤", "🎯", "🎳", "🏀", "⚽",
                "🏃", "🎣", "🎨", "📷", "🎧", "🎲", "🎸", "🏸"
            )
        ),
        Group(
            "学习工作",
            listOf(
                "📚", "✏️", "📝", "🎓", "💼", "🖊️", "📊", "🏢",
                "📎", "🗂️", "🖥️", "📅", "🔬", "🧑‍🏫"
            )
        ),
        Group(
            "健康",
            listOf(
                "💊", "🏥", "🦷", "🧘", "💉", "🩺", "🏋️", "🛌",
                "🧴", "🫀"
            )
        ),
        Group(
            "家庭人情",
            listOf(
                "🎁", "🧧", "💐", "🧸", "🍼", "👶", "🐱", "🐶",
                "🌻", "🌵", "❤️", "🎂", "💌", "🐰"
            )
        ),
        Group(
            "钱与账户",
            listOf(
                "💰", "💳", "🏦", "📈", "💹", "🧾", "🪙", "💵",
                "↩️", "🎰", "🏧", "💎", "📉", "🧮"
            )
        ),
        Group(
            "其他",
            listOf(
                "📦", "❓", "🚨", "🛡️", "🔔", "🏷️", "🍀", "⭐",
                "🔥", "💡", "🌀", "⚡"
            )
        )
    )

    val all: List<String> = groups.flatMap { it.emojis }.distinct()
}

/** 弹层里的一排图标，8 个一行 */
private const val PER_ROW = 8

/**
 * 图标选择弹层。点一下选中，直接回填，不再点确认——和「头像」弹层的手感一致。
 */
@Composable
fun EmojiPickerDialog(
    current: String,
    title: String = "挑个图标",
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFFFFFDF8))
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = TextStyle(fontFamily = HandFont, fontSize = 17.sp, color = Ink))
                Spacer(Modifier.width(8.dp))
                Text(current, fontSize = 16.sp)
                Spacer(Modifier.weight(1f))
                Text(
                    "✕",
                    style = TextStyle(fontSize = 13.sp, color = Ink3),
                    modifier = Modifier.padding(4.dp).tapable { onDismiss() }
                )
            }

            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                EmojiPool.groups.forEach { group ->
                    Text(
                        group.label,
                        style = TextStyle(fontSize = 9.5.sp, color = Ink2, fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(Modifier.height(5.dp))
                    group.emojis.chunked(PER_ROW).forEach { rowEmojis ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            rowEmojis.forEach { emoji ->
                                EmojiCell(
                                    emoji = emoji,
                                    selected = emoji == current,
                                    modifier = Modifier.weight(1f)
                                ) { onPick(emoji) }
                            }
                            repeat(PER_ROW - rowEmojis.size) { Spacer(Modifier.weight(1f)) }
                        }
                        Spacer(Modifier.height(5.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun EmojiCell(
    emoji: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(if (selected) PinkBg else PaperDeep)
            .border(
                width = if (selected) 1.8.dp else 0.dp,
                color = if (selected) Coral else Color.Transparent,
                shape = CircleShape
            )
            .tapable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(emoji, fontSize = 17.sp)
    }
}

/** 弹层里「当前图标」那个可点的圆：点开图标池，右下角一支铅笔暗示可改 */
@Composable
fun EmojiField(
    emoji: String,
    modifier: Modifier = Modifier,
    size: Int = 52,
    onClick: () -> Unit
) {
    Box(modifier = modifier.size((size + 8).dp)) {
        Box(
            modifier = Modifier
                .size(size.dp)
                .clip(CircleShape)
                .background(PinkBg)
                .tapable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Text(emoji, fontSize = (size * 0.44f).sp)
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(17.dp)
                .clip(CircleShape)
                .background(Color(0xFFFBE3DE)),
            contentAlignment = Alignment.Center
        ) {
            Text("✎", fontSize = 8.sp, color = Color(0xFFC09A90))
        }
    }
}
