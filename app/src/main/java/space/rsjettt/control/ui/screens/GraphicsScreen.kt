package space.rsjettt.control.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import dev.formaui.components.button.FormaButton
import dev.formaui.components.button.FormaButtonVariant
import dev.formaui.components.slider.FormaSlider
import dev.formaui.components.switch.FormaSwitch
import space.rsjettt.control.data.AppSettings
import space.rsjettt.control.data.Feature
import space.rsjettt.control.data.Preset
import space.rsjettt.control.data.Visuals
import space.rsjettt.control.ui.MainViewModel
import space.rsjettt.control.ui.components.GlassPanel
import space.rsjettt.control.ui.components.PanelTitle
import space.rsjettt.control.ui.components.ScreenColumns
import space.rsjettt.control.ui.components.SpaceIcons
import space.rsjettt.control.ui.theme.Danger
import space.rsjettt.control.ui.theme.Muted

@Composable
fun GraphicsScreen(vm: MainViewModel, settings: AppSettings, onBack: () -> Unit) {
    val enabled = settings.has(Feature.GRAPHICS_PREF)
    val shown = if (settings.preset == Preset.CUSTOM) {
        settings.custom
    } else {
        settings.preset.let { Visuals(it.quality, it.blur, it.glow, it.ambient) }
    }
    var quality by remember(shown.quality) { mutableFloatStateOf(shown.quality.toFloat()) }

    @Composable
    fun toggle(label: String, value: Boolean, change: (Boolean) -> Visuals) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(label)
            FormaSwitch(checked = value, onCheckedChange = { vm.setCustom(change(it)) }, enabled = enabled)
        }
    }

    ScreenColumns(
        title = "Graphics",
        subtitle = "Preferensi visual aplikasi",
        first = {
            GlassPanel {
                PanelTitle("Preset", SpaceIcons.Graphics)
                Preset.entries.forEach { preset ->
                    FormaButton(
                        onClick = { if (preset == Preset.CUSTOM) vm.setCustom(shown) else vm.setPreset(preset) },
                        variant = if (preset == settings.preset) FormaButtonVariant.Filled else FormaButtonVariant.Outlined,
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(preset.label) }
                }
                if (!enabled) Text("Aktifkan Graphics Preference di halaman Control.", color = Danger, fontSize = 12.sp)
            }
        },
        second = {
            GlassPanel {
                Text("Kualitas efek: ${quality.toInt()}%")
                FormaSlider(
                    value = quality,
                    onValueChange = { quality = it },
                    valueRange = 0f..100f,
                    enabled = enabled,
                    onValueChangeFinished = { vm.setCustom(shown.copy(quality = quality.toInt())) },
                )
                toggle("Blur kaca", shown.blur) { shown.copy(blur = it) }
                toggle("Cahaya neon", shown.glow) { shown.copy(glow = it) }
                toggle("Animasi latar", shown.ambient) { shown.copy(ambient = it) }
                FormaButton(onClick = vm::resetGraphics, variant = FormaButtonVariant.Text) { Text("Reset Graphics") }
            }
            GlassPanel {
                Text(
                    "Pengaturan ini hanya mengubah tampilan RSJETTT SPACE. Grafis dan FPS Free Fire " +
                        "tidak diubah; atur grafis game lewat menu pengaturan di dalam game.",
                    color = Muted, fontSize = 12.sp,
                )
            }
            FormaButton(onClick = onBack, variant = FormaButtonVariant.Outlined) { Text("Kembali") }
        },
    )
}
