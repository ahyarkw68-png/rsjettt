package space.rsjettt.control.data

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.mutableStateListOf

data class Notice(val key: String, val app: String, val title: String, val text: String, val time: Long)

/** Daftar notifikasi hanya disimpan di memori HP, tidak pernah dikirim ke mana pun. */
object NoticeStore {
    val items = mutableStateListOf<Notice>()

    fun allowed(context: Context): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        return enabled.contains(ComponentName(context, NoticeService::class.java).flattenToString())
    }
}

class NoticeService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName || sbn.isOngoing) return
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return
        val app = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
        }.getOrDefault(sbn.packageName)
        NoticeStore.items.removeAll { it.key == sbn.key }
        NoticeStore.items.add(0, Notice(sbn.key, app, title, text, sbn.postTime))
        while (NoticeStore.items.size > 30) NoticeStore.items.removeAt(NoticeStore.items.lastIndex)
    }

    override fun onListenerDisconnected() = NoticeStore.items.clear()
}
