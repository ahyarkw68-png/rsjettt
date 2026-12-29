package space.rsjettt.control.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import space.rsjettt.control.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import dev.formaui.components.switch.FormaSwitch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import space.rsjettt.control.ui.theme.LocalEffects
import space.rsjettt.control.ui.theme.Muted

/** Halaman yang dapat digulir; dua kolom pada layar lebar (landscape). */
@Composable
fun ScreenColumns(
    title: String,
    subtitle: String,
    first: @Composable ColumnScope.() -> Unit,
    second: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Image(painterResource(R.drawable.wordmark), "jettt space", Modifier.height(30.dp))
                Spacer(Modifier.height(14.dp))
                Text(title, fontSize = 32.sp, fontWeight = FontWeight.Black)
                Text(subtitle, color = Muted, fontSize = 13.sp)
            }
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), Arrangement.spacedBy(12.dp), content = first)
                    Column(Modifier.weight(1f), Arrangement.spacedBy(12.dp), content = second)
                }
            } else {
                first()
                second()
            }
        }
    }
}

@Composable
fun PanelTitle(text: String, icon: ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(label, color = Muted, fontSize = 13.sp)
        Spacer(Modifier.width(12.dp))
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun UsageBar(fraction: Float) {
    val effects = LocalEffects.current
    val accent = MaterialTheme.colorScheme.primary
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(if (effects.smooth) 500 else 0),
        label = "usage",
    )
    Canvas(Modifier.fillMaxWidth().height(8.dp)) {
        val radius = CornerRadius(size.height / 2)
        drawRoundRect(Color.White.copy(alpha = 0.10f), cornerRadius = radius)
        drawRoundRect(accent, size = Size(size.width * animated, size.height), cornerRadius = radius)
    }
}

/** Grafik garis ringan 60 sampel terakhir. Nilai null dilewati. */
@Composable
fun LineGraph(values: List<Float?>, maxValue: Float, color: Color) {
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        repeat(5) {
            val y = size.height * it / 4
            drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, y), Offset(size.width, y))
        }
        val path = Path()
        var drawing = false
        values.forEachIndexed { index, value ->
            if (value == null) {
                drawing = false
                return@forEachIndexed
            }
            val x = size.width * (index + 60 - values.size) / 59f
            val y = size.height * (1f - (value / maxValue).coerceIn(0f, 1f))
            if (drawing) path.lineTo(x, y) else path.moveTo(x, y)
            drawing = true
        }
        drawPath(path, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Baris saklar dengan judul dan keterangan. */
@Composable
fun SwitchRow(title: String, note: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(note, color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        FormaSwitch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
fun StatTile(label: String, value: String, note: String, modifier: Modifier) {
    GlassPanel(modifier) {
        Text(label, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(value, fontSize = 21.sp, fontWeight = FontWeight.Black, maxLines = 1)
        Text(note, color = Muted, fontSize = 11.sp, maxLines = 1)
    }
}
