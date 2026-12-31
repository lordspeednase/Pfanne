package app.pfanne.tv

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/** A town the person chose for the weather. */
data class Place(val name: String, val region: String, val latitude: Double, val longitude: Double) {
    fun store(): String = JSONObject().put("name", name).put("region", region).put("lat", latitude).put("lon", longitude).toString()

    companion object {
        fun parse(text: String?): Place? = runCatching {
            JSONObject(text!!).let { Place(it.getString("name"), it.optString("region"), it.getDouble("lat"), it.getDouble("lon")) }
        }.getOrNull()
    }
}

enum class Sky(val text: String) {
    CLEAR("klar"), SUNNY("sonnig"), CLOUDY("bewölkt"), FOG("neblig"), RAIN("Regen"), SNOW("Schnee"), STORM("Gewitter")
}

data class Weather(val degrees: Int, val sky: Sky, val isDay: Boolean, val atMs: Long) {
    /** e.g. "−2°, klar", with a real minus sign. */
    val text: String get() = (if (degrees < 0) "−${-degrees}" else "$degrees") + "°, " + sky.text

    fun store(): String = JSONObject().put("t", degrees).put("sky", sky.name).put("day", isDay).put("at", atMs).toString()

    companion object {
        /** Older than this it is not shown any more. */
        const val STALE_MS = 3 * 60 * 60_000L
        const val REFRESH_MS = 30 * 60_000L

        fun parse(text: String?): Weather? = runCatching {
            JSONObject(text!!).let { Weather(it.getInt("t"), Sky.valueOf(it.getString("sky")), it.getBoolean("day"), it.getLong("at")) }
        }.getOrNull()

        /** The WMO weather codes Open-Meteo uses. */
        fun sky(code: Int, isDay: Boolean): Sky = when (code) {
            0, 1 -> if (isDay) Sky.SUNNY else Sky.CLEAR
            2, 3 -> Sky.CLOUDY
            45, 48 -> Sky.FOG
            in 71..77, 85, 86 -> Sky.SNOW
            in 95..99 -> Sky.STORM
            else -> Sky.RAIN
        }

        fun fromAnswer(json: String, nowMs: Long): Weather {
            val current = JSONObject(json).getJSONObject("current")
            val isDay = current.getInt("is_day") == 1
            return Weather(Math.round(current.getDouble("temperature_2m")).toInt(), sky(current.getInt("weather_code"), isDay), isDay, nowMs)
        }
    }
}

/** Open-Meteo (open-meteo.com, CC BY 4.0): free, without an account. It gets the place and nothing else. Blocking. */
object WeatherService {
    fun now(place: Place): Weather = Weather.fromAnswer(
        get(
            "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&current=temperature_2m,weather_code,is_day"
                .format(Locale.US, place.latitude, place.longitude)
        ),
        System.currentTimeMillis()
    )

    fun search(name: String): List<Place> =
        places(get("https://geocoding-api.open-meteo.com/v1/search?count=6&language=de&format=json&name=" + URLEncoder.encode(name.trim(), "UTF-8")))

    internal fun places(json: String): List<Place> {
        val results = JSONObject(json).optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).map { results.getJSONObject(it) }.map {
            // The district tells two towns of one name apart best.
            val region = listOf(it.optString("admin3").ifBlank { it.optString("admin2") }, it.optString("admin1"), it.optString("country"))
                .filter(String::isNotBlank).distinct()
            Place(it.getString("name"), region.take(2).joinToString(", "), it.getDouble("latitude"), it.getDouble("longitude"))
        }
    }

    private fun get(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("User-Agent", "Pfanne/${BuildConfig.VERSION_NAME}")
            if (connection.responseCode != 200) throw java.io.IOException("HTTP ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
