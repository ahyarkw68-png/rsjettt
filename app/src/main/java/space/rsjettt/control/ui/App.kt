package space.rsjettt.control.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import space.rsjettt.control.overlay.OverlayService
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.skydoves.cloudy.rememberSky
import com.skydoves.cloudy.sky
import space.rsjettt.control.data.Feature
import space.rsjettt.control.ui.components.LocalSky
import space.rsjettt.control.ui.components.SpaceBackground
import space.rsjettt.control.ui.components.SpaceIcons
import space.rsjettt.control.ui.screens.GameScreen
import space.rsjettt.control.ui.screens.HomeScreen
import space.rsjettt.control.ui.screens.GraphicsScreen
import space.rsjettt.control.ui.screens.PerformanceScreen
import space.rsjettt.control.ui.screens.SettingsScreen
import space.rsjettt.control.ui.theme.Effects
import space.rsjettt.control.ui.theme.Navy
import space.rsjettt.control.ui.theme.SpaceTheme

private enum class Page(val label: String, val icon: ImageVector, val inNavigation: Boolean = true) {
    HOME("Home", SpaceIcons.Dashboard),
    GAME("Game", SpaceIcons.Game),
    PERFORMA("Performa", SpaceIcons.Performance),
    SETTING("Setting", SpaceIcons.Settings),
    GRAPHICS("Graphics", SpaceIcons.Graphics, inNavigation = false),
}

@Composable
fun RsjetttApp(vm: MainViewModel = viewModel()) {
    val loaded by vm.settings.collectAsStateWithLifecycle()
    val settings = loaded
    if (settings == null) {
        Box(Modifier.fillMaxSize().background(Navy))
        return
    }
    val effects = Effects(settings.visuals, settings.animationIntensity, settings.has(Feature.SMOOTH_UI))
    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    BackHandler(enabled = page != Page.HOME) { page = Page.HOME }

    val context = LocalContext.current
    LaunchedEffect(settings.accent) { OverlayService.setInk(context, settings.accent.argb.toInt()) }

    SpaceTheme(settings, effects) {
        val sky = rememberSky()
        val pageState = rememberSaveableStateHolder()
        Surface(color = Navy, contentColor = Color.White) {
            Box(Modifier.fillMaxSize()) {
                SpaceBackground(Modifier.fillMaxSize().sky(sky))
                CompositionLocalProvider(LocalSky provides sky) {
                    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                        val wide = maxWidth > maxHeight

                        val content: @Composable (Modifier) -> Unit = { modifier ->
                            AnimatedContent(
                                targetState = page,
                                modifier = modifier,
                                transitionSpec = {
                                    if (effects.smooth && effects.intensity > 0f) {
                                        val millis = (150 + 250 * effects.intensity).toInt()
                                        (fadeIn(tween(millis)) + slideInVertically(tween(millis)) { it / 16 }) togetherWith
                                            fadeOut(tween(millis / 2))
                                    } else {
                                        EnterTransition.None togetherWith ExitTransition.None
                                    }
                                },
                                label = "page",
                            ) { target ->
                                pageState.SaveableStateProvider(target.name) {
                                    // Data perangkat hanya dikumpulkan di halaman yang menampilkannya.
                                    when (target) {
                                        Page.HOME -> {
                                            val device by vm.device.collectAsStateWithLifecycle()
                                            HomeScreen(
                                                vm, settings, device,
                                                onGames = { page = Page.GAME },
                                                onPerforma = { page = Page.PERFORMA },
                                                onSetting = { page = Page.SETTING },
                                            )
                                        }
                                        Page.GAME -> GameScreen(vm, settings)
                                        Page.PERFORMA -> {
                                            val device by vm.device.collectAsStateWithLifecycle()
                                            PerformanceScreen(vm, settings, device)
                                        }
                                        Page.SETTING -> SettingsScreen(vm, settings) { page = Page.GRAPHICS }
                                        Page.GRAPHICS -> GraphicsScreen(vm, settings) { page = Page.SETTING }
                                    }
                                }
                            }
                        }

                        val barColor = Color.Black.copy(alpha = 0.92f)
                        if (wide) {
                            Row(Modifier.fillMaxSize()) {
                                NavigationRail(containerColor = barColor) {
                                    Page.entries.filter { it.inNavigation }.forEach {
                                        NavigationRailItem(
                                            selected = page == it,
                                            onClick = { page = it },
                                            icon = { Icon(it.icon, it.label) },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = Color.Black,
                                                indicatorColor = MaterialTheme.colorScheme.primary,
                                            ),
                                        )
                                    }
                                }
                                content(Modifier.weight(1f))
                            }
                        } else {
                            Column(Modifier.fillMaxSize()) {
                                content(Modifier.weight(1f))
                                NavigationBar(containerColor = barColor, tonalElevation = 0.dp) {
                                    Page.entries.filter { it.inNavigation }.forEach {
                                        NavigationBarItem(
                                            selected = page == it,
                                            onClick = { page = it },
                                            icon = { Icon(it.icon, null) },
                                            label = { Text(it.label, maxLines = 1) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = Color.Black,
                                                selectedTextColor = Color.White,
                                                indicatorColor = MaterialTheme.colorScheme.primary,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
