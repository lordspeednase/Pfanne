package app.pfanne.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class StartPageTest {
    @Test
    fun greetingsFollowTheClockAndTheCalendar() {
        fun at(text: String) = Greeting.of(LocalDateTime.parse(text))
        assertEquals("Noch wach?", at("2027-02-03T04:59"))
        assertEquals("Guten Morgen", at("2027-02-03T05:00"))
        assertEquals("Guten Tag", at("2027-02-03T11:00"))
        assertEquals("Guten Abend", at("2027-02-03T18:00"))
        assertEquals("Guten Rutsch", at("2026-12-31T20:15"))
        assertEquals("Frohes neues Jahr", at("2027-01-01T00:42"))
        assertEquals("Frohe Weihnachten", at("2026-12-25T12:00"))
        assertEquals("Frohe Ostern", at("2027-03-29T12:00"))
        assertEquals("Guten Tag", at("2027-03-30T12:00"))
    }

    @Test
    fun easterIsWhereTheCalendarHasIt() {
        for ((year, day) in mapOf(2024 to "2024-03-31", 2025 to "2025-04-20", 2026 to "2026-04-05", 2027 to "2027-03-28", 2028 to "2028-04-16", 2038 to "2038-04-25")) {
            assertEquals(LocalDate.parse(day), Greeting.easter(year))
        }
    }

    @Test
    fun weatherIsReadShownAndKept() {
        val json = """{"latitude":48.1,"current":{"time":"2026-12-31T14:45","temperature_2m":-1.6,"weather_code":0,"is_day":0}}"""
        val weather = Weather.fromAnswer(json, 5)
        assertEquals("−2°, klar", weather.text)
        assertEquals(weather, Weather.parse(weather.store()))
        assertEquals("0°, sonnig", weather.copy(degrees = 0, sky = Weather.sky(1, true)).text)
        assertEquals(listOf(Sky.CLOUDY, Sky.FOG, Sky.RAIN, Sky.SNOW, Sky.SNOW, Sky.RAIN, Sky.STORM), listOf(3, 45, 61, 73, 86, 80, 95).map { Weather.sky(it, true) })
        assertNull(Weather.parse(null))
        assertNull(Weather.parse("kaputt"))
    }

    @Test
    fun placesComeWithTheirRegion() {
        val json = """{"results":[{"name":"Lörrach","latitude":47.61,"longitude":7.66,"admin1":"Baden-Württemberg","admin2":"Freiburg","admin3":"Landkreis Lörrach","country":"Deutschland"},{"name":"X","latitude":1,"longitude":2}]}"""
        val places = WeatherService.places(json)
        assertEquals("Landkreis Lörrach, Baden-Württemberg", places[0].region)
        assertEquals("", places[1].region)
        assertEquals(places[0], Place.parse(places[0].store()))
        assertTrue(WeatherService.places("{}").isEmpty())
    }

    @Test
    fun daylightDecidesAndTheClockHelpsOut() {
        val noon = LocalDateTime.parse("2027-01-05T12:00")
        val dark = Weather(1, Sky.CLEAR, false, 1_000)
        assertFalse(Greeting.isDay(noon, dark, 2_000))
        assertTrue(Greeting.isDay(noon, dark, 1_000 + Weather.STALE_MS))
        assertTrue(Greeting.isDay(noon, null, 0))
        assertFalse(Greeting.isDay(noon.withHour(18), null, 0))
    }

    @Test
    fun favouritesStartWithWhatPeopleKnowAndMoveByOne() {
        val ids = listOf("a.b/x", "com.google.android.youtube.tv/y", "c.d/z", "app.spiegelei.tv/m", "e.f/q")
        assertEquals(listOf("app.spiegelei.tv/m", "com.google.android.youtube.tv/y", "a.b/x"), Apps.firstFavourites(ids))
        assertEquals(emptyList<String>(), Apps.firstFavourites(emptyList()))
        val order = listOf("1", "2", "3")
        assertEquals(listOf("2", "1", "3"), Apps.moved(order, "2", -1))
        assertEquals(listOf("1", "3", "2"), Apps.moved(order, "2", 1))
        assertEquals(order, Apps.moved(order, "1", -1))
        assertEquals(order, Apps.moved(order, "3", 1))
        assertEquals(order, Apps.moved(order, "9", 1))
    }
}
