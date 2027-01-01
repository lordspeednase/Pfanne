package app.pfanne.tv

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** The pictures of recommended titles, from where the app that recommends them says. Kept in memory only. */
object Pictures {
    private const val WIDTH = 640
    private const val MAX_BYTES = 6 * 1024 * 1024
    private val kept = object : LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 2
    }

    fun ready(uri: String?): ImageBitmap? = uri?.let { kept.get(it) }

    /** Null if there is none to show. Blocking. */
    fun load(context: Context, uri: String?): ImageBitmap? {
        if (uri.isNullOrBlank()) return null
        kept.get(uri)?.let { return it }
        val picture = runCatching { decode(bytes(context, Uri.parse(uri)) ?: return null) }.getOrNull() ?: return null
        return picture.asImageBitmap().also { kept.put(uri, it) }
    }

    private fun bytes(context: Context, uri: Uri): ByteArray? = when (uri.scheme?.lowercase()) {
        "https" -> {
            val connection = URL(uri.toString()).openConnection() as HttpURLConnection
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            try {
                connection.inputStream.use { it.upTo(MAX_BYTES) }
            } finally {
                connection.disconnect()
            }
        }
        "content", "android.resource" -> context.contentResolver.openInputStream(uri)?.use { it.upTo(MAX_BYTES) }
        else -> null
    }

    private fun InputStream.upTo(most: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16_384)
        while (true) {
            val n = read(buffer)
            if (n < 0) return out.toByteArray()
            out.write(buffer, 0, n)
            if (out.size() > most) return null
        }
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
        val options = BitmapFactory.Options().apply {
            inSampleSize = generateSequence(1) { it * 2 }.first { size.outWidth / (it * 2) < WIDTH }
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }
}
