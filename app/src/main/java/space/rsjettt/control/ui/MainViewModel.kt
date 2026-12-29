package space.rsjettt.control.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import space.rsjettt.control.data.Accent
import space.rsjettt.control.data.AppSettings
import space.rsjettt.control.data.DeviceMonitor
import space.rsjettt.control.data.DeviceSnapshot
import space.rsjettt.control.data.Feature
import space.rsjettt.control.data.Preset
import space.rsjettt.control.data.SessionNotifier
import space.rsjettt.control.data.SettingsRepository
import space.rsjettt.control.data.Visuals
import space.rsjettt.control.overlay.OverlayService

data class Sample(val ramPercent: Float, val temperatureC: Float?)

data class DeviceState(val now: DeviceSnapshot? = null, val samples: List<Sample> = emptyList())

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = SettingsRepository(app)
    private val monitor = DeviceMonitor(app)
    private var samples = emptyList<Sample>()

    val hasTouchscreen = monitor.hasTouchscreen
    val hasBattery = monitor.battery().present

    /** null selama DataStore belum selesai dibaca. */
    val settings = repository.settings
        .map<AppSettings, AppSettings?> { it }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Hanya berjalan saat UI terlihat, sehingga hemat baterai. */
    val device = flow {
        while (true) {
            val snapshot = monitor.read()
            samples = (samples + Sample(snapshot.ram.fraction * 100f, snapshot.battery.temperatureC)).takeLast(60)
            emit(DeviceState(snapshot, samples))
            delay(2_000)
        }
    }.flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DeviceState())

    init {
        // Notifikasi selalu mengikuti status sesi dan saklar notifikasi.
        viewModelScope.launch {
            repository.settings
                .map { if (it.sessionActive && it.has(Feature.NOTIFICATIONS)) it.sessionStart else 0L }
                .distinctUntilChanged()
                .onEach { start ->
                    if (start > 0) SessionNotifier.show(getApplication(), start)
                    else SessionNotifier.cancel(getApplication())
                }
                .launchIn(this)
        }
    }

    fun refreshNotification() {
        val s = settings.value ?: return
        if (s.sessionActive && s.has(Feature.NOTIFICATIONS)) SessionNotifier.show(getApplication(), s.sessionStart)
    }

    private fun update(block: suspend SettingsRepository.() -> Unit) {
        viewModelScope.launch { repository.block() }
    }

    fun setFeature(feature: Feature, on: Boolean) = update { setFeature(feature, on) }
    fun setPreset(preset: Preset) = update { setPreset(preset) }
    fun setCustom(visuals: Visuals) = update { setCustom(visuals) }
    fun resetGraphics() = update { resetGraphics() }
    fun setAccent(accent: Accent) = update { setAccent(accent) }
    fun setIntensity(value: Float) = update { setIntensity(value) }
    fun startSession() = update { startSession(System.currentTimeMillis(), monitor.battery().percent ?: -1) }
    fun stopSession() {
        val record = settings.value?.has(Feature.GAMING_DASHBOARD) == true
        OverlayService.stop(getApplication())
        update { stopSession(System.currentTimeMillis(), monitor.battery().percent ?: -1, record) }
    }
    fun addGame(name: String) = update { addGame(name) }
    fun removeGame(name: String) = update { removeGame(name) }
    fun clearHistory() = update { clearHistory() }
    fun resetAll() {
        OverlayService.stop(getApplication())
        update { resetAll() }
    }
}
