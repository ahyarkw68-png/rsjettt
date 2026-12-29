package space.rsjettt.control.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.skydoves.cloudy.Sky
import com.skydoves.cloudy.cloudy
import space.rsjettt.control.ui.theme.LocalEffects
import space.rsjettt.control.ui.theme.Navy
import space.rsjettt.control.ui.theme.NavyLight

/** Sumber latar yang dibaca panel kaca. */
val LocalSky = staticCompositionLocalOf<Sky?> { null }

/** Latar gradasi dengan cahaya metalik; bergerak hanya bila animasi ambient aktif. */
@Composable
fun SpaceBackground(modifier: Modifier) {
    val effects = LocalEffects.current
    val accent = MaterialTheme.colorScheme.primary
    val drift: State<Float> = if (effects.visuals.ambient) {
        val millis = (16_000 - 10_000 * effects.intensity).toInt()
        rememberInfiniteTransition(label = "ambient").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(millis, easing = LinearEasing), RepeatMode.Reverse),
            label = "drift",
        )
    } else {
        remember { mutableFloatStateOf(0.4f) }
    }
    Canvas(modifier.background(Brush.verticalGradient(listOf(NavyLight, Navy, Color.Black)))) {
        fun orb(center: Offset, radius: Float, alpha: Float) = drawCircle(
            brush = Brush.radialGradient(listOf(accent.copy(alpha = alpha), Color.Transparent), center, radius),
            radius = radius,
            center = center,
        )
        val d = drift.value
        orb(Offset(size.width * (0.1f + 0.25f * d), size.height * 0.15f), size.minDimension * 0.7f, 0.18f)
        orb(Offset(size.width * (0.95f - 0.2f * d), size.height * (0.55f + 0.15f * d)), size.minDimension * 0.6f, 0.12f)
    }
}

/** Panel glassmorphism: blur latar (Cloudy) + tint + garis tepi. */
@Composable
fun GlassPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val visuals = LocalEffects.current.visuals
    val sky = LocalSky.current
    val shape = RoundedCornerShape(22.dp)
    val blurred = visuals.blur && sky != null
    val glass = if (blurred) {
        Modifier.cloudy(sky = sky!!, radius = 8 + visuals.quality / 4, shape = shape)
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(glass)
            .background(if (blurred) Color.White.copy(alpha = 0.06f) else NavyLight.copy(alpha = 0.82f))
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(0.28f), Color.White.copy(0.04f))), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}
