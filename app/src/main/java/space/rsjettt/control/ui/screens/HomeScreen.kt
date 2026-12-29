package space.rsjettt.control.ui.screens

import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.formaui.components.button.FormaButton
import dev.formaui.components.button.FormaButtonVariant
import kotlinx.coroutines.delay
import space.rsjettt.control.R
import space.rsjettt.control.data.AppSettings
import space.rsjettt.control.data.formatBytes
import space.rsjettt.control.data.formatDuration
import space.rsjettt.control.overlay.OverlayService
import space.rsjettt.control.ui.DeviceState
import space.rsjettt.control.ui.MainViewModel
import space.rsjettt.control.ui.components.GlassPanel
import space.rsjettt.control.ui.components.PanelTitle
import space.rsjettt.control.ui.components.ScreenColumns
import space.rsjettt.control.ui.components.SpaceIcons
import space.rsjettt.control.ui.components.StartButton
import space.rsjettt.control.ui.components.StatTile
import space.rsjettt.control.ui.theme.Muted

@Composable
fun HomeScreen(
    vm: MainViewModel,
    settings: AppSettings,
    device: DeviceState,
    onGames: () -> Unit,
    onPerforma: () -> Unit,
    onSetting: () -> Unit,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(settings.sessionStart) {
        while (settings.sessionActive) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }

    ScreenColumns(
        title = "Home",
        subtitle = if (settings.sessionActive) "● Sesi aktif" else "Siap main?",
        first = {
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
            val s = device.now
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("RAM", s?.let { "${(it.ram.fraction * 100).toInt()}%" } ?: "—",
                    s?.let { "${formatBytes(it.ram.free)} bebas" } ?: "", Modifier.weight(1f))
                StatTile("SUHU", s?.battery?.temperatureC?.let { "$it°" } ?: "—", "baterai", Modifier.weight(1f))
                StatTile("BATERAI", s?.battery?.percent?.let { "$it%" } ?: "—",
                    s?.battery?.status ?: "", Modifier.weight(1f))
            }
            FeatureTile(SpaceIcons.Game, "Game", "Daftar game dan tombol Play", onGames)
            FeatureTile(SpaceIcons.Performance, "Performa", "Pantau RAM, suhu, baterai, jaringan", onPerforma)
            FeatureTile(SpaceIcons.Settings, "Setting", "Tema, animasi, notifikasi, panel", onSetting)
        },
        second = {
            PanelPreview()
            PanelControls(vm)
        },
    )
}

@Composable
private fun FeatureTile(icon: ImageVector, title: String, note: String, onClick: () -> Unit) {
    GlassPanel(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(title, fontWeight = FontWeight.Black)
                Text(note, color = Muted, fontSize = 12.sp)
            }
            Text("›", fontSize = 24.sp, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Gambaran panel dalam game; bukan panel yang aktif. */
@Composable
private fun PanelPreview() {
    val accent = MaterialTheme.colorScheme.primary
    GlassPanel {
        PanelTitle("Pratinjau panel game", SpaceIcons.Control)
        val shape = CutCornerShape(topStart = 16.dp, topEnd = 16.dp)
        Row(
            Modifier.fillMaxWidth().clip(shape).background(Color.Black).border(1.dp, accent, shape).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MiniGauge(accent)
            MiniButtons(accent, SpaceIcons.Performance, SpaceIcons.Network)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.wordmark), null, Modifier.height(18.dp))
                Text("12:00  •  80%", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Canvas(Modifier.padding(top = 6.dp).width(80.dp).height(3.dp)) {
                    drawRect(Color.White.copy(alpha = 0.2f))
                    drawRect(accent, size = Size(size.width * 0.6f, size.height))
                }
            }
            MiniButtons(accent, SpaceIcons.Battery, SpaceIcons.Temperature)
            MiniGauge(accent)
        }
        Text("Di dalam game: geser tab di tepi kiri ke kanan.", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun MiniButtons(accent: Color, first: ImageVector, second: ImageVector) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(first, second).forEach {
            val shape = CutCornerShape(8.dp)
            Box(Modifier.size(28.dp).border(1.dp, accent, shape), contentAlignment = Alignment.Center) {
                Icon(it, null, Modifier.size(15.dp), tint = Color.White)
            }
        }
    }
}

@Composable
private fun MiniGauge(accent: Color) {
    Canvas(Modifier.width(10.dp).height(60.dp)) {
        val step = size.height / 8
        repeat(8) {
            drawRect(
                if (it >= 3) accent else accent.copy(alpha = 0.2f),
                Offset(0f, it * step),
                Size(size.width, step * 0.6f),
            )
        }
    }
}

/** Menyalakan panel dan meminta izin yang dibutuhkannya. */
@Composable
private fun PanelControls(vm: MainViewModel) {
    val context = LocalContext.current
    val notifications = remember { context.getSystemService(NotificationManager::class.java) }
    var overlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var write by remember { mutableStateOf(Settings.System.canWrite(context)) }
    var quiet by remember { mutableStateOf(notifications.isNotificationPolicyAccessGranted) }
    LifecycleResumeEffect(Unit) {
        overlay = Settings.canDrawOverlays(context)
        write = Settings.System.canWrite(context)
        quiet = notifications.isNotificationPolicyAccessGranted
        onPauseOrDispose { }
    }
    val own = Uri.parse("package:${context.packageName}")
    if (!overlay) {
        Text("Untuk panel di dalam game, izinkan \"Tampil di atas aplikasi lain\".", color = Muted, fontSize = 12.sp)
        FormaButton(
            onClick = { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, own)) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Izinkan panel dalam game") }
        return
    }
    FormaButton(
        onClick = {
            vm.startSession()
            OverlayService.start(context)
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Aktifkan panel sekarang") }
    if (!write) {
        FormaButton(
            onClick = { context.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, own)) },
            variant = FormaButtonVariant.Outlined,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Izin kecerahan & rotasi") }
    }
    if (!quiet) {
        FormaButton(
            onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) },
            variant = FormaButtonVariant.Outlined,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Izin Jangan Ganggu") }
    }
}
