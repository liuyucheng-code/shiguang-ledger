package com.shiguang.ledger.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LedgerColors = lightColorScheme(
    primary = Coral,
    onPrimary = CardPaper,
    primaryContainer = CoralBg,
    onPrimaryContainer = CoralDeep,
    secondary = Mint,
    onSecondary = CardPaper,
    secondaryContainer = MintBg,
    onSecondaryContainer = MintDeep,
    tertiary = Butter,
    background = Paper,
    onBackground = Ink,
    surface = CardPaper,
    onSurface = Ink,
    surfaceVariant = PaperDeep,
    onSurfaceVariant = Ink2,
    outline = LineDeep,
    outlineVariant = Line,
    error = CoralDeep,
    onError = CardPaper
)

@Composable
fun LedgerTheme(
    // 手帐风只有浅色一套。深色模式不开——奶油纸底是这个 app 的气质，
    // 强行做深色版会变成另一种产品。要做也是以后单独设计一套「夜灯纸」。
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LedgerColors,
        typography = MaterialTheme.typography,
        content = content
    )
}
