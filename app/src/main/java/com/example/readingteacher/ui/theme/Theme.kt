package com.example.readingteacher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val KidColorScheme = lightColorScheme(
    primary = KidColors.Purple,
    onPrimary = Color.White,
    secondary = KidColors.Pink,
    onSecondary = Color.White,
    tertiary = KidColors.Blue,
    onTertiary = Color.White,
    background = KidColors.Cream,
    onBackground = KidColors.Ink,
    surface = Color.White,
    onSurface = KidColors.Ink,
)

/** Always bright and colorful: no dark theme and no dynamic (wallpaper) colors. */
@Composable
fun ReadingTeacherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KidColorScheme,
        typography = Typography,
        content = content,
    )
}
