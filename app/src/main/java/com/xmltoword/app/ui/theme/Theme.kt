package com.xmltoword.app.ui.theme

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

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B5EBF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E6FF),
    onPrimaryContainer = Color(0xFF001C47),
    secondary = Color(0xFF475D7A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE7F6),
    onSecondaryContainer = Color(0xFF12233B),
    surface = Color(0xFFF9FBFF),
    background = Color(0xFFF4F7FC)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFAEC8FF),
    onPrimary = Color(0xFF002E6E),
    primaryContainer = Color(0xFF0A4396),
    onPrimaryContainer = Color(0xFFD9E6FF),
    secondary = Color(0xFFB8C7DF),
    onSecondary = Color(0xFF22334C)
)

@Composable
fun XmlToWordTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
