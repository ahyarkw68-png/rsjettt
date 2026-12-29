package space.rsjettt.control.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import space.rsjettt.control.R
import space.rsjettt.control.ui.theme.Danger
import space.rsjettt.control.ui.theme.LocalEffects

@Composable
fun Logo() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Image(painterResource(R.drawable.ic_launcher_fg), "Logo RSJETTT SPACE", Modifier.size(64.dp))
        Column {
            Text("RSJETTT SPACE", fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Text("CONTROL CSS", fontSize = 11.sp, letterSpacing = 4.sp, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Tombol bulat neon; berdenyut saat sesi aktif. */
@Composable
fun StartButton(active: Boolean, onClick: () -> Unit) {
    val effects = LocalEffects.current
    val color = if (active) Danger else MaterialTheme.colorScheme.primary
    val pulse: State<Float> = if (active && effects.visuals.ambient) {
        rememberInfiniteTransition(label = "pulse").animateFloat(
            initialValue = 0.5f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween((1600 - 900 * effects.intensity).toInt()),
                RepeatMode.Reverse,
            ),
            label = "glow",
        )
    } else {
        remember { mutableFloatStateOf(0.8f) }
    }
    Box(
        Modifier.size(180.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(180.dp)) {
            val r = size.minDimension / 2
            if (effects.visuals.glow) {
                drawCircle(
                    Brush.radialGradient(
                        0.55f to color.copy(alpha = 0.55f * pulse.value),
                        1f to Color.Transparent,
                        radius = r,
                    ),
                )
            }
            drawCircle(color.copy(alpha = 0.18f), radius = r * 0.68f)
            drawCircle(color, radius = r * 0.68f, style = Stroke(3.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.25f), radius = r * 0.56f, style = Stroke(1.dp.toPx()))
        }
        Text(if (active) "STOP" else "START", fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
    }
}
