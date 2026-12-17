package com.homepantry.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Cream = Color(0xFFFBF6EE)
val Ink = Color(0xFF1F2A24)
val Muted = Color(0xFF5B675F)
val Green = Color(0xFF2F6B4F)
val GreenTint = Color(0xFFE3EEE6)
val GreenTintText = Color(0xFF1F5A3F)
val Amber = Color(0xFFFBE9C6)
val AmberText = Color(0xFF7A4A00)
val AmberRow = Color(0xFFFFF8E8)
val AmberRing = Color(0xFFB26B00)
val Border = Color(0xFFE6DDCF)
val DashBorder = Color(0xFFC9BDA8)
val Ring = Color(0xFF6F7C75)

@Composable
fun HomePantryTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Green,
            onPrimary = Color.White,
            background = Cream,
            onBackground = Ink,
            surface = Color.White,
            onSurface = Ink,
            onSurfaceVariant = Muted,
            outline = Color(0xFF9A9486),
            outlineVariant = Border,
            secondaryContainer = GreenTint,
            onSecondaryContainer = Green,
        ),
        content = content,
    )
}
