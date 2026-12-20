package com.homedeck.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Amber = Color(0xFFFFB300)
val Cream = Color(0xFFFFF3D6)
val Hive = Color(0xFF140C00)
val Panel = Color(0xFF2A1A00)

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
