package app.pfanne.tv

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** What Spotify plays on the TV. */
data class Music(val title: String, val artist: String, val cover: ImageBitmap?, val coverUri: String?, val playing: Boolean, val canSkip: Boolean)

/**
 * Android tells what plays only to apps with access to notifications. This service is that access
 * and nothing more: it hangs up at once, so that no notification ever reaches Pfanne.
 */
class MusicAccess : NotificationListenerService() {
    override fun onListenerConnected() {
        runCatching { requestUnbind() }
    }

    companion object {
        fun component(context: Context) = ComponentName(context, MusicAccess::class.java)

        fun granted(context: Context): Boolean =
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty().split(':')
                .any { ComponentName.unflattenFromString(it) == component(context) }
    }
}

/** Follows Spotify's player while the start page is in front. Main thread only. */
class MusicSource(private val context: Context, private val changed: (Music?) -> Unit) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private var controller: MediaController? = null
    private var coverOf: Bitmap? = null
    private var cover: ImageBitmap? = null
    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = tell()
        override fun onMetadataChanged(metadata: MediaMetadata?) = tell()
        override fun onSessionDestroyed() = follow(null)
    }

    /** Looks for the player; cheap enough for every second. */
    fun look() {
        val found = runCatching { manager?.getActiveSessions(MusicAccess.component(context)) }.getOrNull().orEmpty().firstOrNull { it.packageName in PLAYERS }
        if (found?.sessionToken != controller?.sessionToken) follow(found)
    }

    fun stop() {
        controller?.unregisterCallback(callback)
        controller = null
    }

    private fun follow(next: MediaController?) {
        controller?.unregisterCallback(callback)
        controller = next
        next?.registerCallback(callback)
        tell()
    }

    private fun tell() = changed(controller?.let(::read))

    private fun read(from: MediaController): Music? {
        val state = from.playbackState ?: return null
        val playing = when (state.state) {
            PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING, PlaybackState.STATE_SKIPPING_TO_NEXT, PlaybackState.STATE_SKIPPING_TO_PREVIOUS -> true
            PlaybackState.STATE_PAUSED -> false
            else -> return null
        }
        val data = from.metadata ?: return null
        fun text(vararg keys: String) = keys.firstNotNullOfOrNull { key -> data.getText(key)?.toString()?.trim()?.takeIf { it.isNotEmpty() } }
        val title = text(MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: return null
        val picture = listOf(MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            .firstNotNullOfOrNull { data.getBitmap(it) }
        if (picture !== coverOf) {
            coverOf = picture
            cover = picture?.let { runCatching { small(it).asImageBitmap() }.getOrNull() }
        }
        return Music(
            title, text(MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE).orEmpty(),
            cover, text(MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI),
            playing, state.actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L
        )
    }

    private fun small(picture: Bitmap): Bitmap {
        val side = minOf(picture.width, picture.height)
        val square = Bitmap.createBitmap(picture, (picture.width - side) / 2, (picture.height - side) / 2, side, side)
        return if (side <= COVER_PX) square else Bitmap.createScaledBitmap(square, COVER_PX, COVER_PX, true)
    }

    fun playOrPause() = controller?.let { if (read(it)?.playing == true) it.transportControls.pause() else it.transportControls.play() }

    fun next() = controller?.transportControls?.skipToNext()

    val packageName: String? get() = controller?.packageName

    companion object {
        val PLAYERS = setOf("com.spotify.tv.android", "com.spotify.music")
        private const val COVER_PX = 160
    }
}
