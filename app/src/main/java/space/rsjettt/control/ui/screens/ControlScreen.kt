package space.rsjettt.control.ui.screens

import android.Manifest
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.formaui.components.button.FormaButton
import dev.formaui.components.button.FormaButtonVariant
import dev.formaui.components.switch.FormaSwitch
import space.rsjettt.control.data.AppSettings
import space.rsjettt.control.data.Feature
import space.rsjettt.control.data.openNotificationSettings
import space.rsjettt.control.ui.MainViewModel
import space.rsjettt.control.ui.components.GlassPanel
import space.rsjettt.control.ui.components.InfoRow
import space.rsjettt.control.ui.components.PanelTitle
import space.rsjettt.control.ui.components.ScreenColumns
import space.rsjettt.control.ui.components.SpaceIcons
import space.rsjettt.control.ui.theme.Danger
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
private fun FeatureCard(
    feature: Feature,
    checked: Boolean,
    available: Boolean,
    onChange: (Boolean) -> Unit,
) {
    GlassPanel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(feature.title, fontWeight = FontWeight.SemiBold)
                Text(feature.description, color = Muted, fontSize = 12.sp)
                if (!available) Text("Tidak tersedia di perangkat ini", color = Danger, fontSize = 12.sp)
            }
            FormaSwitch(checked = checked && available, onCheckedChange = onChange, enabled = available)
        }
    }
}

@Composable
fun ControlScreen(vm: MainViewModel, settings: AppSettings, onGraphics: () -> Unit) {
    val context = LocalContext.current
    val toggleNotifications = rememberNotificationToggle(vm)

    @Composable
    fun card(feature: Feature) {
        val available = when (feature) {
            Feature.TOUCH_MONITOR -> vm.hasTouchscreen
            Feature.BATTERY -> vm.hasBattery
            else -> true
        }
        FeatureCard(feature, settings.has(feature), available) { on ->
            if (feature == Feature.NOTIFICATIONS) toggleNotifications(on) else vm.setFeature(feature, on)
        }
    }

    ScreenColumns(
        title = "Control",
        subtitle = "Semua pengaturan berlaku untuk aplikasi ini, bukan untuk game",
        first = {
            Feature.entries.take(4).forEach { card(it) }
            FormaButton(onClick = onGraphics, modifier = Modifier.fillMaxWidth()) { Text("Atur preset Graphics") }
        },
        second = {
            Feature.entries.drop(4).forEach { card(it) }
            FormaButton(
                onClick = { context.openNotificationSettings() },
                variant = FormaButtonVariant.Outlined,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Pengaturan notifikasi sistem") }
            if (settings.has(Feature.TOUCH_MONITOR) && vm.hasTouchscreen) TouchPad()
        },
    )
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
                .background(Color.White.copy(alpha = 0.08f))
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
