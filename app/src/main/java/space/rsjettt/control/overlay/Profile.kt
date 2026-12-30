package space.rsjettt.control.overlay

import android.app.NotificationManager
import android.content.Context

/** Profil per game. Hanya memakai setelan Android biasa; game tidak disentuh. */
enum class Profile(val label: String, val highRefresh: Boolean, val keepAwake: Boolean, val filter: Int?, val brightness: Int?) {
    PERFORMA("PERFORMA", true, true, NotificationManager.INTERRUPTION_FILTER_PRIORITY, null),
    STABIL("STABIL", false, true, NotificationManager.INTERRUPTION_FILTER_PRIORITY, null),
    RESPONSIF("RESPONSIF", true, false, null, null),
    HEMAT("HEMAT", false, false, null, 100);

    companion object {
        fun of(context: Context, game: String): Profile {
            val name = OverlayService.style(context).getString("profile_$game", null)
            return entries.firstOrNull { it.name == name } ?: PERFORMA
        }

        fun save(context: Context, game: String, profile: Profile) =
            OverlayService.style(context).edit().putString("profile_$game", profile.name).apply()
    }
}
