package space.rsjettt.control.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import dev.formaui.components.button.FormaButton
import dev.formaui.components.button.FormaButtonVariant
import dev.formaui.components.slider.FormaSlider
import dev.formaui.components.switch.FormaSwitch
import space.rsjettt.control.BuildConfig
import space.rsjettt.control.data.Accent
import space.rsjettt.control.data.AppSettings
import space.rsjettt.control.data.Feature
import space.rsjettt.control.ui.MainViewModel
import space.rsjettt.control.ui.components.GlassPanel
import space.rsjettt.control.ui.components.InfoRow
import space.rsjettt.control.ui.components.PanelTitle
import space.rsjettt.control.ui.components.ScreenColumns
import space.rsjettt.control.ui.components.SpaceIcons
import space.rsjettt.control.ui.theme.Muted

@Composable
fun SettingsScreen(vm: MainViewModel, settings: AppSettings) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var intensity by remember(settings.animationIntensity) { mutableFloatStateOf(settings.animationIntensity) }
    val toggleNotifications = rememberNotificationToggle(vm)

    ScreenColumns(
        title = "Settings",
        subtitle = "Personalisasi aplikasi",
        first = {
            GlassPanel {
                PanelTitle("Warna tema", SpaceIcons.Graphics)
                Accent.entries.forEach { accent ->
                    FormaButton(
                        onClick = { vm.setAccent(accent) },
                        variant = if (accent == settings.accent) FormaButtonVariant.Filled else FormaButtonVariant.Outlined,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(accent.label) }
                }
            }
            GlassPanel {
                Text("Intensitas animasi: ${(intensity * 100).toInt()}%")
                FormaSlider(
                    value = intensity,
                    onValueChange = { intensity = it },
                    onValueChangeFinished = { vm.setIntensity(intensity) },
                )
                Text("0% mematikan animasi dekoratif.", color = Muted, fontSize = 12.sp)
            }
        },
        second = {
            GlassPanel {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Notifikasi sesi")
                    FormaSwitch(checked = settings.has(Feature.NOTIFICATIONS), onCheckedChange = toggleNotifications)
                }
            }
            GlassPanel {
                PanelTitle("Tentang aplikasi", SpaceIcons.Settings)
                Text(
                    "RSJETTT SPACE – Control CSS adalah dashboard pendamping bermain. Tanpa cheat, tanpa root, " +
                        "tanpa modifikasi game, dan tanpa izin internet. Tidak berafiliasi dengan Garena.",
                    color = Muted, fontSize = 13.sp,
                )
                InfoRow("Versi", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            }
            FormaButton(
                onClick = { confirmReset = true },
                variant = FormaButtonVariant.Outlined,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Reset semua pengaturan") }
        },
    )

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset semua?") },
            text = { Text("Pengaturan, sesi aktif, dan riwayat sesi akan dihapus.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.resetAll()
                    confirmReset = false
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Batal") } },
        )
    }
}
