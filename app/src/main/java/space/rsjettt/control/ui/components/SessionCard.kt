package space.rsjettt.control.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import space.rsjettt.control.data.AppSettings
import space.rsjettt.control.data.formatDuration

/** Timer sesi yang sedang berjalan, atau durasi sesi terakhir. Kosong bila belum pernah bermain. */
@Composable
fun SessionCard(settings: AppSettings, modifier: Modifier = Modifier, onEnd: () -> Unit) {
    val active = settings.sessionActive
    if (!active && settings.lastDuration <= 0L) return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active) {
        while (active) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier.clip(shape).background(Color.White.copy(alpha = 0.92f)).border(1.dp, Color(0x22000000), shape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(if (active) "DURASI BERMAIN" else "DURASI TERAKHIR", color = Color.Gray, fontSize = 8.sp, maxLines = 1)
            Text(
                formatDuration(if (active) now - settings.sessionStart else settings.lastDuration),
                color = Color.Black, fontSize = 17.sp, fontWeight = FontWeight.Black, maxLines = 1,
            )
        }
        if (active) {
            Text(
                "AKHIRI SESI",
                Modifier.clip(RoundedCornerShape(9.dp)).background(Color.Black).clickable(onClick = onEnd)
                    .padding(horizontal = 9.dp, vertical = 8.dp),
                color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black, maxLines = 1,
            )
        }
    }
}
