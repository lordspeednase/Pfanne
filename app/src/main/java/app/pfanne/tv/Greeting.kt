package app.pfanne.tv

import java.time.LocalDate
import java.time.LocalDateTime

/** The line above the clock: the day's occasion, else the time of day. */
object Greeting {
    fun of(now: LocalDateTime): String = occasion(now) ?: when (now.hour) {
        in 0..4 -> "Noch wach?"
        in 5..10 -> "Guten Morgen"
        in 11..17 -> "Guten Tag"
        else -> "Guten Abend"
    }

    private fun occasion(now: LocalDateTime): String? {
        val day = now.toLocalDate()
        val easter = easter(day.year)
        return when {
            day.monthValue == 12 && day.dayOfMonth == 31 -> "Guten Rutsch"
            day.monthValue == 1 && day.dayOfMonth == 1 -> "Frohes neues Jahr"
            day.monthValue == 12 && day.dayOfMonth in 24..26 -> "Frohe Weihnachten"
            day.monthValue == 12 && day.dayOfMonth == 6 -> "Schönen Nikolaus"
            day == easter || day == easter.plusDays(1) -> "Frohe Ostern"
            else -> null
        }
    }

    /** Easter Sunday (Gauss, Lichtenberg's version). */
    internal fun easter(year: Int): LocalDate {
        val k = year / 100
        val m = 15 + (3 * k + 3) / 4 - (8 * k + 13) / 25
        val s = 2 - (3 * k + 3) / 4
        val a = year % 19
        val d = (19 * a + m) % 30
        val r = (d + a / 11) / 29
        val og = 21 + d - r
        val sz = 7 - (year + year / 4 + s) % 7
        val oe = 7 - (og - sz) % 7
        return LocalDate.of(year, 3, 1).plusDays((og + oe - 1).toLong())
    }

    /** Whether the start page is light: by the weather's daylight where known, else from 7 to 18. */
    fun isDay(now: LocalDateTime, weather: Weather?, nowMs: Long): Boolean =
        weather?.takeIf { nowMs - it.atMs < Weather.STALE_MS }?.isDay ?: (now.hour in 7..17)
}
