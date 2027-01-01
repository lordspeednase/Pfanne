package app.pfanne.tv.ui

import android.view.KeyEvent as NativeKeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pfanne.tv.AppEntry
import app.pfanne.tv.HomeModel
import app.pfanne.tv.R
import app.pfanne.tv.Screen
import app.pfanne.tv.Signal
import app.pfanne.tv.Sky
import app.pfanne.tv.Title
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.GERMANY)
private val DATE = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMANY)
internal const val ALL_APPS = "alle"
private const val SETUP = "einrichten"

@Composable
fun StartPage(model: HomeModel) {
    val context = LocalContext.current
    val still = remember {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    CompositionLocalProvider(LocalLook provides if (model.light) Look.Day else Look.Night, LocalReducedMotion provides still) {
        Box(Modifier.fillMaxSize().background(LocalLook.current.background)) {
            when (model.screen) {
                Screen.ALL -> AllApps(model)
                Screen.REST -> RestScreen(model)
                Screen.PLACE -> PlacePage(model)
                Screen.HOME_KEY -> TestScreen(model)
                Screen.MUSIC_ACCESS -> MusicAccessPage()
                // An app's menu stays over the page it was opened from.
                Screen.MENU -> if (model.menuOverAll) AllApps(model) else Home(model)
                else -> Home(model)
            }
            if (model.screen == Screen.MENU || model.screen == Screen.QUICK) {
                Box(Modifier.fillMaxSize().background(LocalLook.current.veil))
                if (model.screen == Screen.MENU) AppMenu(model) else QuickPanel(model)
            }
            model.message?.let { Message(it) }
        }
    }
}

@Composable
private fun Home(model: HomeModel) {
    val look = LocalLook.current
    val active = model.screen == Screen.HOME
    val moving = model.screen == Screen.MOVE
    val requesters = remember { HashMap<String, FocusRequester>() }
    fun requester(id: String) = requesters.getOrPut(id) { FocusRequester() }
    val favourites = model.favourites
    val row = rememberLazyListState()
    val moved = model.chosen?.id
    // Android puts the focus somewhere by itself at first; only what comes after counts.
    var settled by remember { mutableStateOf(false) }
    // The app someone stopped at, with what it recommends; null shows the clock and the pan.
    var stoppedAt by remember { mutableStateOf<String?>(null) }
    var shelf by remember { mutableStateOf<Recommended?>(null) }
    val firstTitle = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val still = LocalReducedMotion.current
    fun note(id: String) {
        if (settled && model.screen == Screen.HOME) {
            model.lastFocus = id
            stoppedAt = id
        }
    }
    fun recommended(id: String?) = favourites.firstOrNull { it.id == id }?.let { app -> model.titles(app).takeIf { it.isNotEmpty() }?.let { Recommended(app, it) } }
    LaunchedEffect(stoppedAt) {
        // Not for an app that is only passed on the way.
        if (stoppedAt != null) delay(if (recommended(stoppedAt) == null) 120 else 350)
        shelf = recommended(stoppedAt)
    }
    fun enterShelf(app: AppEntry): Boolean {
        shelf = recommended(app.id) ?: return false
        stoppedAt = app.id
        scope.launch {
            repeat(12) {
                withFrameNanos { }
                if (runCatching { firstTitle.requestFocus() }.getOrDefault(false)) return@launch
            }
        }
        return true
    }
    val clockShown by animateFloatAsState(if (shelf == null) 1f else 0f, tween(if (still) 0 else 220), label = "clock")
    val atClock = active && shelf == null
    val hints = listOfNotNull(
        Hint(SETUP, "Home-Taste einrichten") { model.show(Screen.HOME_KEY) }.takeIf { model.needsHomeKey },
        Hint(HomeModel.TITLES_HINT, "Empfehlungen einschalten", model::allowTitles).takeIf { model.hintTitles },
        Hint(HomeModel.MUSIC_HINT, "Spotify-Karte einrichten", model::setUpMusic).takeIf { model.hintMusic }
    )
    // Back where the focus was, once the apps are there.
    LaunchedEffect(model.screen, model.apps.isNotEmpty(), model.arrivals) {
        settled = false
        stoppedAt = null
        if ((!active && !moving) || model.apps.isEmpty()) return@LaunchedEffect
        val wanted = if (moving) moved else model.lastFocus
        val index = favourites.indexOfFirst { it.id == wanted }
        row.scrollToItem((index - 3).coerceAtLeast(0))
        val home = favourites.firstOrNull()?.id ?: ALL_APPS
        // Laid out a frame or two later; what had the focus may be gone meanwhile.
        for (target in listOf(wanted, hints.firstOrNull()?.id.takeIf { wanted == null }, home, ALL_APPS)) {
            if (target == null) continue
            repeat(2) { withFrameNanos { } }
            if (runCatching { requester(target).requestFocus() }.getOrDefault(false)) {
                model.lastFocus = target
                // A panel that closes takes its focus along a moment later, and Android then picks another place.
                repeat(4) { withFrameNanos { } }
                runCatching { requester(target).requestFocus() }
                break
            }
        }
        settled = true
    }
    LaunchedEffect(moving, model.favourites) {
        val index = favourites.indexOfFirst { it.id == moved }
        if (moving && index >= 0) row.animateScrollToItem((index - 3).coerceAtLeast(0))
    }
    // What had the focus is gone (the music stopped, a hint was answered): to the first app.
    LaunchedEffect(model.music == null, model.music?.canSkip, hints.size) {
        val gone = when (val last = model.lastFocus) {
            HomeModel.SONG_ID, HomeModel.PAUSE_ID -> model.music == null
            HomeModel.NEXT_ID -> model.music?.canSkip != true
            SETUP, HomeModel.TITLES_HINT, HomeModel.MUSIC_HINT -> hints.none { it.id == last }
            else -> false
        }
        if (gone && active && settled) runCatching { requester(favourites.firstOrNull()?.id ?: ALL_APPS).requestFocus() }
    }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = clockShown }) { Hero(model) }
    AnimatedVisibility(shelf != null, enter = fadeIn(tween(if (still) 0 else 220)), exit = fadeOut(tween(if (still) 0 else 220))) {
        // While it fades out, what it showed stays.
        val shown = remember { mutableStateOf(shelf) }
        shelf?.let { shown.value = it }
        shown.value?.let { (app, titles) ->
            key(app.id) {
                Shelf(
                    app.name, model.now.format(CLOCK), titles, enabled = active && shelf != null, first = firstTitle,
                    onLeave = { runCatching { requester(app.id).requestFocus() } }, onOpen = model::openTitle
                )
            }
        }
    }
    Column(Modifier.graphicsLayer { alpha = clockShown }.padding(start = 48.dp, top = 42.dp)) {
        if (model.showGreeting) Words(model.greeting, 18, look.greeting, FontWeight.SemiBold, line = 22)
        Text(
            model.now.format(CLOCK), color = look.ink, fontSize = 92.sp, lineHeight = 100.sp, letterSpacing = (-4.6).sp,
            fontFamily = InterDisplay, fontWeight = FontWeight.Bold
        )
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Words(model.now.format(DATE), 18, look.quiet, line = 22)
            model.freshWeather()?.let { weather ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(skyIcon(weather.sky), contentDescription = null, tint = look.quiet, modifier = Modifier.size(18.dp))
                    Words(weather.text, 18, look.quiet, line = 22)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        if (hints.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (hint in hints) {
                    Chip(
                        hint.text, atClock, Modifier.focusRequester(requester(hint.id)).onFocusChanged { if (it.isFocused) note(hint.id) },
                        background = look.card, onClick = hint.action
                    )
                }
            }
        } else if (model.spiegeleiReady == true) {
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Ready))
                Words("Bereit zum Spiegeln", 14, look.ink, FontWeight.SemiBold)
            }
        }
    }
    LazyRow(
        state = row,
        modifier = Modifier.fillMaxWidth().offset(y = 286.dp),
        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(favourites, key = { it.id }) { app ->
            val lifted = moving && app.id == moved
            Tile(
                app.name, TILE_WIDTH,
                enabled = active || lifted,
                highlighted = lifted || (!active && !moving && app.id == model.lastFocus),
                lifted = lifted, dimmed = moving && !lifted,
                modifier = Modifier.animateItem().focusRequester(requester(app.id)).onFocusChanged { if (it.isFocused && active) note(app.id) },
                onClick = { if (moving) model.goHome() else model.openApp(app) },
                onMenu = if (active) ({ model.openMenu(app) }) else null,
                onArrow = if (lifted) model::move else null, onUp = if (active) ({ enterShelf(app) }) else null,
                icon = { AppIcon(app) }
            )
        }
        if (model.apps.isNotEmpty()) item(key = ALL_APPS) {
            Tile(
                "Alle Apps", TILE_WIDTH, enabled = active, highlighted = false, lifted = false, dimmed = moving,
                modifier = Modifier.animateItem().focusRequester(requester(ALL_APPS)).onFocusChanged { if (it.isFocused && active) note(ALL_APPS) },
                onClick = { model.show(Screen.ALL) }, onMenu = null, onArrow = null,
                icon = { GlyphTile(Icons.Grid, Color(0xFF5B5B63)) }
            )
        }
    }
    if (moving) {
        Row(
            Modifier.offset(x = 48.dp, y = 456.dp).height(44.dp), verticalAlignment = Alignment.CenterVertically
        ) { Words("Mit Links und Rechts schieben, OK legt ab.", 15, look.quiet) }
    } else {
        Row(Modifier.fillMaxWidth().padding(horizontal = 48.dp).offset(y = 456.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.clip(RoundedCornerShape(17.dp)).background(look.card).padding(if (model.inputs.isEmpty()) 0.dp else 4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (input in model.inputs.take(if (model.music == null) 5 else 3)) {
                    val id = "in:" + input.id
                    Chip(
                        input.name, active, Modifier.focusRequester(requester(id)).onFocusChanged { if (it.isFocused) note(id) },
                        dot = input.signal == Signal.ON
                    ) { model.openInput(input) }
                }
            }
            model.music?.let { music ->
                fun place(id: String) = Modifier.focusRequester(requester(id)).onFocusChanged { if (it.isFocused) note(id) }
                MusicCard(
                    music, active, place(HomeModel.SONG_ID), place(HomeModel.PAUSE_ID), place(HomeModel.NEXT_ID), model::openMusic, model::playOrPause, model::nextSong
                )
            }
            Row(Modifier.clip(RoundedCornerShape(17.dp)).background(look.card).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for ((id, glyph, name) in TOOLS) {
                    Chip(
                        name, active, Modifier.focusRequester(requester(id)).onFocusChanged { if (it.isFocused) note(id) }, glyph = glyph
                    ) {
                        when (id) {
                            HomeModel.QUICK_ID -> model.show(Screen.QUICK)
                            HomeModel.REST_ID -> model.show(Screen.REST)
                            else -> model.switchOff()
                        }
                    }
                }
            }
        }
    }
}

private data class Recommended(val app: AppEntry, val titles: List<Title>)
private class Hint(val id: String, val text: String, val action: () -> Unit)

private val TOOLS = listOf(
    Triple(HomeModel.QUICK_ID, Icons.Sliders, "Schnellzugriff"), Triple(HomeModel.REST_ID, Icons.Moon, "Ruhebild"), Triple(HomeModel.OFF_ID, Icons.Power, "Ausschalten")
)
private val TILE_WIDTH = 134.dp

private fun skyIcon(sky: Sky): ImageVector = when (sky) {
    Sky.CLEAR -> Icons.Moon
    Sky.SUNNY -> Icons.Sun
    Sky.CLOUDY, Sky.FOG -> Icons.Cloud
    Sky.RAIN -> Icons.Rain
    Sky.SNOW -> Icons.Snow
    Sky.STORM -> Icons.Storm
}

/** The egg in its pan; the ring round the rim fills with the minutes of the hour. */
@Composable
private fun Hero(model: HomeModel) {
    val look = LocalLook.current
    val still = LocalReducedMotion.current
    val part by animateFloatAsState(model.now.minute / 60f, if (still) tween(0) else tween(900), label = "minutes")
    val wobble = remember { Animatable(1f) }
    LaunchedEffect(model.arrivals) {
        if (!still && model.arrivals > 0) {
            wobble.snapTo(0.93f)
            wobble.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val centre = Offset(CENTRE_X.dp.toPx(), CENTRE_Y.dp.toPx())
        rotate(-16f, centre) {
            drawRoundRect(look.pan, centre + Offset(100.dp.toPx(), -15.5.dp.toPx()), Size(220.dp.toPx(), 31.dp.toPx()), CornerRadius(15.5.dp.toPx()))
        }
        drawCircle(look.pan, 130.dp.toPx(), centre)
        drawCircle(look.panInside, 118.8.dp.toPx(), centre)
        if (model.showRing) {
            val radius = 140.dp.toPx()
            val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(look.track, radius, centre, style = stroke)
            if (part > 0f) drawArc(Yolk, -90f, part * 360f, false, centre - Offset(radius, radius), Size(radius * 2, radius * 2), style = stroke)
        }
    }
    Image(
        painterResource(R.drawable.egg), contentDescription = null,
        modifier = Modifier.offset(x = (CENTRE_X - EGG / 2).dp, y = (CENTRE_Y - EGG / 2).dp).requiredSize(EGG.dp)
            .graphicsLayer { scaleX = wobble.value; scaleY = 2f - wobble.value }
    )
}

private const val CENTRE_X = 750f
private const val CENTRE_Y = 153f
private const val EGG = 278.4f

@Composable
fun Words(text: String, size: Int, color: Color, weight: FontWeight = FontWeight.Medium, line: Int = size * 5 / 4, modifier: Modifier = Modifier, lines: Int = 1) {
    Text(
        text, color = color, fontSize = size.sp, lineHeight = line.sp, fontFamily = InterText, fontWeight = weight, maxLines = lines,
        overflow = TextOverflow.Ellipsis, modifier = modifier
    )
}

/** An icon and a name on a quiet card; white (by day black) and a little larger in focus. */
@Composable
private fun Tile(
    name: String, width: Dp?, enabled: Boolean, highlighted: Boolean, lifted: Boolean, dimmed: Boolean, modifier: Modifier,
    onClick: () -> Unit, onMenu: (() -> Unit)?, onArrow: ((Int) -> Unit)?, icon: @Composable BoxScope.() -> Unit,
    /** Whether there was something above to go to. */
    onUp: (() -> Boolean)? = null
) {
    val look = LocalLook.current
    var focused by remember { mutableStateOf(false) }
    val still = LocalReducedMotion.current
    val rise by animateFloatAsState(if (lifted) 1f else 0f, if (still) tween(0) else spring(stiffness = 420f), label = "lift")
    val shape = RoundedCornerShape(17.dp)
    val menuKeys = remember { MenuKeys() }
    val plate = focused || highlighted
    Pressable(
        onClick = onClick, enabled = enabled, label = name, focusedScale = 1.04f, focusShape = shape, focusBorderColor = Color.Transparent,
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .height(110.dp)
            .graphicsLayer {
                translationY = -11.dp.toPx() * rise
                alpha = if (dimmed) 0.5f else 1f
            }
            .shadow(if (plate) 14.dp else 0.dp, shape, clip = false)
            .onFocusChanged { focused = it.isFocused },
        onKey = { event ->
            val arrow = event.arrow()
            if (onArrow != null && arrow != 0) {
                if (event.type == KeyEventType.KeyDown) onArrow(arrow)
                true
            } else if (onArrow != null && event.isUpOrDown()) {
                true
            } else if (onUp != null && event.nativeKeyEvent.keyCode == NativeKeyEvent.KEYCODE_DPAD_UP) {
                event.type == KeyEventType.KeyDown && onUp()
            } else {
                onMenu != null && menuKeys.handle(event, onMenu)
            }
        }
    ) {
        Column(
            Modifier.fillMaxSize().background(if (plate) look.plate else look.card).padding(14.dp), verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center, content = icon)
            Words(name, 15, if (plate) look.onPlate else look.ink, FontWeight.SemiBold, line = 18)
        }
    }
}

/** OK held down, or the remote's menu key, opens an app's menu. */
private class MenuKeys {
    private var opened = false

    fun handle(event: KeyEvent, open: () -> Unit): Boolean {
        val native = event.nativeKeyEvent
        if (native.keyCode == NativeKeyEvent.KEYCODE_MENU) {
            if (event.type == KeyEventType.KeyUp) open()
            return true
        }
        if (!PressableInputPolicy.isSelectKey(native.keyCode)) return false
        if (event.type == KeyEventType.KeyDown) {
            if (native.repeatCount == 0) opened = false
            // Android repeats a held key after about half a second.
            if (native.repeatCount == 0 || opened) return opened
            opened = true
            open()
            return true
        }
        return opened.also { opened = false }
    }
}

private fun KeyEvent.arrow(): Int = when (nativeKeyEvent.keyCode) {
    NativeKeyEvent.KEYCODE_DPAD_LEFT -> -1
    NativeKeyEvent.KEYCODE_DPAD_RIGHT -> 1
    else -> 0
}

private fun KeyEvent.isUpOrDown() = nativeKeyEvent.keyCode == NativeKeyEvent.KEYCODE_DPAD_UP || nativeKeyEvent.keyCode == NativeKeyEvent.KEYCODE_DPAD_DOWN

@Composable
fun AppIcon(app: AppEntry) {
    if (app.icon != null) Image(app.icon, contentDescription = null, modifier = Modifier.fillMaxSize())
    else Box(Modifier.fillMaxSize().background(Color(0xFF5B5B63)), contentAlignment = Alignment.Center) { Words(app.name.take(1), 22, Color.White, FontWeight.Bold) }
}

@Composable
private fun GlyphTile(glyph: ImageVector, color: Color) {
    Box(Modifier.fillMaxSize().background(color), contentAlignment = Alignment.Center) {
        Icon(glyph, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}

/** A small button in the dock: a name, with a dot for a signal, or only a glyph. */
@Composable
private fun Chip(
    name: String, enabled: Boolean, modifier: Modifier, dot: Boolean = false, glyph: ImageVector? = null, background: Color = Color.Transparent, onClick: () -> Unit
) {
    val look = LocalLook.current
    val shape = RoundedCornerShape(13.dp)
    Pressable(onClick = onClick, enabled = enabled, modifier = modifier, label = name, focusedScale = 1f, focusShape = shape, focusBorderColor = Color.Transparent) { state ->
        val ink = if (state.focused) look.onPlate else look.ink
        Row(
            Modifier.height(36.dp).background(if (state.focused) look.plate else background).padding(horizontal = if (glyph != null) 12.5.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (dot) Box(Modifier.size(6.dp).clip(CircleShape).background(Ready))
            if (glyph != null) Icon(glyph, contentDescription = null, tint = ink, modifier = Modifier.size(19.dp))
            else Words(name, 14, ink, FontWeight.SemiBold, modifier = Modifier.widthIn(max = 200.dp))
        }
    }
}

@Composable
private fun AllApps(model: HomeModel) {
    val look = LocalLook.current
    val active = model.screen == Screen.ALL
    val first = remember { FocusRequester() }
    val again = remember { FocusRequester() }
    var last by remember { mutableStateOf<String?>(null) }
    val apps = model.apps
    LaunchedEffect(active, apps.isNotEmpty()) {
        if (!active) return@LaunchedEffect
        withFrameNanos { }
        if (last == null || !runCatching { again.requestFocus() }.getOrDefault(false)) runCatching { first.requestFocus() }
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 48.dp, end = 48.dp, top = 38.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Alle Apps", color = look.ink, fontSize = 38.sp, lineHeight = 42.sp, letterSpacing = (-1.3).sp, fontFamily = InterDisplay, fontWeight = FontWeight.Bold)
            Words("OK lange drücken für mehr", 14, look.quiet)
        }
        LazyVerticalGrid(
            GridCells.Fixed(6), Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 26.dp, bottom = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(apps, key = { _, app -> app.id }) { index, app ->
                Tile(
                    app.name, null, enabled = active, highlighted = !active && app.id == model.chosen?.id, lifted = false, dimmed = false,
                    modifier = Modifier
                        .then(if (app.id == last) Modifier.focusRequester(again) else Modifier)
                        .then(if (index == 0) Modifier.focusRequester(first) else Modifier)
                        .onFocusChanged { if (it.isFocused) last = app.id },
                    onClick = { model.openApp(app) }, onMenu = if (active) ({ model.openMenu(app) }) else null, onArrow = null, icon = { AppIcon(app) }
                )
            }
        }
    }
}

@Composable
private fun BoxScope.Message(text: String) {
    val look = LocalLook.current
    Box(
        Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp).clip(RoundedCornerShape(17.dp)).background(look.plate).padding(horizontal = 20.dp, vertical = 11.dp)
    ) { Words(text, 15, look.onPlate, FontWeight.SemiBold) }
}
