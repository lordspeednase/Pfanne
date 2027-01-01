package app.pfanne.tv.ui

import android.view.KeyEvent as NativeKeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pfanne.tv.Music
import app.pfanne.tv.Pictures
import app.pfanne.tv.Title
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What an app recommends, in the place of the clock and the pan while that app is in focus. */
@Composable
internal fun Shelf(name: String, clock: String, titles: List<Title>, enabled: Boolean, first: FocusRequester, onLeave: () -> Unit, onOpen: (Title) -> Unit) {
    val look = LocalLook.current
    Row(
        Modifier.fillMaxWidth().padding(start = 48.dp, end = 48.dp, top = 38.dp), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, color = look.ink, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.9).sp, fontFamily = InterDisplay, fontWeight = FontWeight.Bold)
        Text(clock, color = look.quiet, fontSize = 22.sp, lineHeight = 36.sp, letterSpacing = (-0.4).sp, fontFamily = InterDisplay, fontWeight = FontWeight.SemiBold)
    }
    val row = rememberLazyListState()
    LazyRow(
        state = row, modifier = Modifier.fillMaxWidth().offset(y = 74.dp), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(titles, key = { _, title -> title.id }) { index, title ->
            TitleCard(
                title, enabled, if (index == 0) Modifier.focusRequester(first) else Modifier, atStart = index == 0, atEnd = index == titles.lastIndex,
                onLeave = onLeave
            ) { onOpen(title) }
        }
    }
}

@Composable
private fun TitleCard(title: Title, enabled: Boolean, modifier: Modifier, atStart: Boolean, atEnd: Boolean, onLeave: () -> Unit, onOpen: () -> Unit) {
    val look = LocalLook.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(17.dp)
    val picture = rememberPicture(title.picture)
    Pressable(
        onClick = onOpen, enabled = enabled, label = "${title.name}, ${title.detail}", focusedScale = 1.04f, focusShape = shape, focusBorderColor = Color.Transparent,
        modifier = modifier.width(207.dp).shadow(if (focused) 14.dp else 0.dp, shape, clip = false).onFocusChanged { focused = it.isFocused },
        onKey = { event ->
            when (event.nativeKeyEvent.keyCode) {
                // Down and Back lead to the app the titles belong to, not to whatever tile is below.
                NativeKeyEvent.KEYCODE_DPAD_DOWN, NativeKeyEvent.KEYCODE_BACK -> {
                    if (event.type == KeyEventType.KeyUp) onLeave()
                    true
                }
                NativeKeyEvent.KEYCODE_DPAD_UP -> true
                NativeKeyEvent.KEYCODE_DPAD_LEFT -> atStart
                NativeKeyEvent.KEYCODE_DPAD_RIGHT -> atEnd
                else -> false
            }
        }
    ) {
        Column(Modifier.fillMaxWidth().background(if (focused) look.plate else look.card)) {
            Box(Modifier.fillMaxWidth().height(116.dp).background(look.fill), contentAlignment = Alignment.Center) {
                if (picture != null && title.portrait) {
                    // A tall poster whole, on a blurred copy of itself: a few pixels stretched wide.
                    Image(remember(picture) { blurred(picture) }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium)
                    Box(Modifier.fillMaxSize().background(Color(0x66000000)))
                    Image(picture, null, Modifier.fillMaxHeight(), contentScale = ContentScale.FillHeight)
                } else if (picture != null) {
                    Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Words(title.name.take(1), 34, look.quiet, FontWeight.Bold)
                }
                if (title.watched > 0f) {
                    Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color(0x80000000))) {
                        Box(Modifier.fillMaxWidth(title.watched).fillMaxHeight().background(Yolk))
                    }
                }
            }
            Column(Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                Words(title.name, 14, if (focused) look.onPlate else look.ink, FontWeight.SemiBold, line = 18)
                Words(title.detail, 12, if (focused) look.onPlate.copy(alpha = 0.72f) else look.quiet, line = 16)
            }
        }
    }
}

private fun blurred(picture: ImageBitmap): ImageBitmap {
    val source = android.graphics.Bitmap.createBitmap(12, 12, android.graphics.Bitmap.Config.ARGB_8888)
    android.graphics.Canvas(source).drawBitmap(
        picture.asAndroidBitmap(), null, android.graphics.Rect(0, 0, 12, 12), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
    )
    return source.asImageBitmap()
}

@Composable
private fun rememberPicture(uri: String?): ImageBitmap? {
    val context = LocalContext.current.applicationContext
    var picture by remember(uri) { mutableStateOf(Pictures.ready(uri)) }
    LaunchedEffect(uri) { if (picture == null) picture = withContext(Dispatchers.IO) { Pictures.load(context, uri) } }
    return picture
}

/** Spotify in the dock: cover, title, pause and next. */
@Composable
internal fun MusicCard(
    music: Music, enabled: Boolean, song: Modifier, pause: Modifier, next: Modifier, onOpen: () -> Unit, onPause: () -> Unit, onNext: () -> Unit
) {
    val look = LocalLook.current
    val cover = music.cover ?: rememberPicture(music.coverUri)
    Row(
        Modifier.clip(RoundedCornerShape(17.dp)).background(look.card).padding(4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        val shape = RoundedCornerShape(13.dp)
        Pressable(
            onClick = onOpen, enabled = enabled, modifier = song, label = "Spotify: ${music.title}, ${music.artist}", focusedScale = 1f, focusShape = shape,
            focusBorderColor = Color.Transparent
        ) { state ->
            Row(
                Modifier.height(36.dp).background(if (state.focused) look.plate else Color.Transparent).padding(end = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(Modifier.size(36.dp).clip(shape).background(look.fill), contentAlignment = Alignment.Center) {
                    if (cover != null) Image(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Icon(Icons.Note, null, tint = look.quiet, modifier = Modifier.size(18.dp))
                }
                Column(Modifier.widthIn(max = 170.dp)) {
                    Words(music.title, 13, if (state.focused) look.onPlate else look.ink, FontWeight.SemiBold, line = 16)
                    if (music.artist.isNotEmpty()) Words(music.artist, 11, if (state.focused) look.onPlate.copy(alpha = 0.72f) else look.quiet, line = 14)
                }
            }
        }
        MusicKey(if (music.playing) Icons.Pause else Icons.Play, if (music.playing) "Pause" else "Weiterspielen", enabled, pause, onPause)
        if (music.canSkip) MusicKey(Icons.Next, "Nächstes Lied", enabled, next, onNext)
    }
}

@Composable
private fun MusicKey(glyph: ImageVector, name: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val look = LocalLook.current
    Pressable(
        onClick = onClick, enabled = enabled, modifier = modifier, label = name, focusedScale = 1f, focusShape = RoundedCornerShape(13.dp),
        focusBorderColor = Color.Transparent
    ) { state ->
        Box(Modifier.size(width = 40.dp, height = 36.dp).background(if (state.focused) look.plate else Color.Transparent), contentAlignment = Alignment.Center) {
            Icon(glyph, null, tint = if (state.focused) look.onPlate else look.ink, modifier = Modifier.size(18.dp))
        }
    }
}
