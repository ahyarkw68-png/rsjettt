package space.rsjettt.control.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable

data class Game(val packageName: String, val name: String, val icon: Drawable, val manual: Boolean)

private val knownGames = setOf(
    "com.dts.freefireth", "com.dts.freefiremax", "com.mobile.legends",
    "com.activision.callofduty.shooter", "com.tencent.ig", "com.supercell.clashofclans",
)

/** Aplikasi yang punya ikon di launcher. Tidak membutuhkan izin QUERY_ALL_PACKAGES. */
private fun Context.launchable() = packageManager
    .queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
    .map { it.activityInfo.applicationInfo }
    .distinctBy { it.packageName }
    .filter { it.packageName != packageName }

private fun Context.toGame(info: ApplicationInfo, manual: Boolean) = Game(
    info.packageName,
    packageManager.getApplicationLabel(info).toString(),
    packageManager.getApplicationIcon(info),
    manual,
)

fun Context.loadGames(added: Set<String>): List<Game> = launchable().mapNotNull {
    val auto = it.category == ApplicationInfo.CATEGORY_GAME || it.packageName in knownGames
    if (auto || it.packageName in added) toGame(it, manual = !auto) else null
}.sortedBy { it.name.lowercase() }

fun Context.loadOtherApps(exclude: Set<String>): List<Game> =
    launchable().filter { it.packageName !in exclude }.map { toGame(it, true) }.sortedBy { it.name.lowercase() }

fun Context.launchPackage(packageName: String): Boolean {
    val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    return true
}
