package space.rsjettt.control.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import space.rsjettt.control.R
import space.rsjettt.control.data.playLaunchSound
import space.rsjettt.control.overlay.OverlayService

/** Tengkorak petir melesat melintasi layar sebelum game dibuka. Ketuk untuk melewati. */
@Composable
fun LaunchOverlay(gameName: String, onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        if (OverlayService.style(context).getBoolean(OverlayService.KEY_SOUND, true)) playLaunchSound()
        progress.animateTo(1f, tween(2_200, easing = LinearEasing))
        onDone()
    }
    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.White).clickable(onClick = onDone)) {
            Image(painterResource(R.drawable.bg), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Image(
                painterResource(R.drawable.skel_bolt),
                null,
                Modifier.align(Alignment.Center).fillMaxHeight(0.62f).graphicsLayer {
                    val p = progress.value
                    val enter = (p / 0.3f).coerceAtMost(1f)
                    val leave = ((p - 0.75f) / 0.25f).coerceAtLeast(0f)
                    val slow = 1f - (1f - enter) * (1f - enter)
                    val shake = if (p in 0.3f..0.75f) kotlin.math.sin(p * 150f) * 3.dp.toPx() else 0f
                    // Masuk dari kiri bawah, berhenti di tengah, lalu melesat ke kanan atas.
                    translationX = (slow - 1f) * 600.dp.toPx() + leave * leave * 700.dp.toPx() + shake
                    translationY = (1f - slow) * 300.dp.toPx() - leave * leave * 350.dp.toPx()
                    val scale = 1f + 0.15f * p + 0.5f * leave
                    scaleX = scale
                    scaleY = scale
                },
            )
            Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(gameName.uppercase(), color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                Canvas(Modifier.padding(top = 8.dp).width(220.dp).height(3.dp)) {
                    drawRect(Color.Black.copy(alpha = 0.12f))
                    drawRect(Color.Black, size = Size(size.width * progress.value, size.height))
                }
            }
        }
    }
}
