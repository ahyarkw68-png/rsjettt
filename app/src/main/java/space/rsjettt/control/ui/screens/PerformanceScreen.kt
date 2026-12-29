package space.rsjettt.control.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import dev.formaui.components.button.FormaButton
import dev.formaui.components.button.FormaButtonVariant
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import space.rsjettt.control.data.AppSettings
import space.rsjettt.control.data.Feature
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
import space.rsjettt.control.ui.components.SpaceIcons
import space.rsjettt.control.ui.components.UsageBar
import space.rsjettt.control.ui.theme.Muted
import space.rsjettt.control.ui.theme.Success

@Composable
fun PerformanceScreen(vm: MainViewModel, settings: AppSettings, device: DeviceState) {
    ScreenColumns(
        title = "Performance",
        subtitle = "Data langsung dari perangkat, diperbarui tiap 2 detik",
        first = {
            val s = device.now
            if (s == null) {
                GlassPanel { Text("Membaca data perangkat…") }
                return@ScreenColumns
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
                        LineGraph(device.samples.map { it.temperatureC }, 60f, Success)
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
                    Text("Belum ada sesi. Tekan START di Dashboard.", color = Muted, fontSize = 13.sp)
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
