package space.rsjettt.control.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.formaui.components.button.FormaButton
import dev.formaui.components.button.FormaButtonVariant
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import space.rsjettt.control.data.AppSettings
import space.rsjettt.control.data.Feature
import space.rsjettt.control.data.GameMonitor
import space.rsjettt.control.data.Session
import space.rsjettt.control.data.formatBytes
import space.rsjettt.control.data.formatDuration
import space.rsjettt.control.ui.DeviceState
import space.rsjettt.control.ui.MainViewModel
import space.rsjettt.control.ui.components.GlassPanel
import space.rsjettt.control.ui.components.InfoRow
import space.rsjettt.control.ui.components.LineGraph
import space.rsjettt.control.ui.components.PanelTitle
import space.rsjettt.control.ui.components.ScreenColumns
import space.rsjettt.control.ui.components.SessionCard
import space.rsjettt.control.ui.components.SpaceIcons
import space.rsjettt.control.ui.components.StatTile
import space.rsjettt.control.ui.components.SwitchRow
import space.rsjettt.control.ui.components.UsageBar
import space.rsjettt.control.ui.theme.Muted

@Composable
fun PerformanceScreen(vm: MainViewModel, settings: AppSettings, device: DeviceState) {
    ScreenColumns(
        title = "Performa",
        subtitle = "Data langsung dari perangkat, diperbarui tiap 2 detik",
        first = {
            val s = device.now
            if (s == null) {
                GlassPanel { Text("Membaca data perangkat…") }
                return@ScreenColumns
            }
            val percent = "${(s.ram.fraction * 100).toInt()}%"
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("FPS", "—", "tidak didukung", Modifier.weight(1f))
                StatTile("CPU", GameMonitor.cpuMhz()?.let { "$it MHz" } ?: "—", "frekuensi", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("GPU", "—", "tidak didukung", Modifier.weight(1f))
                StatTile("RAM", percent, "terpakai", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("SUHU", s.battery.temperatureC?.let { "$it°C" } ?: "—", s.thermal ?: "baterai", Modifier.weight(1f))
                StatTile("BATERAI", s.battery.percent?.let { "$it%" } ?: "—", s.battery.status, Modifier.weight(1f))
            }
            SupportPanel(s)
            GlassPanel {
                PanelTitle("Penggunaan RAM · ${(s.ram.fraction * 100).toInt()}%", SpaceIcons.Memory)
                InfoRow("Terpakai", "${formatBytes(s.ram.used)} / ${formatBytes(s.ram.total)}")
                LineGraph(device.samples.map { it.ramPercent }, 100f, MaterialTheme.colorScheme.primary)
            }
            if (settings.has(Feature.BATTERY)) {
                GlassPanel {
                    PanelTitle("Baterai", SpaceIcons.Battery)
                    InfoRow("Level", s.battery.percent?.let { "$it%" } ?: "Tidak tersedia")
                    InfoRow("Status", if (s.battery.present) s.battery.status else "Tidak tersedia")
                    InfoRow("Suhu", s.battery.temperatureC?.let { "$it °C" } ?: "Tidak tersedia")
                    if (s.battery.temperatureC != null) {
                        LineGraph(device.samples.map { it.temperatureC }, 60f, MaterialTheme.colorScheme.primary)
                        Text("Grafik suhu baterai, skala 0–60 °C", color = Muted, fontSize = 11.sp)
                    }
                }
            }
            GlassPanel {
                PanelTitle("Penyimpanan", SpaceIcons.Storage)
                InfoRow("Terpakai", "${formatBytes(s.storage.used)} / ${formatBytes(s.storage.total)}")
                UsageBar(s.storage.fraction)
            }
        },
        second = {
            SessionCard(settings, Modifier.fillMaxWidth(), vm::stopSession)
            GlassPanel {
                PanelTitle("Pengaturan monitor", SpaceIcons.Control)
                SwitchRow(Feature.BATTERY.title, Feature.BATTERY.description, settings.has(Feature.BATTERY) && vm.hasBattery, vm.hasBattery) {
                    vm.setFeature(Feature.BATTERY, it)
                }
                SwitchRow(Feature.NETWORK.title, Feature.NETWORK.description, settings.has(Feature.NETWORK)) {
                    vm.setFeature(Feature.NETWORK, it)
                }
                SwitchRow(Feature.GAMING_DASHBOARD.title, "Catat riwayat setiap sesi gaming.", settings.has(Feature.GAMING_DASHBOARD)) {
                    vm.setFeature(Feature.GAMING_DASHBOARD, it)
                }
                SwitchRow(Feature.TOUCH_MONITOR.title, Feature.TOUCH_MONITOR.description,
                    settings.has(Feature.TOUCH_MONITOR) && vm.hasTouchscreen, vm.hasTouchscreen) {
                    vm.setFeature(Feature.TOUCH_MONITOR, it)
                }
            }
            if (settings.has(Feature.TOUCH_MONITOR) && vm.hasTouchscreen) TouchPad()
            val network = device.now?.network
            if (network != null && settings.has(Feature.NETWORK)) {
                GlassPanel {
                    PanelTitle("Jaringan", SpaceIcons.Network)
                    InfoRow("Koneksi", network.type)
                    InfoRow("Internet tervalidasi", if (network.validated) "Ya" else "Tidak")
                    InfoRow("Unduh sekarang", network.rxPerSecond?.let { "${formatBytes(it)}/s" } ?: "—")
                    InfoRow("Unggah sekarang", network.txPerSecond?.let { "${formatBytes(it)}/s" } ?: "—")
                    InfoRow("Perkiraan sistem (unduh)", network.downKbps?.let { "${it / 1000} Mbps" } ?: "Tidak tersedia")
                    Text("Bukan hasil speed test dan bukan ping game.", color = Muted, fontSize = 11.sp)
                }
            }
            GlassPanel {
                PanelTitle("Riwayat sesi gaming", SpaceIcons.Performance)
                if (settings.history.isEmpty()) {
                    Text("Belum ada sesi. Mulai sesi di menu Home.", color = Muted, fontSize = 13.sp)
                } else {
                    settings.history.forEach { SessionRow(it) }
                    FormaButton(onClick = vm::clearHistory, variant = FormaButtonVariant.Text) { Text("Hapus riwayat") }
                }
            }
        },
    )
}

@Composable
private fun SessionRow(session: Session) {
    val date = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(session.start))
    val battery = if (session.startBattery >= 0 && session.endBattery >= 0) {
        " · baterai ${session.startBattery}% → ${session.endBattery}%"
    } else {
        ""
    }
    InfoRow(date, formatDuration(session.durationMillis))
    if (battery.isNotEmpty()) Text(battery.removePrefix(" · "), color = Muted, fontSize = 11.sp)
}

@Composable
private fun TouchPad() {
    val view = LocalView.current
    var delayMillis by remember { mutableStateOf<Long?>(null) }
    var rate by remember { mutableStateOf<Int?>(null) }
    var events by remember { mutableIntStateOf(0) }
    GlassPanel {
        PanelTitle("Uji sentuh", SpaceIcons.Control)
        Box(
            Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.08f))
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        var start = 0L
                        var count = 0
                        while (true) {
                            val change = awaitPointerEvent().changes.first()
                            delayMillis = (SystemClock.uptimeMillis() - change.uptimeMillis).coerceAtLeast(0)
                            if (!change.previousPressed) {
                                start = change.uptimeMillis
                                count = 0
                            }
                            // Sampel historis ikut dihitung agar laju tidak dibatasi laju frame.
                            count += 1 + change.historical.size
                            val span = change.uptimeMillis - start
                            if (span >= 200) rate = (count * 1000 / span).toInt()
                            events = count
                            change.consume()
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) { Text("Geser jarimu di sini", color = Muted) }
        InfoRow("Jeda pengiriman event", delayMillis?.let { "$it ms" } ?: "—")
        InfoRow("Laju event saat digeser", rate?.let { "± $it Hz" } ?: "—")
        InfoRow("Event pada gerakan ini", "$events")
        InfoRow("Refresh rate layar", view.display?.let { "${it.refreshRate.toInt()} Hz" } ?: "Tidak tersedia")
        Text("Diukur di sisi aplikasi; bukan latensi layar sentuh perangkat keras.", color = Muted, fontSize = 11.sp)
    }
}
