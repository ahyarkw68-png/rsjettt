package space.rsjettt.control.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import dev.formaui.components.button.FormaButton
import dev.formaui.components.button.FormaButtonVariant
import dev.formaui.components.slider.FormaSlider
import space.rsjettt.control.BuildConfig
import space.rsjettt.control.data.Accent
import space.rsjettt.control.data.AppSettings
import space.rsjettt.control.data.Feature
import space.rsjettt.control.data.openNotificationSettings
import space.rsjettt.control.overlay.OverlayService
import space.rsjettt.control.ui.MainViewModel
import space.rsjettt.control.ui.components.GlassPanel
import space.rsjettt.control.ui.components.InfoRow
import space.rsjettt.control.ui.components.PanelTitle
import space.rsjettt.control.ui.components.ScreenColumns
import space.rsjettt.control.ui.components.SpaceIcons
import space.rsjettt.control.ui.components.SwitchRow
import space.rsjettt.control.ui.theme.Muted

/** Saklar notifikasi: meminta izin hanya saat pengguna menyalakannya (Android 13+). */
@Composable
fun rememberNotificationToggle(vm: MainViewModel): (Boolean) -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.setFeature(Feature.NOTIFICATIONS, granted)
        if (granted) vm.refreshNotification()
    }
    return { on ->
        if (on && Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else vm.setFeature(Feature.NOTIFICATIONS, on)
    }
}

@Composable
fun SettingsScreen(vm: MainViewModel, settings: AppSettings, onGraphics: () -> Unit) {
    val context = LocalContext.current
    val panel = remember { OverlayService.style(context) }
    var gauges by remember { mutableStateOf(panel.getBoolean(OverlayService.KEY_GAUGES, true)) }
    var opacity by remember { mutableFloatStateOf(panel.getFloat(OverlayService.KEY_OPACITY, 0.9f)) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var intensity by remember(settings.animationIntensity) { mutableFloatStateOf(settings.animationIntensity) }
    val toggleNotifications = rememberNotificationToggle(vm)

    ScreenColumns(
        title = "Setting",
        subtitle = "Pengaturan aplikasi jettt space",
        first = {
            GlassPanel {
                PanelTitle("Tema & warna", SpaceIcons.Graphics)
                Accent.entries.forEach { accent ->
                    FormaButton(
                        onClick = { vm.setAccent(accent) },
                        variant = if (accent == settings.accent) FormaButtonVariant.Filled else FormaButtonVariant.Outlined,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(accent.label) }
                }
                FormaButton(onClick = onGraphics, variant = FormaButtonVariant.Text) { Text("Preset efek tampilan ›") }
                SwitchRow(Feature.GRAPHICS_PREF.title, Feature.GRAPHICS_PREF.description, settings.has(Feature.GRAPHICS_PREF)) {
                    vm.setFeature(Feature.GRAPHICS_PREF, it)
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
                SwitchRow(Feature.SMOOTH_UI.title, Feature.SMOOTH_UI.description, settings.has(Feature.SMOOTH_UI)) {
                    vm.setFeature(Feature.SMOOTH_UI, it)
                }
                SwitchRow(Feature.ANIMATION.title, Feature.ANIMATION.description, settings.has(Feature.ANIMATION)) {
                    vm.setFeature(Feature.ANIMATION, it)
                }
            }
        },
        second = {
            GlassPanel {
                PanelTitle("Notifikasi", SpaceIcons.Dashboard)
                SwitchRow("Notifikasi sesi", "Status selama sesi aktif.", settings.has(Feature.NOTIFICATIONS), onChange = toggleNotifications)
                FormaButton(onClick = { context.openNotificationSettings() }, variant = FormaButtonVariant.Text) {
                    Text("Pengaturan notifikasi sistem ›")
                }
            }
            GlassPanel {
                PanelTitle("Tampilan panel kontrol", SpaceIcons.Control)
                SwitchRow("Pengukur suhu & RAM", "Batang di kiri dan kanan panel.", gauges) {
                    gauges = it
                    panel.edit().putBoolean(OverlayService.KEY_GAUGES, it).apply()
                }
                Text("Kepekatan latar: ${(opacity * 100).toInt()}%")
                FormaSlider(
                    value = opacity,
                    onValueChange = { opacity = it },
                    valueRange = 0.5f..1f,
                    onValueChangeFinished = { panel.edit().putFloat(OverlayService.KEY_OPACITY, opacity).apply() },
                )
                Text("Warna panel mengikuti tema. Berlaku saat panel dibuka lagi.", color = Muted, fontSize = 12.sp)
            }
            GlassPanel {
                PanelTitle("Tentang aplikasi", SpaceIcons.Settings)
                Text(
                    "jettt space adalah dashboard pendamping bermain. Tanpa cheat, tanpa root, " +
                        "tanpa modifikasi game. Internet hanya dipakai untuk mengukur ping. Tidak berafiliasi dengan Garena.",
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
                    panel.edit().remove(OverlayService.KEY_GAUGES).remove(OverlayService.KEY_OPACITY).apply()
                    gauges = true
                    opacity = 0.9f
                    confirmReset = false
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Batal") } },
        )
    }
}
