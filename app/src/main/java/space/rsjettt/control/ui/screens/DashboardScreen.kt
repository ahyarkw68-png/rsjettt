package space.rsjettt.control.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import dev.formaui.components.button.FormaButton
import dev.formaui.components.button.FormaButtonVariant
import kotlinx.coroutines.delay
import space.rsjettt.control.data.AppSettings
import space.rsjettt.control.data.Feature
import space.rsjettt.control.data.formatBytes
import space.rsjettt.control.data.formatDuration
import space.rsjettt.control.data.gameLaunchIntent
import space.rsjettt.control.data.launchGame
import space.rsjettt.control.ui.DeviceState
import space.rsjettt.control.ui.MainViewModel
import space.rsjettt.control.ui.components.GlassPanel
import space.rsjettt.control.ui.components.InfoRow
import space.rsjettt.control.ui.components.Logo
import space.rsjettt.control.ui.components.PanelTitle
import space.rsjettt.control.ui.components.ScreenColumns
import space.rsjettt.control.ui.components.SpaceIcons
import space.rsjettt.control.ui.components.StartButton
import space.rsjettt.control.ui.components.UsageBar
import space.rsjettt.control.ui.theme.Muted
import space.rsjettt.control.ui.theme.Success

@Composable
fun DashboardScreen(vm: MainViewModel, settings: AppSettings, device: DeviceState, onGraphics: () -> Unit) {
    val context = LocalContext.current
    val gameInstalled = remember { context.gameLaunchIntent() != null }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(settings.sessionStart) {
        while (settings.sessionActive) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }

    ScreenColumns(
        title = "Dashboard",
        subtitle = "Pusat kendali sesi bermainmu",
        first = {
            GlassPanel {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Logo()
                    Text(
                        if (settings.sessionActive) "● AKTIF" else "○ NONAKTIF",
                        color = if (settings.sessionActive) Success else Muted,
                        fontWeight = FontWeight.Bold,
                    )
                    StartButton(settings.sessionActive) {
                        if (settings.sessionActive) vm.stopSession() else vm.startSession()
                    }
                    if (settings.sessionActive) {
                        Text(formatDuration(now - settings.sessionStart), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "START memulai pencatatan sesi. Aplikasi tidak mengubah game.",
                        color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center,
                    )
                    if (gameInstalled) {
                        FormaButton(onClick = {
                            vm.startSession()
                            context.launchGame()
                        }) { Text("Mulai sesi & buka Free Fire") }
                    } else {
                        Text("Free Fire tidak terdeteksi di perangkat ini.", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        },
        second = {
            val s = device.now
            if (s == null) {
                GlassPanel { Text("Membaca data perangkat…") }
                return@ScreenColumns
            }
            GlassPanel {
                PanelTitle("Baterai", SpaceIcons.Battery)
                if (!settings.has(Feature.BATTERY)) {
                    Text("Battery Monitor dimatikan.", color = Muted)
                } else {
                    InfoRow("Level", s.battery.percent?.let { "$it%" } ?: "Tidak tersedia")
                    InfoRow("Status", if (s.battery.present) s.battery.status else "Tidak tersedia")
                    InfoRow("Suhu baterai", s.battery.temperatureC?.let { "$it °C" } ?: "Tidak tersedia")
                }
                InfoRow("Status termal", s.thermal ?: "Tidak tersedia")
            }
            GlassPanel {
                PanelTitle("RAM tersedia", SpaceIcons.Memory)
                InfoRow(formatBytes(s.ram.free), "dari ${formatBytes(s.ram.total)}")
                UsageBar(s.ram.fraction)
            }
            GlassPanel {
                PanelTitle("Penyimpanan kosong", SpaceIcons.Storage)
                InfoRow(formatBytes(s.storage.free), "dari ${formatBytes(s.storage.total)}")
                UsageBar(s.storage.fraction)
            }
            FormaButton(
                onClick = onGraphics,
                variant = FormaButtonVariant.Outlined,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Buka pengaturan Graphics") }
        },
    )
}
