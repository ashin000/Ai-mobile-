package dev.aura.animation

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import dev.aura.state.CoreMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class RingColor(val tint: Color) { Ice(Color(0xFF84DFEE)), Violet(Color(0xFFBF94FF)), Amber(Color(0xFFFFCB80)) }
data class Ring(val color: RingColor = RingColor.Ice, val scale: Float = 1f, val speed: Float = 1f)
val LocalRing = androidx.compose.runtime.staticCompositionLocalOf { Ring() }

@Composable
fun AuraCore(mode: CoreMode, animate: Boolean, modifier: Modifier = Modifier) {
    val ring = LocalRing.current
    val cycle: State<Float>? = if (animate) {
        val duration = when (mode) {
            CoreMode.Processing -> 2500
            CoreMode.Listening -> 4800
            CoreMode.Speaking -> 3200
            else -> 9600
        }
        rememberInfiniteTransition(label = "core").animateFloat(
            0f, 1f, infiniteRepeatable(tween((duration / ring.speed).toInt(), easing = LinearEasing)), label = "orbit"
        )
    } else null
    val tint = if (mode == CoreMode.Error) Color(0xFFFF987C) else ring.color.tint
    Canvas(modifier.size(144.dp)) {
        val t = cycle?.value ?: 0f
        val angle = 2 * PI * t
        val amplitude = when (mode) {
            CoreMode.Listening -> .095f
            CoreMode.Speaking -> .07f
            else -> .024f
        }
        val breath = sin(angle * if (mode == CoreMode.Speaking) 4 else 2).toFloat()
        val r = size.minDimension * ring.scale * .29f * (1 + amplitude * breath)
        drawCircle(Brush.radialGradient(listOf(tint.copy(.14f), tint.copy(.06f), Color.Transparent), center, r * 1.7f), r * 1.7f)
        drawCircle(tint.copy(.22f), r * 1.11f, style = Stroke(.65.dp.toPx()))
        drawCircle(tint.copy(.65f), r, style = Stroke(.8.dp.toPx()))
        rotate(t * 360f) {
            for (i in 0..2) {
                drawArc(tint.copy(.88f), i * 120f, 48f, false,
                    topLeft = center - Offset(r, r), size = Size(2*r, 2*r),
                    style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
            }
        }
        drawCircle(tint.copy(.27f), r * .79f, style = Stroke(.7.dp.toPx()))
        val pearl = r * (.38f + .025f * breath)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFE7FBFF), tint.copy(.68f), tint.copy(.08f), Color.Transparent), center, pearl), pearl)
        val orbit = Offset(cos(-angle).toFloat(), sin(-angle).toFloat()) * (r * 1.11f)
        drawCircle(tint, 1.35.dp.toPx(), center + orbit)
    }
}
