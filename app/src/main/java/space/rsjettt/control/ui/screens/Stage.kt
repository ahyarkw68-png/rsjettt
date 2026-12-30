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

/**
 * Panggung landscape berukuran tetap 800 x 451 dp (setengah dari desain 1600 x 903),
 * diskalakan agar pas di semua ukuran layar.
 */
@Composable
internal fun Stage(content: @Composable BoxScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val scale = minOf(constraints.maxWidth / 800f, constraints.maxHeight / 451f)
        CompositionLocalProvider(LocalDensity provides Density(scale, 1f)) {
            Box(Modifier.size(800.dp, 451.dp), content = content)
        }
    }
}

internal fun Modifier.at(x: Int, y: Int, width: Int, height: Int) = offset(x.dp, y.dp).size(width.dp, height.dp)

internal fun Modifier.card(selected: Boolean = false, radius: Int = 14): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    return clip(shape)
        .background(Color.White.copy(alpha = 0.9f))
        .border(if (selected) 1.5.dp else 1.dp, if (selected) Color.Black else Color(0x22000000), shape)
}

/** Logo, jam, refresh rate layar, dan tombol pengaturan. */
@Composable
internal fun BoxScope.TopBar(y: Int, onLogo: () -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    var time by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val format = SimpleDateFormat("HH:mm", Locale.US)
        while (true) {
            time = format.format(Date())
            delay(1_000)
        }
    }
    @Suppress("DEPRECATION")
    val hz = remember {
        context.getSystemService(android.view.WindowManager::class.java).defaultDisplay.refreshRate.toInt()
    }
    Image(painterResource(R.drawable.wordmark), "jett Space", Modifier.at(40, 22 + y, 214, 54).clickable(onClick = onLogo))
    Text(time, Modifier.offset(618.dp, (30 + y).dp), fontSize = 17.sp, fontWeight = FontWeight.Medium)
    Column(Modifier.offset(685.dp, (27 + y).dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("LAYAR Hz", fontSize = 7.sp)
        Text("$hz", fontSize = 17.sp, fontWeight = FontWeight.Black)
    }
    Box(
        Modifier.at(744, 23 + y, 36, 36).card(radius = 18).clickable(onClick = onSettings),
        contentAlignment = Alignment.Center,
    ) { Text("⚙", fontSize = 21.sp) }
}

/** Tombol hitam besar bergaya desain jett Space. */
@Composable
internal fun BigButton(label: String, size: Int, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier.clip(shape).background(Color(0xFF0A0A0A)).clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color.White, fontSize = size.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
        Box(
            Modifier.padding(start = 16.dp).size(40.dp).border(2.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text("▶", color = Color.White, fontSize = 17.sp) }
    }
}

@Composable
internal fun GameIcon(game: Game, size: Int) {
    val image = remember(game.packageName) { game.icon.toBitmap(160, 160).asImageBitmap() }
    Image(image, null, Modifier.size(size.dp).clip(RoundedCornerShape(10.dp)))
}
