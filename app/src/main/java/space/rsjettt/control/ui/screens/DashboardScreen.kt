package space.rsjettt.control.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.formaui.components.button.FormaButton
import dev.formaui.components.button.FormaButtonVariant
import kotlinx.coroutines.delay
import space.rsjettt.control.R
import space.rsjettt.control.data.AppSettings
import space.rsjettt.control.data.Feature
import space.rsjettt.control.data.formatBytes
import space.rsjettt.control.data.formatDuration
import space.rsjettt.control.ui.DeviceState
import space.rsjettt.control.ui.MainViewModel
import space.rsjettt.control.ui.components.GlassPanel
import space.rsjettt.control.ui.components.StartButton
import space.rsjettt.control.ui.theme.Muted
import space.rsjettt.control.ui.theme.Success

@Composable
fun DashboardScreen(vm: MainViewModel, settings: AppSettings, device: DeviceState, onGraphics: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(settings.sessionStart) {
        while (settings.sessionActive) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        val top: @Composable ColumnScope.() -> Unit = {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Image(painterResource(R.drawable.wordmark), "jettt space", Modifier.height(34.dp))
                Text(
                    if (settings.sessionActive) "● AKTIF" else "○ NONAKTIF",
                    color = if (settings.sessionActive) Success else Muted,
                    fontSize = 12.sp, fontWeight = FontWeight.Bold,
                )
            }
            Column {
                Text("Selamat datang,", color = Muted, fontSize = 13.sp)
                Text("Siap main?", fontSize = 30.sp, fontWeight = FontWeight.Black)
            }
            GlassPanel {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("MULAI CEPAT", fontSize = 18.sp, fontWeight = FontWeight.Black)
                        Text(
                            if (settings.sessionActive) formatDuration(now - settings.sessionStart)
                            else "Catat sesi bermainmu",
                            color = Muted, fontSize = 13.sp,
                        )
                    }
                    Image(painterResource(R.drawable.ic_fg), null, Modifier.size(96.dp))
                }
                StartButton(settings.sessionActive) {
                    if (settings.sessionActive) vm.stopSession() else vm.startSession()
                }
            }
        }
        val rest: @Composable ColumnScope.() -> Unit = {
            GameLibrary(vm, settings)
            val s = device.now
            if (s == null) {
                GlassPanel { Text("Membaca data perangkat…") }
            } else {
                val battery = if (settings.has(Feature.BATTERY)) s.battery else null
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("BATERAI", battery?.percent?.let { "$it%" } ?: "—",
                        battery?.status ?: "Monitor mati", Modifier.weight(1f))
                    StatTile("SUHU", battery?.temperatureC?.let { "$it°C" } ?: "—",
                        "Termal: ${s.thermal ?: "—"}", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("RAM KOSONG", formatBytes(s.ram.free), "dari ${formatBytes(s.ram.total)}",
                        Modifier.weight(1f))
                    StatTile("MEMORI KOSONG", formatBytes(s.storage.free), "dari ${formatBytes(s.storage.total)}",
                        Modifier.weight(1f))
                }
            }
            FormaButton(
                onClick = onGraphics,
                variant = FormaButtonVariant.Outlined,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Buka pengaturan Graphics") }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), Arrangement.spacedBy(12.dp), content = top)
                    Column(Modifier.weight(1f), Arrangement.spacedBy(12.dp), content = rest)
                }
            } else {
                top()
                rest()
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, note: String, modifier: Modifier) {
    GlassPanel(modifier) {
        Text(label, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Black, maxLines = 1)
        Text(note, color = Muted, fontSize = 11.sp, maxLines = 1)
    }
}
