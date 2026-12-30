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

@Composable
fun HomeScreen(vm: MainViewModel, settings: AppSettings, onSettings: () -> Unit, onPrepare: (String) -> Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }
    val games = remember(settings.addedGames, refresh) { context.loadGames(settings.addedGames) }
    var selected by rememberSaveable { mutableStateOf("") }
    val current = games.firstOrNull { it.packageName == selected } ?: games.firstOrNull()
    var adding by remember { mutableStateOf(false) }

    Stage {
        Image(painterResource(R.drawable.skel_home), null, Modifier.at(215, 55, 360, 375).alpha(0.75f))
        TopBar(0, onLogo = { }, onSettings = onSettings)

        LazyColumn(Modifier.at(38, 108, 270, 216), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(games, key = { it.packageName }) { game ->
                val on = game.packageName == current?.packageName
                Row(
                    Modifier.fillMaxWidth().height(64.dp).card(on).clickable { selected = game.packageName }.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GameIcon(game, 48)
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(game.name.uppercase(), fontSize = 13.sp, fontWeight = FontWeight.Black, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        Text(
                            if (game.manual) "Ditambahkan • tekan di sini untuk hapus" else "Game terpasang",
                            Modifier.clickable(enabled = game.manual) { vm.removeGame(game.packageName) },
                            fontSize = 9.sp, color = Color.Gray, maxLines = 1,
                        )
                    }
                    Text("›", fontSize = 22.sp)
                }
            }
        }

        Box(
            Modifier.at(38, 333, 270, 52).clickable { adding = true },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRoundRect(
                    Color.Black,
                    style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(14.dp.toPx()),
                )
            }
            Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("⊕", fontSize = 26.sp)
                Column(Modifier.padding(start = 14.dp)) {
                    Text("TAMBAH GAME", fontSize = 13.sp, fontWeight = FontWeight.Black)
                    Text("Tambahkan game favoritmu", fontSize = 9.sp, color = Color.Gray)
                }
            }
        }

        BigButton("START", 40, Modifier.at(390, 184, 318, 76)) {
            if (current == null) adding = true else onPrepare(current.packageName)
        }
        SessionCard(settings, Modifier.at(390, 336, 318, 56), vm::stopSession)
        Row(Modifier.at(400, 274, 298, 44)) {
            listOf("ϟ" to "PERFORMA", "✓" to "STABIL", "◎" to "RESPONSIF").forEach { (icon, label) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(icon, fontSize = 19.sp, fontWeight = FontWeight.Black)
                    Text(label, fontSize = 9.sp)
                }
            }
        }
    }

    if (adding) {
        val others = remember { context.loadOtherApps(games.map { it.packageName }.toSet()) }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Tambah game") },
            text = {
                LazyColumn(Modifier.height(220.dp)) {
                    items(others, key = { it.packageName }) { app ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                vm.addGame(app.packageName)
                                adding = false
                            }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GameIcon(app, 36)
                            Text(app.name, Modifier.padding(start = 12.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { adding = false }) { Text("Tutup") } },
        )
    }
}
