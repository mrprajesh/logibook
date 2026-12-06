package app.logibook.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke

/** Ten distinct hues that read on both light and dark backgrounds, plus grey for "Other". */
val ChartPalette = listOf(
    Color(0xFF3B82F6), Color(0xFFF59E0B), Color(0xFF10B981), Color(0xFFEF4444), Color(0xFF8B5CF6),
    Color(0xFF06B6D4), Color(0xFFEC4899), Color(0xFF84CC16), Color(0xFFF97316), Color(0xFF6366F1),
)
val OtherColor = Color(0xFF94A3B8)

data class Slice(val value: Float, val color: Color)

/** Animated donut; [center] is drawn in the hole. Restarts its sweep when [animationKey] changes. */
@Composable
fun DonutChart(
    slices: List<Slice>,
    animationKey: Any,
    modifier: Modifier = Modifier,
    trackColor: Color = Color.Gray.copy(alpha = 0.15f),
    center: @Composable BoxScope.() -> Unit = {},
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(animationKey) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = size.minDimension * 0.16f
            val d = size.minDimension - stroke
            val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
            val arcSize = Size(d, d)
            drawArc(trackColor, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            val total = slices.sumOf { it.value.toDouble() }.toFloat()
            if (total <= 0f) return@Canvas
            val gap = if (slices.size > 1) 1.6f else 0f
            var start = -90f
            for (s in slices) {
                val sweep = 360f * s.value / total * progress.value
                if (sweep > gap) drawArc(s.color, start + gap / 2, sweep - gap, false, topLeft, arcSize, style = Stroke(stroke))
                start += sweep
            }
        }
        center()
    }
}

data class Bar(val value: Float, val color: Color, val alpha: Float = 1f)

@Composable
fun BarChart(bars: List<Bar>, animationKey: Any, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(animationKey) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
    }
    Canvas(modifier) {
        if (bars.isEmpty()) return@Canvas
        val max = bars.maxOf { it.value }.coerceAtLeast(1f)
        val slot = size.width / bars.size
        val w = slot * 0.62f
        bars.forEachIndexed { i, b ->
            val h = size.height * (b.value / max) * progress.value
            if (h <= 0f) return@forEachIndexed
            drawRoundRect(
                color = b.color.copy(alpha = b.alpha),
                topLeft = Offset(i * slot + (slot - w) / 2, size.height - h),
                size = Size(w, h),
                cornerRadius = CornerRadius(w / 3, w / 3),
            )
        }
    }
}
