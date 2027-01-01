package app.pfanne.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionsTest {
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun row(id: Long, title: String?, channel: Long = 1, weight: Int = 0, link: String? = "intent:#Intent;end") =
        TitleRow(id, "app", title, link = link, channel = channel, weight = weight)

    @Test
    fun startedTitlesComeFirstAndOldOrFinishedOnesAreGone() {
        val started = listOf(
            row(1, "Halb").copy(engagedAt = now - 2 * day, position = 50, duration = 100, season = "2", episode = "4", episodeTitle = "Der Plan"),
            row(2, "Fast fertig").copy(engagedAt = now - day, position = 99, duration = 100),
            row(3, "Uralt").copy(engagedAt = now - 200 * day, position = 50, duration = 100),
            row(4, "Nächste Folge").copy(engagedAt = now - day),
            row(5, "Entfernt").copy(engagedAt = now, visible = false)
        )
        val titles = Suggestions.pick(started, listOf(row(9, "Neu"), row(10, "halb")), mapOf(1L to "Für dich"), now)
        assertEquals(listOf("Nächste Folge", "Halb", "Neu"), titles.map { it.name })
        assertEquals(listOf("Als Nächstes", "S2 F4 · Der Plan", "Für dich"), titles.map { it.detail })
        assertEquals(0.5f, titles[1].watched, 0.001f)
    }

    @Test
    fun channelsTakeTurnsAndTrendsComeLast() {
        val channels = mapOf(1L to "Trends", 2L to "Empfohlen", 3L to "Abos")
        val rows = listOf(row(1, "T1", 1), row(2, "E1", 2, 1), row(3, "E2", 2, 9), row(4, "A1", 3), row(5, null, 3), row(6, "ohne Link", 3, link = null))
        assertEquals(listOf("E2", "A1", "E1", "T1"), Suggestions.pick(emptyList(), rows, channels, now).map { it.name })
        assertEquals(Suggestions.MOST, Suggestions.pick(emptyList(), (1L..40L).map { row(it, "t$it") }, channels, now).size)
        assertTrue(Suggestions.pick(emptyList(), emptyList(), channels, now).isEmpty())
    }

    @Test
    fun widePicturesWinOverPosters() {
        fun one(aspect: Int, thumbnail: String?) = Suggestions.pick(emptyList(), listOf(row(1, "a").copy(aspect = aspect, poster = "p", thumbnail = thumbnail)), emptyMap(), now).single()
        assertEquals("p" to false, one(0, "t").let { it.picture to it.portrait })
        assertEquals("t" to false, one(4, "t").let { it.picture to it.portrait })
        assertEquals("p" to true, one(5, null).let { it.picture to it.portrait })
        assertNull(one(0, null).copy(picture = null).picture)
    }
}
