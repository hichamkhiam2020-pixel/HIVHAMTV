package com.hichamkm.hichamtv.ui

import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

val RedDark = Color(0xFF6A040F)
val Red = Color(0xFFD00000)
val RedBright = Color(0xFFFF4D4D)

val RedGradient = Brush.horizontalGradient(listOf(RedDark, Red, RedBright))

private val colors = darkColorScheme(
    primary = Red,
    onPrimary = Color.White,
    primaryContainer = RedDark,
    onPrimaryContainer = Color.White,
    secondaryContainer = RedDark,
    onSecondaryContainer = Color.White,
    background = Color(0xFF120809),
    onBackground = Color(0xFFF7EDED),
    surface = Color(0xFF1C0E10),
    onSurface = Color(0xFFF7EDED),
    surfaceVariant = Color(0xFF2A1518),
    onSurfaceVariant = Color(0xFFD8C2C4),
)

@Composable
fun HichamTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = colors,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(24.dp),
        ),
        content = content,
    )
}

/** A clear focus ring so that the app can be driven with a TV remote. */
fun Modifier.tvFocus(shape: Shape = RoundedCornerShape(50)): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { focused = it.hasFocus }
        .scale(if (focused) 1.05f else 1f)
        .border(2.dp, if (focused) Color.White else Color.Transparent, shape)
}
