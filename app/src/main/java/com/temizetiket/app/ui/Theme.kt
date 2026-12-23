package com.temizetiket.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.temizetiket.app.engine.Verdict

object Palette {
    val Paper = Color(0xFFEEF0E6)
    val Paper2 = Color(0xFFE3E6D6)
    val Ink = Color(0xFF1C1F1B)
    val InkSoft = Color(0xFF54574B)
    val Line = Color(0xFFC7C9B6)
    val Brand = Color(0xFF1F4B3B)
    val Mustard = Color(0xFFB8862E)
    val Safe = Color(0xFF2E7D46)
    val Caution = Color(0xFFAD7A22)
    val Risky = Color(0xFFA6362B)
    val Unknown = Color(0xFF74766B)

    fun of(v: Verdict) = when (v) {
        Verdict.SAFE -> Safe; Verdict.CAUTION -> Caution; Verdict.RISKY -> Risky; Verdict.UNKNOWN -> Unknown
    }
}

@Composable
fun TemizEtiketTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Palette.Brand, onPrimary = Palette.Paper,
            background = Palette.Paper, onBackground = Palette.Ink,
            surface = Color.White, onSurface = Palette.Ink,
            secondary = Palette.Mustard, error = Palette.Risky,
        ),
        content = content,
    )
}
