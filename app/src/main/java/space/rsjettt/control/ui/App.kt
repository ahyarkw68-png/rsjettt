package space.rsjettt.control.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import space.rsjettt.control.R
import space.rsjettt.control.data.Feature
import space.rsjettt.control.ui.components.LocalSky
import space.rsjettt.control.ui.screens.HomeScreen
import space.rsjettt.control.ui.screens.NoticeScreen
import space.rsjettt.control.ui.screens.PerformanceScreen
import space.rsjettt.control.ui.screens.PrepScreen
import space.rsjettt.control.ui.screens.SettingsScreen
import space.rsjettt.control.ui.theme.Effects
import space.rsjettt.control.ui.theme.SpaceTheme

private const val HOME = "home"
private const val SETTINGS = "settings"
private const val PERFORMANCE = "performance"
private const val NOTICES = "notices"

@Composable
fun RsjetttApp(vm: MainViewModel = viewModel()) {
    val loaded by vm.settings.collectAsStateWithLifecycle()
    val settings = loaded
    if (settings == null) {
        Box(Modifier.fillMaxSize().background(Color.White))
        return
    }
    val effects = Effects(settings.visuals, settings.animationIntensity, settings.has(Feature.SMOOTH_UI))
    // Isi: "home", "settings", "performance", atau nama paket game untuk layar persiapan.
    var page by rememberSaveable { mutableStateOf(HOME) }
    BackHandler(enabled = page != HOME) { page = HOME }

    SpaceTheme(settings, effects) {
        Surface(color = Color.White, contentColor = Color.Black) {
            Box(Modifier.fillMaxSize()) {
                Image(painterResource(R.drawable.bg), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                CompositionLocalProvider(LocalSky provides null) {
                    when (page) {
                        HOME -> HomeScreen(vm, settings, onSettings = { page = SETTINGS }) { page = it }
                        SETTINGS, PERFORMANCE, NOTICES -> Column(Modifier.fillMaxSize().padding(horizontal = 40.dp)) {
                            Row(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.spacedBy(24.dp)) {
                                listOf(HOME to "‹  KEMBALI", SETTINGS to "PENGATURAN", PERFORMANCE to "PERFORMA", NOTICES to "NOTIFIKASI MASUK")
                                    .forEach { (target, label) ->
                                        Text(
                                            label,
                                            Modifier.clickable { page = target }.padding(6.dp),
                                            color = if (page == target) MaterialTheme.colorScheme.primary else Color.Gray,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 14.sp,
                                        )
                                    }
                            }
                            if (page == NOTICES) {
                                NoticeScreen()
                            } else if (page == SETTINGS) {
                                SettingsScreen(vm, settings)
                            } else {
                                val device by vm.device.collectAsStateWithLifecycle()
                                PerformanceScreen(vm, settings, device)
                            }
                        }
                        else -> PrepScreen(vm, settings, page, onSettings = { page = SETTINGS }) { page = HOME }
                    }
                }
            }
        }
    }
}
