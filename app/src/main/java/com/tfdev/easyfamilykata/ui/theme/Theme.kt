package com.tfdev.easyfamilykata.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF4a9bb5), // DarkTeal80
    secondary = Color(0xFF7dd3a0), // GreyTurquoise80
    tertiary = Color(0xFF6bb3c7), // LightTeal80
    background = Color(0xFF121212),
    surface = Color(0xFF1E1E1E),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color(0xFFF8F9FA), // WarmWhite
    onSurface = Color(0xFFF8F9FA) // WarmWhite
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF004e7a), // DarkTeal40
    secondary = Color(0xFF5eb090), // GreyTurquoise40
    tertiary = Color(0xFF4a9bb5), // LightTeal40
    background = Color(0xFFF8F9FA), // WarmWhite
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color(0xFF004e7a), // DarkTeal
    onSurface = Color(0xFF004e7a) // DarkTeal
)

@Composable
fun FamFinAITheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}