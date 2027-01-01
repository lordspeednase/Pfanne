package app.pfanne.tv

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.media.tv.TvContract
import android.net.Uri

/** A title an app recommends, or that was started there. */
data class Title(
    val id: String, val packageName: String, val name: String, val detail: String, val picture: String?, val portrait: Boolean,
    /** How much of it was watched, 0 to 1; 0 if it wasn't started. */
    val watched: Float, val link: String
)

/** A row of Android's TV store, before it is decided what to show. */
data class TitleRow(
    val id: Long, val packageName: String, val title: String?, val episodeTitle: String? = null, val season: String? = null, val episode: String? = null,
    val poster: String? = null, val thumbnail: String? = null, val aspect: Int = TvContract.PreviewPrograms.ASPECT_RATIO_16_9, val link: String?,
    val channel: Long = 0, val weight: Int = 0, val position: Long = 0, val duration: Long = 0,
    /** Set for what Android calls "Watch next", when it was last watched. */
    val engagedAt: Long? = null, val visible: Boolean = true
)

/**
 * What apps hand to the TV's home screen: started titles ("Watch next") and recommendations
 * ("preview channels"). Android lets others read it with one permission, asked for on the TV. Only
 * the apps in [APPS] are shown; nobody is told what is looked at here.
 */
object Suggestions {
    const val PERMISSION = "android.permission.READ_TV_LISTINGS"
    val APPS = linkedMapOf("com.netflix.ninja" to "Netflix", "com.google.android.youtube.tv" to "YouTube", "com.disney.disneyplus" to "Disney+")
    const val MOST = 12
    private const val DAY_MS = 86_400_000L
    /** Apps leave old entries lying around for months. */
    private const val STARTED_KEPT_MS = 60 * DAY_MS
    private const val FINISHED = 0.95f

    fun allowed(context: Context) = context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** Everything readable, by app, and how many entries each app has in all. Slow: off the main thread. */
    class Found(val titles: Map<String, List<Title>>, val counts: Map<String, Int>)

    fun load(context: Context): Found {
        if (!allowed(context)) return Found(emptyMap(), emptyMap())
        val channels = query(context, TvContract.Channels.CONTENT_URI, CHANNEL_COLUMNS) { it.long(TvContract.Channels._ID) to it.text(TvContract.Channels.COLUMN_DISPLAY_NAME).orEmpty() }.toMap()
        val started = query(context, TvContract.WatchNextPrograms.CONTENT_URI, NEXT_COLUMNS) { it.row(started = true) }
        val previews = query(context, TvContract.PreviewPrograms.CONTENT_URI, PREVIEW_COLUMNS) { it.row(started = false) }
        val now = System.currentTimeMillis()
        return Found(
            APPS.keys.associateWith { app -> pick(started.filter { it.packageName == app }, previews.filter { it.packageName == app }, channels, now) },
            (started + previews).groupingBy { it.packageName }.eachCount()
        )
    }

    /** Other apps that would have something too, for the test page; null if there are none. */
    fun others(context: Context, found: Found?): String? = found?.counts.orEmpty().filterKeys { it !in APPS && it != context.packageName }
        .entries.sortedByDescending { it.value }.take(6)
        .joinToString { (app, count) ->
            val name = runCatching { context.packageManager.run { getApplicationLabel(getApplicationInfo(app, 0)).toString() } }.getOrDefault(app)
            "$name ($count)"
        }.takeIf { it.isNotEmpty() }?.let { "Auch etwas liefern würden: $it" }

    /** Started titles first, the latest in front; then one of each channel in turn. Each title once. */
    fun pick(started: List<TitleRow>, previews: List<TitleRow>, channels: Map<Long, String>, now: Long): List<Title> {
        val going = started
            .filter { it.visible && it.watched() < FINISHED && now - (it.engagedAt ?: 0) < STARTED_KEPT_MS }
            .sortedByDescending { it.engagedAt }
            .map { it.title(if (it.watched() > 0f) "Weiterschauen" else "Als Nächstes") }
        val rows = previews.filter { it.visible }.groupBy { it.channel }.toSortedMap()
            .map { (channel, programs) -> channels[channel].orEmpty() to programs.sortedByDescending { it.weight }.map { it.title(channels[channel].orEmpty()) } }
        // Trends and music are the same for everyone: behind all that is meant for this person.
        val (general, personal) = rows.partition { (name, _) -> GENERAL.any { it in name.lowercase() } }
        fun inTurn(of: List<Pair<String, List<Title?>>>) = (0 until (of.maxOfOrNull { it.second.size } ?: 0)).flatMap { i -> of.mapNotNull { it.second.getOrNull(i) } }
        return (going + inTurn(personal) + inTurn(general)).filterNotNull().distinctBy { it.name.lowercase() }.take(MOST)
    }

    private val GENERAL = listOf("trend", "musi")

    private fun TitleRow.watched() = if (position > 0 && duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f

    private fun TitleRow.title(fallback: String): Title? {
        val name = title?.trim().orEmpty().ifEmpty { episodeTitle?.trim().orEmpty() }
        if (name.isEmpty() || link.isNullOrBlank()) return null
        val number = listOfNotNull(season?.takeIf { it.isNotBlank() }?.let { "S$it" }, episode?.takeIf { it.isNotBlank() }?.let { "F$it" }).joinToString(" ")
        val part = listOf(number, episodeTitle?.trim().orEmpty().takeIf { it != name }.orEmpty()).filter { it.isNotEmpty() }.joinToString(" · ")
        // Wide pictures fit the cards; a poster is the second choice.
        val portraitPoster = aspect == TvContract.PreviewPrograms.ASPECT_RATIO_2_3 || aspect == MOVIE_POSTER || aspect == TvContract.PreviewPrograms.ASPECT_RATIO_1_1
        val wide = if (portraitPoster) thumbnail else null
        return Title(
            (if (engagedAt != null) "n" else "p") + id, packageName, name, part.ifEmpty { fallback }, wide ?: poster ?: thumbnail,
            portraitPoster && wide == null, watched(), link
        )
    }

    /** Opens it in the app it came from, and nowhere else. */
    fun open(context: Context, title: Title): Boolean = runCatching {
        val intent = safeIntent(title) ?: return false
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { Journal.note(context, "${title.packageName}: Titel lässt sich nicht öffnen: ${it.javaClass.simpleName}") }.isSuccess

    /** The link is another app's text: it may only start that app, and gets no rights from Pfanne. */
    private fun safeIntent(title: Title): Intent? {
        val intent = Intent.parseUri(title.link, Intent.URI_INTENT_SCHEME)
        intent.selector = null
        intent.component?.let { if (it.packageName != title.packageName) return null }
        intent.setPackage(title.packageName)
        intent.flags = intent.flags and (
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
        ).inv()
        return intent
    }

    // The TV's store rejects any selection from an app like this, and some TVs trip over "all columns".
    private fun <T> query(context: Context, uri: Uri, columns: Array<String>, read: (Cursor) -> T): List<T> = runCatching {
        context.contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
            buildList { while (cursor.moveToNext()) add(read(cursor)) }
        }.orEmpty()
    }.onFailure { Journal.note(context, "Empfehlungen nicht lesbar (${uri.lastPathSegment}): ${it.javaClass.simpleName}") }.getOrDefault(emptyList())

    private fun Cursor.index(column: String) = getColumnIndex(column).takeIf { it >= 0 && !isNull(it) }
    private fun Cursor.text(column: String) = index(column)?.let { getString(it) }
    private fun Cursor.long(column: String) = index(column)?.let { getLong(it) } ?: 0L
    private fun Cursor.int(column: String) = long(column).toInt()

    private fun Cursor.row(started: Boolean) = TitleRow(
        id = long("_id"), packageName = text(TvContract.PreviewPrograms.COLUMN_PACKAGE_NAME).orEmpty(), title = text(TvContract.PreviewPrograms.COLUMN_TITLE),
        episodeTitle = text(TvContract.PreviewPrograms.COLUMN_EPISODE_TITLE), season = text(TvContract.PreviewPrograms.COLUMN_SEASON_DISPLAY_NUMBER),
        episode = text(TvContract.PreviewPrograms.COLUMN_EPISODE_DISPLAY_NUMBER), poster = text(TvContract.PreviewPrograms.COLUMN_POSTER_ART_URI),
        thumbnail = text(TvContract.PreviewPrograms.COLUMN_THUMBNAIL_URI), aspect = int(TvContract.PreviewPrograms.COLUMN_POSTER_ART_ASPECT_RATIO),
        link = text(TvContract.PreviewPrograms.COLUMN_INTENT_URI), channel = if (started) 0 else long(TvContract.PreviewPrograms.COLUMN_CHANNEL_ID),
        weight = if (started) 0 else int(TvContract.PreviewPrograms.COLUMN_WEIGHT), position = long(TvContract.PreviewPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS),
        duration = long(TvContract.PreviewPrograms.COLUMN_DURATION_MILLIS),
        engagedAt = if (started) long(TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS) else null,
        // 0 once the person removed it from Google TV.
        visible = index(TvContract.PreviewPrograms.COLUMN_BROWSABLE)?.let { getInt(it) != 0 } ?: true
    )

    /** TvContract.PreviewPrograms.ASPECT_RATIO_MOVIE_POSTER, in Android's code since 8.0. */
    private const val MOVIE_POSTER = 5
    private val CHANNEL_COLUMNS = arrayOf(TvContract.Channels._ID, TvContract.Channels.COLUMN_DISPLAY_NAME)
    private val COMMON = arrayOf(
        "_id", TvContract.PreviewPrograms.COLUMN_PACKAGE_NAME, TvContract.PreviewPrograms.COLUMN_TITLE, TvContract.PreviewPrograms.COLUMN_EPISODE_TITLE,
        TvContract.PreviewPrograms.COLUMN_SEASON_DISPLAY_NUMBER, TvContract.PreviewPrograms.COLUMN_EPISODE_DISPLAY_NUMBER,
        TvContract.PreviewPrograms.COLUMN_POSTER_ART_URI, TvContract.PreviewPrograms.COLUMN_THUMBNAIL_URI, TvContract.PreviewPrograms.COLUMN_POSTER_ART_ASPECT_RATIO,
        TvContract.PreviewPrograms.COLUMN_INTENT_URI, TvContract.PreviewPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS, TvContract.PreviewPrograms.COLUMN_DURATION_MILLIS,
        TvContract.PreviewPrograms.COLUMN_BROWSABLE
    )
    private val NEXT_COLUMNS = COMMON + TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS
    private val PREVIEW_COLUMNS = COMMON + arrayOf(TvContract.PreviewPrograms.COLUMN_CHANNEL_ID, TvContract.PreviewPrograms.COLUMN_WEIGHT)
}
