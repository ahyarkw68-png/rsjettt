package space.rsjettt.control.data

import java.util.Locale

fun formatBytes(bytes: Long): String {
    val units = listOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.coerceAtLeast(0L).toDouble()
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return if (unit == 0) "${value.toLong()} B" else String.format(Locale.US, "%.1f %s", value, units[unit])
}

fun formatDuration(millis: Long): String {
    val total = millis.coerceAtLeast(0L) / 1000
    return String.format(Locale.US, "%02d:%02d:%02d", total / 3600, total % 3600 / 60, total % 60)
}
