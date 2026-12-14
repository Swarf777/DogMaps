package com.dogwalkmap.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Green = Color(0xFF2E7D5B)
private val Amber = Color(0xFFE0A030)

@Composable
fun DogWalkTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme())
        darkColorScheme(primary = Color(0xFF7BD3A8), secondary = Amber)
    else
        lightColorScheme(primary = Green, secondary = Amber)
    MaterialTheme(colorScheme = scheme, content = content)
}
