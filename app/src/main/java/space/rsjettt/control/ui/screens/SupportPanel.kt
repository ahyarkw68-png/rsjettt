package space.rsjettt.control.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import dev.formaui.components.button.FormaButton
import dev.formaui.components.button.FormaButtonVariant
import space.rsjettt.control.data.DeviceSnapshot
import space.rsjettt.control.data.GameMonitor
import space.rsjettt.control.ui.components.GlassPanel
import space.rsjettt.control.ui.components.InfoRow
import space.rsjettt.control.ui.components.PanelTitle
import space.rsjettt.control.ui.components.SpaceIcons
import space.rsjettt.control.ui.theme.Muted

/** Cek singkat sebelum main dan daftar fitur yang didukung. */
@Composable
fun SupportPanel(device: DeviceSnapshot) {
    val context = LocalContext.current
    val warnings = listOfNotNull(
        "Suhu baterai tinggi, dinginkan dulu.".takeIf { (device.battery.temperatureC ?: 0f) >= 40f },
        "Baterai di bawah 20%.".takeIf { (device.battery.percent ?: 100) < 20 },
        "RAM hampir penuh, tutup aplikasi lain.".takeIf { device.ram.fraction > 0.85f },
        "Penyimpanan kosong di bawah 2 GB.".takeIf { device.storage.free < 2L * 1024 * 1024 * 1024 },
        "Tidak ada koneksi internet.".takeIf { !device.network.validated },
    )
    GlassPanel {
        PanelTitle("Cek Siap Main", SpaceIcons.Performance)
        if (warnings.isEmpty()) Text("Perangkat siap dipakai bermain.", fontSize = 13.sp)
        warnings.forEach { Text("• $it", fontSize = 13.sp) }
        InfoRow("Battery Saver", if (GameMonitor.powerSave(context)) "Aktif" else "Nonaktif")
        FormaButton(
            onClick = { context.startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) },
            variant = FormaButtonVariant.Outlined,
        ) { Text("Buka Battery Saver") }
    }
    GlassPanel {
        PanelTitle("Dukungan fitur", SpaceIcons.Control)
        InfoRow("FPS game", "Not Supported")
        InfoRow("Pemakaian CPU", "Not Supported")
        InfoRow("Pemakaian GPU", "Not Supported")
        InfoRow("Bypass Charging", "Not Supported")
        InfoRow("Boost performa paksa", "Not Supported")
        InfoRow("Pintasan screenshot / rekam", "Belum tersedia")
        Text("Untuk screenshot dan rekam layar, pakai tombol di Quick Settings HP.", color = Muted, fontSize = 11.sp)
    }
}
