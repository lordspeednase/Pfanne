package app.pfanne.tv

import android.content.Context
import android.os.Build
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater

/** Everything the tests found, as text (for adb and logcat) and as one QR code (for a photo). */
object Report {
    fun text(context: Context): String = (head(context) + "" + "ABLAUF" + Journal.lines(context)).joinToString("\n")

    private fun head(context: Context): List<String> {
        val store = Store(context)
        val inputs = Inputs(context)
        val open = context.packageManager.resolveActivity(
            android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME),
            android.content.pm.PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo
        fun yes(value: Boolean) = if (value) "ja" else "nein"
        return listOf(
            "PFANNE PROTOKOLL",
            "Pfanne ${BuildConfig.VERSION_NAME} · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.DISPLAY}",
            "Bedienungshilfe: eingeschaltet ${yes(SelfRepair.switchedOn(context))}, läuft ${yes(HomeService.running != null)}",
            "Selbstreparatur: erlaubt ${yes(SelfRepair.possible(context))}, an ${yes(store.selfRepair)}, bisher ${store.repairs}",
            "Pfanne an ${yes(store.enabled)}, Google TV auffangen ${yes(store.catchGoogle)}, gelernte Taste ${store.taughtKey}",
            "Startbildschirm laut Android: ${open?.let { "${it.packageName}/${it.name}" } ?: "keiner"}",
            "Andere Startbildschirme: ${HomeService.homes(context).joinToString { it.flattenToShortString() }.ifEmpty { "keine" }}",
            "Empfehlungen: " + (if (!Suggestions.allowed(context)) "nicht erlaubt" else runCatching { Suggestions.load(context) }.getOrNull()?.let { found ->
                (Suggestions.APPS.entries.map { (app, name) -> "$name ${found.titles[app]?.size ?: 0}" } + "roh: " + found.counts.entries.joinToString { "${it.key} ${it.value}" })
                    .joinToString(" · ")
            }.orEmpty()),
            "Spotify-Karte: erlaubt ${yes(MusicAccess.granted(context))}, an ${yes(store.showMusic)}",
            "Eingänge (${if (inputs.available) "lesbar" else "kein TV-Dienst"}):"
        ) + inputs.list().map { "- ${it.name} · ${it.kind} · ${it.signal} · Gerät ${yes(it.isDevice)} · ${it.id}" }
    }

    /** The dark modules, [size] by [size], without the white margin. */
    class Modules(val size: Int, private val dark: BooleanArray) {
        operator fun get(x: Int, y: Int): Boolean = dark[y * size + x]
    }

    fun modules(text: String): Modules {
        val matrix = Encoder.encode(code(text), ErrorCorrectionLevel.M).matrix
        return Modules(matrix.width, BooleanArray(matrix.width * matrix.height) { matrix[it % matrix.width, it / matrix.width].toInt() == 1 })
    }

    const val PREFIX = "PFANNE1:"
    /** QR version 30 at level M, as Spiegelei's log: a phone's photo shows it well. */
    private const val MAX_CHARS = 1_950
    private const val DIGITS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:"

    /** The report deflated in Base45 (RFC 9285), without its oldest events if it is too long. */
    fun code(text: String): String {
        val lines = text.lines()
        val start = lines.indexOf("ABLAUF").let { if (it < 0) lines.size else it + 1 }
        val head = lines.take(start)
        var events = lines.drop(start)
        while (true) {
            val code = PREFIX + base45(deflate((head + events).joinToString("\n")))
            if (code.length <= MAX_CHARS) return code
            if (events.isEmpty()) return PREFIX + base45(deflate(text.take(1_000)))
            events = events.drop((events.size / 8).coerceAtLeast(1))
        }
    }

    private fun deflate(text: String): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(text.toByteArray())
        deflater.finish()
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(4_096)
        while (!deflater.finished()) out.write(buffer, 0, deflater.deflate(buffer))
        deflater.end()
        return out.toByteArray()
    }

    internal fun base45(bytes: ByteArray): String = buildString(bytes.size * 3 / 2 + 2) {
        for (i in bytes.indices step 2) {
            val first = bytes[i].toInt() and 0xFF
            if (i + 1 < bytes.size) {
                val n = first * 256 + (bytes[i + 1].toInt() and 0xFF)
                append(DIGITS[n % 45]).append(DIGITS[n / 45 % 45]).append(DIGITS[n / 2_025])
            } else {
                append(DIGITS[first % 45]).append(DIGITS[first / 45])
            }
        }
    }
}
