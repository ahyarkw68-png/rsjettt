package space.rsjettt.control.data

enum class Feature(val title: String, val description: String) {
    SMOOTH_UI("Smooth UI", "Transisi halus antarhalaman di aplikasi ini."),
    ANIMATION("Animation Control", "Animasi dekoratif seperti denyut neon dan latar bergerak."),
    TOUCH_MONITOR("Touch Response Monitor", "Area uji sentuh untuk melihat jeda dan laju event sentuhan di aplikasi ini."),
    GRAPHICS_PREF("Graphics Preference", "Terapkan preset tampilan pilihanmu pada aplikasi ini."),
    GAMING_DASHBOARD("Gaming Dashboard", "Catat riwayat sesi gaming saat menekan START."),
    NOTIFICATIONS("Notification Management", "Notifikasi status selama sesi aktif dari aplikasi ini."),
    BATTERY("Battery Monitor", "Pantau level, status, dan suhu baterai."),
    NETWORK("Network Monitor", "Pantau jenis koneksi dan lalu lintas data perangkat."),
}

enum class Preset(val label: String, val quality: Int, val blur: Boolean, val glow: Boolean, val ambient: Boolean) {
    SMOOTH("Smooth", 25, blur = false, glow = false, ambient = false),
    BALANCED("Balanced", 55, blur = true, glow = true, ambient = false),
    HIGH("High Quality", 90, blur = true, glow = true, ambient = true),
    CUSTOM("Custom", 55, blur = true, glow = true, ambient = false),
}

enum class Accent(val label: String, val argb: Long) {
    SILVER("Perak Metalik", 0xFFC3C9D3),
    ELECTRIC("Biru Elektrik", 0xFF1E8BFF),
    CYAN("Cyan", 0xFF00D4FF),
    INDIGO("Indigo", 0xFF6C63FF),
    ICE("Putih Es", 0xFFBFE3FF),
}

data class Visuals(val quality: Int, val blur: Boolean, val glow: Boolean, val ambient: Boolean)

data class AppSettings(
    val enabled: Set<Feature> = Feature.entries.toSet() - Feature.TOUCH_MONITOR - Feature.NOTIFICATIONS,
    val preset: Preset = Preset.BALANCED,
    val custom: Visuals = Visuals(55, blur = true, glow = true, ambient = false),
    val accent: Accent = Accent.SILVER,
    val animationIntensity: Float = 0.7f,
    val sessionStart: Long = 0L,
    val sessionStartBattery: Int = -1,
    val history: List<Session> = emptyList(),
    val addedGames: Set<String> = emptySet(),
) {
    fun has(feature: Feature) = feature in enabled

    val sessionActive get() = sessionStart > 0L

    /** Tampilan yang benar-benar dipakai. */
    val visuals: Visuals
        get() {
            val chosen = when {
                !has(Feature.GRAPHICS_PREF) -> Preset.BALANCED.visuals()
                preset == Preset.CUSTOM -> custom
                else -> preset.visuals()
            }
            return chosen.copy(ambient = chosen.ambient && has(Feature.ANIMATION) && animationIntensity > 0f)
        }

    private fun Preset.visuals() = Visuals(quality, blur, glow, ambient)
}
