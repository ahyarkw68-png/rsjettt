package space.rsjettt.control.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(
    name = "rsjettt",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val preset = stringPreferencesKey("preset")
        val quality = intPreferencesKey("quality")
        val blur = booleanPreferencesKey("blur")
        val glow = booleanPreferencesKey("glow")
        val ambient = booleanPreferencesKey("ambient")
        val accent = stringPreferencesKey("accent")
        val intensity = floatPreferencesKey("intensity")
        val sessionStart = longPreferencesKey("session_start")
        val sessionBattery = intPreferencesKey("session_battery")
        val lastDuration = longPreferencesKey("last_duration")
        val history = stringPreferencesKey("history")
        val games = stringSetPreferencesKey("games")
        fun feature(f: Feature) = booleanPreferencesKey("feature_${f.name}")
    }

    val settings: Flow<AppSettings> = context.dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map(::read)

    private fun read(p: Preferences): AppSettings {
        val d = AppSettings()
        return AppSettings(
            enabled = Feature.entries.filter { p[Keys.feature(it)] ?: d.has(it) }.toSet(),
            preset = Preset.entries.firstOrNull { it.name == p[Keys.preset] } ?: d.preset,
            custom = Visuals(
                quality = p[Keys.quality] ?: d.custom.quality,
                blur = p[Keys.blur] ?: d.custom.blur,
                glow = p[Keys.glow] ?: d.custom.glow,
                ambient = p[Keys.ambient] ?: d.custom.ambient,
            ),
            accent = Accent.entries.firstOrNull { it.name == p[Keys.accent] } ?: d.accent,
            animationIntensity = p[Keys.intensity] ?: d.animationIntensity,
            sessionStart = p[Keys.sessionStart] ?: 0L,
            sessionStartBattery = p[Keys.sessionBattery] ?: -1,
            lastDuration = p[Keys.lastDuration] ?: 0L,
            history = Session.decodeAll(p[Keys.history].orEmpty()),
            addedGames = p[Keys.games].orEmpty(),
        )
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }

    suspend fun setFeature(feature: Feature, on: Boolean) = edit { it[Keys.feature(feature)] = on }

    suspend fun setPreset(preset: Preset) = edit { it[Keys.preset] = preset.name }

    suspend fun setCustom(v: Visuals) = edit {
        it[Keys.preset] = Preset.CUSTOM.name
        it[Keys.quality] = v.quality
        it[Keys.blur] = v.blur
        it[Keys.glow] = v.glow
        it[Keys.ambient] = v.ambient
    }

    suspend fun resetGraphics() = edit {
        listOf(Keys.preset, Keys.quality, Keys.blur, Keys.glow, Keys.ambient).forEach { key -> it.remove(key) }
    }

    suspend fun setAccent(accent: Accent) = edit { it[Keys.accent] = accent.name }

    suspend fun setIntensity(value: Float) = edit { it[Keys.intensity] = value }

    suspend fun startSession(now: Long, battery: Int) = edit {
        if ((it[Keys.sessionStart] ?: 0L) == 0L) {
            it[Keys.sessionStart] = now
            it[Keys.sessionBattery] = battery
        }
    }

    suspend fun stopSession(now: Long, battery: Int, record: Boolean) = edit {
        val start = it[Keys.sessionStart] ?: 0L
        if (start > 0L && record) {
            val session = Session(start, now, it[Keys.sessionBattery] ?: -1, battery)
            val all = listOf(session) + Session.decodeAll(it[Keys.history].orEmpty())
            it[Keys.history] = all.take(Session.MAX).joinToString("\n") { s -> s.encode() }
        }
        if (start > 0L) it[Keys.lastDuration] = (now - start).coerceAtLeast(0L)
        it.remove(Keys.sessionStart)
        it.remove(Keys.sessionBattery)
    }

    /** Sesi yang dimulai sebelum HP dinyalakan ulang sudah tidak berlaku. */
    suspend fun dropStaleSession(bootTime: Long) = edit {
        if ((it[Keys.sessionStart] ?: bootTime) < bootTime) {
            it.remove(Keys.sessionStart)
            it.remove(Keys.sessionBattery)
        }
    }

    suspend fun addGame(name: String) = edit { it[Keys.games] = it[Keys.games].orEmpty() + name }

    suspend fun removeGame(name: String) = edit { it[Keys.games] = it[Keys.games].orEmpty() - name }

    suspend fun clearHistory() = edit { it.remove(Keys.history) }

    suspend fun resetAll() = edit { it.clear() }
}
