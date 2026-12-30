package space.rsjettt.control.ui.screens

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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import space.rsjettt.control.R
import space.rsjettt.control.data.AppSettings
import space.rsjettt.control.data.Game
import space.rsjettt.control.data.GameMonitor
import space.rsjettt.control.data.launchPackage
import space.rsjettt.control.data.loadGames
import space.rsjettt.control.data.loadOtherApps
import space.rsjettt.control.overlay.OverlayService
import space.rsjettt.control.overlay.Profile
import space.rsjettt.control.ui.MainViewModel
import space.rsjettt.control.ui.components.LaunchOverlay
import space.rsjettt.control.ui.components.SessionCard

private val graphics = listOf(
    "SMOOTH" to "Grafik: Smooth • FPS: Tinggi",
    "RINGAN" to "Smooth • bayangan mati",
    "BURIK" to "Semua paling rendah",
)

/** Layar persiapan sebelum game dibuka. */
@Composable
fun PrepScreen(vm: MainViewModel, settings: AppSettings, packageName: String, onSettings: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val game = remember(packageName, settings.addedGames) {
        context.loadGames(settings.addedGames).firstOrNull { it.packageName == packageName }
    }
    if (game == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val device by vm.device.collectAsStateWithLifecycle()
    var ping by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            ping = withContext(Dispatchers.IO) { GameMonitor.ping() }
            delay(3_000)
        }
    }
    val prefs = remember { OverlayService.style(context) }
    var profile by remember(packageName) { mutableStateOf(Profile.of(context, packageName)) }
    var graphic by remember(packageName) { mutableStateOf(prefs.getString("graphic_$packageName", "SMOOTH")) }
    var launching by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    val version = remember(packageName) {
        runCatching { context.packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull()
    }

    fun launch() {
        vm.startSession()
        if (Settings.canDrawOverlays(context)) OverlayService.start(context, packageName)
        launching = true
    }

    if (launching) {
        LaunchOverlay(game.name) {
            launching = false
            context.launchPackage(packageName)
        }
    }

    Stage {
        Image(painterResource(R.drawable.skel_top), null, Modifier.at(150, 72, 500, 132).alpha(0.85f))
        TopBar(12, onLogo = onBack, onSettings = onSettings)
        Row(
            Modifier.at(270, 4, 310, 28).card(radius = 14).clickable(onClick = onSettings).padding(horizontal = 14.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            Text("PENGATURAN", fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
            Text("Settings  ⚙", fontSize = 11.sp)
        }

        Row(Modifier.at(20, 193, 196, 38).card(radius = 10).padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("GRAFIK", Modifier.padding(horizontal = 5.dp), fontSize = 8.sp, fontWeight = FontWeight.Black)
            graphics.forEach { (name, advice) ->
                Chip(name, graphic == name, Modifier.weight(1f)) {
                    graphic = name
                    prefs.edit().putString("graphic_$packageName", name).apply()
                    android.widget.Toast.makeText(context, "Pilih manual di dalam game: $advice", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
        Row(Modifier.at(584, 193, 200, 38).card(radius = 10).padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
            Profile.entries.forEach { option ->
                Chip(option.label, profile == option, Modifier.weight(1f)) {
                    profile = option
                    Profile.save(context, packageName, option)
                }
            }
        }

        Row(Modifier.at(228, 162, 346, 96).card(radius = 16).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            GameIcon(game, 72)
            Column(Modifier.padding(start = 16.dp)) {
                Text(game.name.uppercase(), fontSize = 18.sp, fontWeight = FontWeight.Black, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text("Siap dimainkan", fontSize = 11.sp, color = Color.Gray)
                Row(Modifier.padding(top = 6.dp), Arrangement.spacedBy(6.dp)) {
                    Tag("ϟ MODE ${profile.label}", dark = true)
                    Tag("Android")
                    version?.let { Tag("v" + it.take(10)) }
                }
            }
        }

        SessionCard(settings, Modifier.at(584, 286, 200, 56), vm::stopSession)

        BigButton("MULAI GAME", 28, Modifier.at(243, 278, 322, 72)) {
            if (Settings.canDrawOverlays(context)) launch() else asking = true
        }

        Row(Modifier.at(228, 372, 346, 46).card(radius = 16), verticalAlignment = Alignment.CenterVertically) {
            val now = device.now
            Stat("RAM", now?.let { "${(it.ram.fraction * 100).toInt()}%" } ?: "—", Modifier.weight(1f))
            Stat("TEMP", now?.battery?.temperatureC?.let { "${it.toInt()}°C" } ?: "—", Modifier.weight(1f))
            Stat("PING", ping?.let { "${it}ms" } ?: "—", Modifier.weight(1f))
        }
    }

    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text("Izinkan panel dalam game") },
            text = { Text("Aktifkan \"Tampil di atas aplikasi lain\" agar panel muncul otomatis.") },
            confirmButton = {
                TextButton(onClick = {
                    asking = false
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
                    )
                }) { Text("Izinkan") }
            },
            dismissButton = {
                TextButton(onClick = {
                    asking = false
                    launch()
                }) { Text("Main tanpa panel") }
            },
        )
    }
}

@Composable
private fun Chip(label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxSize().padding(1.dp).clip(RoundedCornerShape(7.dp))
            .background(if (on) Color.Black else Color(0x0F000000)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (on) Color.White else Color.Black, fontSize = 7.sp, fontWeight = FontWeight.Black, maxLines = 1) }
}

@Composable
private fun Tag(label: String, dark: Boolean = false) {
    Text(
        label,
        Modifier.clip(RoundedCornerShape(6.dp)).background(if (dark) Color.Black else Color(0x12000000))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        color = if (dark) Color.White else Color.Black,
        fontSize = 8.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
    )
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 8.sp, color = Color.Gray)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Black)
    }
}
