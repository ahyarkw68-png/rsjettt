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

val Navy = Color(0xFFFAFAFA)
val NavyLight = Color(0xFFF0F0F0)
val Muted = Color(0xFF555555)
val Danger = Color(0xFF444444)
val Success = Color(0xFF111111)

data class Effects(val visuals: Visuals, val intensity: Float, val smooth: Boolean)

val LocalEffects = staticCompositionLocalOf {
    Effects(Visuals(55, blur = true, glow = true, ambient = false), 0.7f, smooth = true)
}

@Composable
fun SpaceTheme(settings: AppSettings, effects: Effects, content: @Composable () -> Unit) {
    val accent = Color(settings.accent.argb)
    val light = lightColorScheme(
        primary = accent,
        onPrimary = Color.White,
        secondary = accent,
        secondaryContainer = accent.copy(alpha = 0.22f),
        onSecondaryContainer = Color.Black,
        background = Navy,
        onBackground = Color.Black,
        surface = Navy,
        onSurface = Color.Black,
        surfaceVariant = NavyLight,
        onSurfaceVariant = Muted,
        surfaceContainerHigh = NavyLight,
        surfaceContainerHighest = Color(0xFFE4E4E4),
        outline = Color(0xFF777777),
        outlineVariant = Color(0xFFD0D0D0),
        error = Danger,
    )
    // Identitas jett Space: putih dengan tinta hitam.
    FormaTheme(colorScheme = FormaColorScheme(light = light, dark = darkColorScheme()), darkTheme = false) {
        CompositionLocalProvider(LocalEffects provides effects, content = content)
    }
}
