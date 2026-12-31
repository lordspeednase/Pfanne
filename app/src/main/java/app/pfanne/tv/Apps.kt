package app.pfanne.tv

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** An app to open. [id] is its activity, "package/class". */
class AppEntry(val id: String, val name: String, val icon: ImageBitmap?, val removable: Boolean) {
    val packageName: String get() = id.substringBefore('/')
}

object Apps {
    /** Known favourites for the first start, best first; what isn't installed is skipped. */
    private val POPULAR = listOf(
        "app.spiegelei.tv", "com.google.android.youtube.tv", "com.netflix.ninja", "com.amazon.amazonvideo.livingroom", "com.disney.disneyplus",
        "com.spotify.tv.android", "tv.twitch.android.app", "com.plexapp.android", "org.jellyfin.androidtv"
    )
    const val FIRST_FAVOURITES = 5
    private const val ICON_PX = 132

    /** Every app with a screen to open, by name; TV versions where an app has both. Slow: off the main thread. */
    fun load(context: Context): List<AppEntry> {
        val packages = context.packageManager
        fun query(category: String): List<ResolveInfo> =
            packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0)
        val tv = query(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val withTv = tv.map { it.activityInfo.packageName }.toSet()
        return (tv + query(Intent.CATEGORY_LAUNCHER).filter { it.activityInfo.packageName !in withTv })
            .filter { it.activityInfo.packageName != context.packageName }
            .distinctBy { it.activityInfo.packageName + it.activityInfo.name }
            .map { info ->
                val activity = info.activityInfo
                AppEntry(
                    id = ComponentName(activity.packageName, activity.name).flattenToString(),
                    name = info.loadLabel(packages).toString().trim().ifEmpty { activity.packageName },
                    icon = runCatching { draw(info.loadIcon(packages)).asImageBitmap() }.getOrNull(),
                    removable = activity.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM == 0
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    /** Fills the whole square, whatever mask this TV cuts icons with: the tile rounds the corners itself. */
    private fun draw(icon: Drawable): Bitmap {
        val bitmap = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (icon is AdaptiveIconDrawable) {
            // The visible part of an adaptive icon is 72 of its 108 units.
            val over = ICON_PX / 4
            for (layer in listOfNotNull(icon.background, icon.foreground)) {
                layer.setBounds(-over, -over, ICON_PX + over, ICON_PX + over)
                layer.draw(canvas)
            }
        } else {
            icon.setBounds(0, 0, ICON_PX, ICON_PX)
            icon.draw(canvas)
        }
        return bitmap
    }

    fun firstFavourites(ids: List<String>): List<String> {
        val popular = POPULAR.mapNotNull { name -> ids.firstOrNull { it.substringBefore('/') == name } }
        return (popular + ids.filterNot { it in popular }).take(if (popular.isEmpty()) FIRST_FAVOURITES else popular.size.coerceIn(3, FIRST_FAVOURITES))
    }

    /** [order] with [id] moved by one; at an end it stays. */
    fun moved(order: List<String>, id: String, by: Int): List<String> {
        val from = order.indexOf(id)
        val to = from + by
        if (from < 0 || to !in order.indices) return order
        return order.toMutableList().apply { add(to, removeAt(from)) }
    }

    fun open(context: Context, id: String): Boolean {
        val component = ComponentName.unflattenFromString(id) ?: return false
        val intent = Intent(Intent.ACTION_MAIN).setComponent(component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching { context.startActivity(intent) }
            .onFailure { Journal.note(context, "${component.packageName} lässt sich nicht öffnen: ${it.javaClass.simpleName}") }.isSuccess
    }

    fun showInfo(context: Context, app: AppEntry) = start(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.packageName, null)))

    @Suppress("DEPRECATION")
    fun uninstall(context: Context, app: AppEntry) = start(context, Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null)))

    /** The first of [actions] this TV has a page for. */
    fun openSettings(context: Context, vararg actions: String): Boolean = actions.any { start(context, Intent(it)) }

    private fun start(context: Context, intent: Intent): Boolean =
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
}

/** What Spiegelei says about itself (from its version 1.2.0; older ones say nothing). */
object Spiegelei {
    /** Whether an iPhone could mirror now; null if unknown. */
    fun ready(context: Context): Boolean? = runCatching {
        context.contentResolver.call(Uri.parse("content://app.spiegelei.tv.status"), "status", null, null)
            ?.takeIf { it.containsKey("ready") }?.getBoolean("ready")
    }.getOrNull()
}
