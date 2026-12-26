package com.personal.dailycheck.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.personal.dailycheck.data.ThemeMode

val AccentPresets = listOf(
    "Indigo" to 0xFF6366F1L,
    "Emerald" to 0xFF10B981L,
    "Sky" to 0xFF0EA5E9L,
    "Violet" to 0xFF8B5CF6L,
    "Rose" to 0xFFF43F5EL,
    "Amber" to 0xFFF59E0BL,
    "Teal" to 0xFF14B8A6L,
    "Orange" to 0xFFF97316L
)

@Composable
fun DailyCheckTheme(
    themeMode: ThemeMode,
    accentHex: Long,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val accent = Color(accentHex)

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.22f),
            onPrimaryContainer = Color.White,
            secondary = Color(0xFF10B981),
            background = Color(0xFF0B0F19),
            surface = Color(0xFF131927),
            surfaceVariant = Color(0xFF1E2638),
            onBackground = Color(0xFFF8FAFC),
            onSurface = Color(0xFFF1F5F9),
            onSurfaceVariant = Color(0xFF94A3B8)
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.14f),
            onPrimaryContainer = Color(0xFF0F172A),
            secondary = Color(0xFF059669),
            background = Color(0xFFF8FAFC),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFF1F5F9),
            onBackground = Color(0xFF0F172A),
            onSurface = Color(0xFF0F172A),
            onSurfaceVariant = Color(0xFF475569)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
