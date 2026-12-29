package space.rsjettt.control.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import dev.formaui.core.theme.FormaColorScheme
import dev.formaui.core.theme.FormaTheme
import space.rsjettt.control.data.AppSettings
import space.rsjettt.control.data.Visuals

val Navy = Color(0xFF04060B)
val NavyLight = Color(0xFF0D1220)
val Muted = Color(0xFF93A0B8)
val Danger = Color(0xFFFF6B81)
val Success = Color(0xFFFFFFFF)

data class Effects(val visuals: Visuals, val intensity: Float, val smooth: Boolean)

val LocalEffects = staticCompositionLocalOf {
    Effects(Visuals(55, blur = true, glow = true, ambient = false), 0.7f, smooth = true)
}

@Composable
fun SpaceTheme(settings: AppSettings, effects: Effects, content: @Composable () -> Unit) {
    val accent = Color(settings.accent.argb)
    val dark = darkColorScheme(
        primary = accent,
        onPrimary = Color.Black,
        secondary = accent,
        secondaryContainer = accent.copy(alpha = 0.22f),
        onSecondaryContainer = Color.White,
        background = Navy,
        onBackground = Color.White,
        surface = Navy,
        onSurface = Color.White,
        surfaceVariant = NavyLight,
        onSurfaceVariant = Muted,
        surfaceContainerHigh = NavyLight,
        surfaceContainerHighest = Color(0xFF161D30),
        outline = Color(0xFF5C6B8A),
        outlineVariant = Color(0xFF1F2A44),
        error = Danger,
    )
    // Aplikasi selalu gelap; skema terang hanya pelengkap.
    FormaTheme(colorScheme = FormaColorScheme(light = lightColorScheme(), dark = dark), darkTheme = true) {
        CompositionLocalProvider(LocalEffects provides effects, content = content)
    }
}
