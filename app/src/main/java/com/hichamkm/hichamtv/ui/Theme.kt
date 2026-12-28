package com.hichamkm.hichamtv.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val Red = Color(0xFFE50914)
val Card = Color(0xFF1A1A1F)
val RedGradient = Brush.linearGradient(listOf(Color(0xFFFF2B2B), Color(0xFF9D0008), Color(0xFF3A0004)))

@Composable
fun HichamTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Red, onPrimary = Color.White, secondaryContainer = Color(0xFF5C0A10),
        background = Color(0xFF0B0B0D), surface = Color(0xFF0B0B0D), surfaceVariant = Card,
        surfaceContainer = Color(0xFF121215)
    ),
    content = content
)
