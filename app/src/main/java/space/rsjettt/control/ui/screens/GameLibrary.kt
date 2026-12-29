package space.rsjettt.control.ui.screens

import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.formaui.components.button.FormaButton
import dev.formaui.components.button.FormaButtonVariant
import space.rsjettt.control.data.AppSettings
import space.rsjettt.control.data.Game
import space.rsjettt.control.data.launchPackage
import space.rsjettt.control.data.loadGames
import space.rsjettt.control.data.loadOtherApps
import space.rsjettt.control.overlay.OverlayService
import space.rsjettt.control.ui.MainViewModel
import space.rsjettt.control.ui.components.GlassPanel
import space.rsjettt.control.ui.components.LaunchOverlay
import space.rsjettt.control.ui.components.PanelTitle
import space.rsjettt.control.ui.components.SpaceIcons
import space.rsjettt.control.ui.theme.Muted

@Composable
private fun GameRow(game: Game, action: String, onClick: () -> Unit) {
    val image = remember(game.packageName) { game.icon.toBitmap(128, 128).asImageBitmap() }
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            image, null, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
            colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
        )
        Text(game.name, Modifier.weight(1f), maxLines = 2, fontWeight = FontWeight.Bold)
        Text(
            action,
            Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp),
            color = Color.Black,
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
        )
    }
}

@Composable
fun GameLibrary(vm: MainViewModel, settings: AppSettings) {
    val context = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    val notifications = remember { context.getSystemService(NotificationManager::class.java) }
    var writeAllowed by remember { mutableStateOf(Settings.System.canWrite(context)) }
    var quietAllowed by remember { mutableStateOf(notifications.isNotificationPolicyAccessGranted) }
    var overlayAllowed by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    LifecycleResumeEffect(Unit) {
        overlayAllowed = Settings.canDrawOverlays(context)
        writeAllowed = Settings.System.canWrite(context)
        quietAllowed = notifications.isNotificationPolicyAccessGranted
        refresh++
        onPauseOrDispose { }
    }
    val games = remember(settings.addedGames, refresh) { context.loadGames(settings.addedGames) }
    var adding by remember { mutableStateOf(false) }
    var launching by remember { mutableStateOf<String?>(null) }
    launching?.let { target ->
        LaunchOverlay(games.firstOrNull { it.packageName == target }?.name ?: "Game") {
            launching = null
            context.launchPackage(target)
        }
    }

    GlassPanel {
        PanelTitle("Game Library · ${games.size}", SpaceIcons.Dashboard)
        if (games.isEmpty()) Text("Belum ada game. Tambahkan lewat tombol di bawah.", color = Muted, fontSize = 13.sp)
        games.forEach { game ->
            GameRow(game, "▶  MAIN") {
                vm.startSession()
                if (overlayAllowed) OverlayService.start(context)
                launching = game.packageName
            }
            if (game.manual) {
                Text(
                    "Hapus ${game.name}",
                    Modifier.clickable { vm.removeGame(game.packageName) },
                    color = Muted, fontSize = 11.sp,
                )
            }
        }
        FormaButton(onClick = { adding = true }, variant = FormaButtonVariant.Outlined) { Text("+ Tambah game") }
        if (overlayAllowed) {
            FormaButton(onClick = {
                vm.startSession()
                OverlayService.start(context)
            }) { Text("Aktifkan panel sekarang") }
        }
        if (overlayAllowed && (!writeAllowed || !quietAllowed)) {
            Text("Aktifkan sekali di sini agar tombol panel bekerja tanpa keluar game.", color = Muted, fontSize = 12.sp)
            if (!writeAllowed) {
                FormaButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")),
                    )
                }, variant = FormaButtonVariant.Outlined) { Text("Izin kecerahan & rotasi") }
            }
            if (!quietAllowed) {
                FormaButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                }, variant = FormaButtonVariant.Outlined) { Text("Izin Jangan Ganggu") }
            }
        }
        if (!overlayAllowed) {
            Text("Untuk panel di dalam game, izinkan \"Tampil di atas aplikasi lain\".", color = Muted, fontSize = 12.sp)
            FormaButton(onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
                )
            }) { Text("Izinkan panel dalam game") }
        }
    }

    if (adding) {
        val others = remember { context.loadOtherApps(games.map { it.packageName }.toSet()) }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Tambah ke Game Library") },
            text = {
                LazyColumn(Modifier.height(360.dp)) {
                    items(others, key = { it.packageName }) { app ->
                        GameRow(app, "TAMBAH") {
                            vm.addGame(app.packageName)
                            adding = false
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { adding = false }) { Text("Tutup") } },
        )
    }
}
