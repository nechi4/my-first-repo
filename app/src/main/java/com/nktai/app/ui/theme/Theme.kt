package com.nktai.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val NktPrimary = Color(0xFF5B5FEF)
val NktPrimaryDark = Color(0xFF3E41B8)
val NktSecondary = Color(0xFF00BFA5)
val NktBackground = Color(0xFFFAFAFE)
val NktSurface = Color(0xFFFFFFFF)
val NktError = Color(0xFFD32F2F)

private val LightColors = lightColorScheme(
    primary = NktPrimary,
    onPrimary = Color.White,
    secondary = NktSecondary,
    background = NktBackground,
    surface = NktSurface,
    error = NktError
)

private val DarkColors = darkColorScheme(
    primary = NktPrimary,
    onPrimary = Color.White,
    secondary = NktSecondary,
    background = Color(0xFF121218),
    surface = Color(0xFF1B1B24),
    error = Color(0xFFEF9A9A)
)

@Composable
fun NktAiTheme(
    useDarkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (useDarkTheme) DarkColors else LightColors,
        typography = NktTypography,
        content = content
    )
}
