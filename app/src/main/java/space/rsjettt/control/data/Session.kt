package space.rsjettt.control.data

/** Satu sesi gaming. Battery -1 berarti tidak diketahui. */
data class Session(val start: Long, val end: Long, val startBattery: Int, val endBattery: Int) {
    val durationMillis get() = (end - start).coerceAtLeast(0L)

    fun encode() = "$start,$end,$startBattery,$endBattery"

    companion object {
        const val MAX = 30

        fun decode(line: String): Session? {
            val parts = line.split(",")
            if (parts.size != 4) return null
            return Session(
                start = parts[0].toLongOrNull() ?: return null,
                end = parts[1].toLongOrNull() ?: return null,
                startBattery = parts[2].toIntOrNull() ?: return null,
                endBattery = parts[3].toIntOrNull() ?: return null,
            )
        }

        fun decodeAll(text: String) = text.lines().mapNotNull(::decode)
    }
}
