package app.pfanne.tv

import android.content.Context
import android.view.KeyEvent
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Pfanne's settings and what the tests have found. */
class Store(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("pfanne", Context.MODE_PRIVATE)

    /** Off: Home belongs to Google TV again. */
    var enabled: Boolean
        get() = preferences.getBoolean("enabled", true)
        set(value) = preferences.edit().putBoolean("enabled", value).apply()

    var selfRepair: Boolean
        get() = preferences.getBoolean("self_repair", true)
        set(value) = preferences.edit().putBoolean("self_repair", value).apply()

    /** Also step in when Google TV's home screen comes up by itself, e.g. as an app closes. */
    var catchGoogle: Boolean
        get() = preferences.getBoolean("catch_google", true)
        set(value) = preferences.edit().putBoolean("catch_google", value).apply()

    /** A key taught as Home, for remotes that send another one; 0 for none. */
    var taughtKey: Int
        get() = preferences.getInt("taught_key", 0)
        set(value) = preferences.edit().putInt("taught_key", value).apply()

    val homeKeys: Set<Int> get() = setOfNotNull(KeyEvent.KEYCODE_HOME, taughtKey.takeIf { it > 0 })

    var lastHomeAt: Long
        get() = preferences.getLong("last_home_at", 0)
        set(value) = preferences.edit().putLong("last_home_at", value).apply()

    var lastCatchAt: Long
        get() = preferences.getLong("last_catch_at", 0)
        set(value) = preferences.edit().putLong("last_catch_at", value).apply()

    var repairs: Int
        get() = preferences.getInt("repairs", 0)
        set(value) = preferences.edit().putInt("repairs", value).apply()

    var lastRepairAt: Long
        get() = preferences.getLong("last_repair_at", 0)
        set(value) = preferences.edit().putLong("last_repair_at", value).apply()
}

/**
 * What happened, newest last: in logcat (tag "Pfanne"), in a small file, and in the report. Only
 * Home keys, home screens, inputs and repairs are noted, never what else is pressed or watched.
 */
object Journal {
    private const val KEPT = 150
    private val time = SimpleDateFormat("dd.MM. HH:mm:ss", Locale.GERMANY)
    private var lines: ArrayDeque<String>? = null

    private fun file(context: Context) = File(context.applicationContext.filesDir, "journal.txt")

    @Synchronized
    private fun load(context: Context): ArrayDeque<String> = lines ?: ArrayDeque(
        runCatching { file(context).readLines() }.getOrDefault(emptyList()).takeLast(KEPT)
    ).also { lines = it }

    @Synchronized
    fun note(context: Context, text: String) {
        android.util.Log.i("Pfanne", text)
        val all = load(context)
        // The same again (a check every quarter of an hour) would push out what matters.
        if (all.lastOrNull()?.endsWith(" $text") == true) all.removeLast()
        all.addLast("${time.format(Date())} $text")
        while (all.size > KEPT) all.removeFirst()
        runCatching { file(context).writeText(all.joinToString("\n")) }
    }

    @Synchronized
    fun lines(context: Context): List<String> = load(context).toList()
}
