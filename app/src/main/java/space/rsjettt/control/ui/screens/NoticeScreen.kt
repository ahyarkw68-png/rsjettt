package space.rsjettt.control.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import space.rsjettt.control.data.NoticeStore

@Composable
fun NoticeScreen() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(false) }
    var hidden by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        allowed = NoticeStore.allowed(context)
        onPauseOrDispose { }
    }
    @Composable
    fun action(label: String, onClick: () -> Unit) {
        Text(label, Modifier.clickable(onClick = onClick).padding(8.dp), fontWeight = FontWeight.Black, fontSize = 13.sp)
    }
    Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (!allowed) {
                action("IZINKAN AKSES NOTIFIKASI") {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            }
            action(if (hidden) "ISI: SEMBUNYI" else "ISI: TAMPIL") { hidden = !hidden }
            action("HAPUS SEMUA") { NoticeStore.items.clear() }
        }
        if (!allowed) {
            Text(
                "Bila tombol izin abu-abu: buka Info aplikasi jett Space, ketuk ⋮, pilih \"Izinkan setelan terbatas\".",
                fontSize = 11.sp, color = Color.Gray,
            )
        } else if (NoticeStore.items.isEmpty()) {
            Text("TIDAK ADA NOTIFIKASI", fontSize = 12.sp, color = Color.Gray)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(NoticeStore.items, key = { it.key }) { notice ->
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).card(false).padding(10.dp)) {
                    Text(notice.app.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Black)
                    Text(if (hidden) "Isi disembunyikan" else "${notice.title} — ${notice.text}", fontSize = 12.sp, maxLines = 3)
                }
            }
        }
    }
}
