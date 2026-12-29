package space.rsjettt.control.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import space.rsjettt.control.R
import space.rsjettt.control.ui.theme.Muted

/** Animasi roket sekitar 2 detik sebelum game dibuka. Ketuk untuk melewati. */
@Composable
fun LaunchOverlay(gameName: String, onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val accent = MaterialTheme.colorScheme.primary
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(2_000, easing = LinearEasing))
        onDone()
    }
    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).clickable(onClick = onDone)) {
            // Garis kecepatan: meluncur miring, berlawanan dengan arah roket.
            Canvas(Modifier.fillMaxSize()) {
                val p = progress.value
                repeat(28) { i ->
                    val lane = (i * 0.6180339f) % 1f
                    val phase = (i * 0.381966f + p * (1.5f + i % 3)) % 1f
                    val x = size.width * (lane * 1.6f - 0.3f) + size.width * 0.4f * (1f - phase)
                    val y = size.height * phase
                    val length = (30 + 20 * (i % 4)).dp.toPx() * (0.4f + p)
                    drawLine(
                        accent.copy(alpha = 0.20f + 0.15f * (i % 4)),
                        Offset(x, y),
                        Offset(x - length * 0.5f, y + length),
                        strokeWidth = (1 + i % 2).dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
            Column(
                Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Image(
                    painterResource(R.drawable.ic_fg),
                    null,
                    Modifier.size(200.dp).graphicsLayer {
                        val p = progress.value
                        // Siap-siap (bergetar), lalu melesat ke kanan atas.
                        val fly = ((p - 0.65f) / 0.35f).coerceIn(0f, 1f)
                        val shake = if (p < 0.65f) kotlin.math.sin(p * 120f) * 3.dp.toPx() * p else 0f
                        translationX = shake + 500.dp.toPx() * fly * fly
                        translationY = -700.dp.toPx() * fly * fly
                        val scale = 0.8f + 0.3f * (p / 0.65f).coerceAtMost(1f) + 0.4f * fly
                        scaleX = scale
                        scaleY = scale
                    },
                )
                Image(painterResource(R.drawable.wordmark), "jettt space", Modifier.height(44.dp))
                Text("MELUNCURKAN", color = Muted, fontSize = 11.sp, letterSpacing = 4.sp)
                Text(gameName, fontSize = 22.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Canvas(Modifier.width(220.dp).height(4.dp)) {
                    drawRect(Color.White.copy(alpha = 0.15f))
                    drawRect(accent, size = Size(size.width * progress.value, size.height))
                }
                Text("Ketuk untuk lewati", color = Muted, fontSize = 11.sp)
            }
        }
    }
}
