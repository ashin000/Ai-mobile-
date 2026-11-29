package dev.aura.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Ice = Color(0xFF94E1EE)
val Muted = Color(0xFFABC0C6)
private val palette = darkColorScheme(primary = Ice, background = Color.Black,
    surface = Color(0xFF0C1215), onSurface = Color(0xFFE5F1F4), onSurfaceVariant = Muted)
@Composable
fun AuraTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = palette, content = content)
