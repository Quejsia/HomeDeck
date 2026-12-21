package com.homedeck.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

object Palette {
    var accent by mutableStateOf(Color(0xFFFFB300))
}

val ThemeNames = listOf("Amber", "Ocean", "Rose", "Mint", "Violet")
val ThemeColors = listOf(
    Color(0xFFFFB300),
    Color(0xFF29B6F6),
    Color(0xFFF06292),
    Color(0xFF26D9A0),
    Color(0xFFB388FF),
)

val Amber: Color get() = Palette.accent
val Cream = Color(0xFFFFF3D6)
val Hive = Color(0xFF140C00)
val Panel = Color(0xFF221D18)

@Composable
fun HomeDeckTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Amber,
            onPrimary = Hive,
            surface = Panel,
            onSurface = Cream,
        ),
        content = content,
    )
}
