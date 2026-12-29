package space.rsjettt.control.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import space.rsjettt.control.R

@Composable
fun Logo() {
    Image(painterResource(R.drawable.logo), "Logo jettt space", Modifier.size(220.dp))
}

/** Tombol utama: pil putih penuh; menjadi garis tepi saat sesi aktif. */
@Composable
fun StartButton(active: Boolean, onClick: () -> Unit) {
    val shape = CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp)
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .background(if (active) Color.Transparent else accent)
            .border(1.5.dp, accent, shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (active) "AKHIRI SESI  ■" else "MULAI SESI  →",
            color = if (active) Color.White else Color.Black,
            fontSize = 17.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
        )
    }
}
