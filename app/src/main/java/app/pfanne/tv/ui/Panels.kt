package app.pfanne.tv.ui

import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pfanne.tv.HomeModel
import app.pfanne.tv.Place
import app.pfanne.tv.R
import app.pfanne.tv.Screen
import app.pfanne.tv.WeatherService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

/** A panel at the right edge, over the darkened page. */
@Composable
private fun BoxScope.Panel(content: @Composable ColumnScope.() -> Unit) {
    val look = LocalLook.current
    Column(
        Modifier.align(Alignment.CenterEnd).padding(24.dp).width(330.dp).fillMaxHeight().clip(RoundedCornerShape(24.dp)).background(look.panel)
            .verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp), content = content
    )
}

@Composable
private fun PanelTitle(text: String) {
    Text(
        text, color = LocalLook.current.ink, fontSize = 22.sp, lineHeight = 26.sp, letterSpacing = (-0.4).sp, fontFamily = InterDisplay,
        fontWeight = FontWeight.Bold, maxLines = 2
    )
}

@Composable
internal fun BoxScope.AppMenu(model: HomeModel) {
    val app = model.chosen ?: return
    val look = LocalLook.current
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    val favourite = model.isFavourite(app)
    Panel {
        Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp))) { AppIcon(app) }
            PanelTitle(app.name)
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (favourite) {
                MenuRow("Verschieben", Modifier.focusRequester(first), onClick = model::startMoving)
                MenuRow("Von der Startseite nehmen", onClick = model::toggleFavourite)
            } else {
                MenuRow("Auf die Startseite", Modifier.focusRequester(first), onClick = model::toggleFavourite)
            }
            if (model.canRecommend(app)) MenuRow("Empfehlungen zeigen", checked = model.recommends(app), onClick = model::toggleTitles)
            MenuRow("Beim Einschalten öffnen", checked = model.startApp == app.id, onClick = model::toggleStartApp)
            MenuRow("App-Info", onClick = model::showInfo)
            if (app.removable) MenuRow("Deinstallieren", background = look.danger, ink = look.onDanger, onClick = model::uninstall)
        }
    }
}

@Composable
private fun MenuRow(
    text: String, modifier: Modifier = Modifier, checked: Boolean = false, background: Color = LocalLook.current.fill, ink: Color = LocalLook.current.ink,
    onClick: () -> Unit
) {
    val look = LocalLook.current
    val shape = RoundedCornerShape(14.dp)
    Pressable(onClick = onClick, modifier = modifier.fillMaxWidth(), label = text, focusedScale = 1f, focusShape = shape, focusBorderColor = Color.Transparent) { state ->
        Row(
            Modifier.fillMaxWidth().height(46.dp).background(if (state.focused) look.plate else background).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Words(text, 15, if (state.focused) look.onPlate else ink, FontWeight.SemiBold)
            if (checked) Icon(Icons.Check, contentDescription = "An", tint = if (state.focused) look.onPlate else look.ink, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
internal fun BoxScope.QuickPanel(model: HomeModel) {
    val look = LocalLook.current
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    Panel {
        PanelTitle("Schnellzugriff")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LinkTile("WLAN", Icons.Wifi, Modifier.weight(1f).focusRequester(first)) { model.openSettings(Settings.ACTION_WIFI_SETTINGS) }
                LinkTile("Ton", Icons.Sound, Modifier.weight(1f)) { model.openSettings(Settings.ACTION_SOUND_SETTINGS) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LinkTile("Bild", Icons.Tv, Modifier.weight(1f)) { model.openSettings(Settings.ACTION_DISPLAY_SETTINGS) }
                LinkTile("Mehr", Icons.Gear, Modifier.weight(1f)) { model.openSettings(Settings.ACTION_SETTINGS) }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            val until = model.sleepAt.takeIf { it > 0 }?.let { ", aus um " + SimpleDateFormat("HH:mm", Locale.GERMANY).format(Date(it)) }.orEmpty()
            Words("Sleeptimer$until", 14, look.quiet, FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(look.fill).padding(4.dp)) {
                for (minutes in listOf(0, 30, 60, 90)) {
                    val chosen = if (model.sleepAt == 0L) minutes == 0 else minutes == model.sleepMinutes
                    TimerChoice(if (minutes == 0) "Aus" else "$minutes min", chosen, Modifier.weight(1f)) { model.setSleep(minutes) }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Words("Startseite", 14, look.quiet, FontWeight.SemiBold)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(look.fill)) {
                SwitchRow("Wetter", model.showWeather && model.place != null, model::toggleWeather)
                if (model.showWeather) model.place?.let { ValueRow("Ort", it.name) { model.show(Screen.PLACE) } }
                SwitchRow("Spotify-Karte", model.showMusic && model.musicAllowed, model::toggleMusic)
                SwitchRow("Minuten am Pfannenrand", model.showRing, model::toggleRing)
                SwitchRow("Begrüßung", model.showGreeting, model::toggleGreeting)
                SwitchRow("Tagsüber hell", model.lightByDay, model::toggleLight)
                ValueRow("Home-Taste und Test", "") { model.show(Screen.HOME_KEY) }
            }
        }
    }
}

@Composable
private fun LinkTile(text: String, glyph: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    val look = LocalLook.current
    Pressable(onClick = onClick, modifier = modifier, label = text, focusedScale = 1f, focusShape = RoundedCornerShape(15.dp), focusBorderColor = Color.Transparent) { state ->
        val ink = if (state.focused) look.onPlate else look.ink
        Row(
            Modifier.fillMaxWidth().height(46.dp).background(if (state.focused) look.plate else look.fill).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(glyph, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
            Words(text, 14, ink, FontWeight.SemiBold)
        }
    }
}

@Composable
private fun TimerChoice(text: String, chosen: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val look = LocalLook.current
    Pressable(
        onClick = onClick, modifier = modifier, label = text, role = Role.RadioButton, selected = chosen, focusedScale = 1f,
        focusShape = RoundedCornerShape(12.dp), focusBorderColor = Color.Transparent
    ) { state ->
        Box(
            Modifier.fillMaxWidth().height(36.dp).background(if (state.focused) look.plate else if (chosen) Yolk else Color.Transparent), contentAlignment = Alignment.Center
        ) { Words(text, 13, if (state.focused) look.onPlate else if (chosen) OnYolk else look.ink, FontWeight.SemiBold) }
    }
}

@Composable
private fun SwitchRow(text: String, on: Boolean, onClick: () -> Unit) = PanelRow(text, Role.Switch, on, onClick) {
    Box(
        Modifier.size(width = 37.dp, height = 22.dp).clip(CircleShape).background(if (on) Ready else Color(0xFF6B6B73)).padding(2.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart
    ) { Box(Modifier.size(18.dp).clip(CircleShape).background(Color.White)) }
}

@Composable
private fun ValueRow(text: String, value: String, onClick: () -> Unit) = PanelRow(text, Role.Button, null, onClick) { ink ->
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Words(value, 13, ink)
        Icon(painterResource(R.drawable.ion_chevron), contentDescription = null, tint = ink, modifier = Modifier.size(13.dp))
    }
}

@Composable
private fun PanelRow(text: String, role: Role, selected: Boolean?, onClick: () -> Unit, end: @Composable (Color) -> Unit) {
    val look = LocalLook.current
    Pressable(
        onClick = onClick, modifier = Modifier.fillMaxWidth(), label = text, role = role, selected = selected, focusedScale = 1f,
        focusShape = RoundedCornerShape(12.dp), focusBorderColor = Color.Transparent
    ) { state ->
        val ink = if (state.focused) look.onPlate else look.ink
        Row(
            Modifier.fillMaxWidth().height(40.dp).background(if (state.focused) look.plate else Color.Transparent).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Words(text, 14, ink)
            end(ink)
        }
    }
}

/** Where the weather is for: a town, looked up at Open-Meteo. */
@Composable
internal fun PlacePage(model: HomeModel) {
    val look = LocalLook.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val field = remember { FocusRequester() }
    val firstHit = remember { FocusRequester() }
    var text by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<Place>?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { runCatching { field.requestFocus() } }
    LaunchedEffect(hits) { if (!hits.isNullOrEmpty()) runCatching { firstHit.requestFocus() } }
    fun search() {
        if (text.isBlank()) return
        keyboard?.hide()
        problem = null
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { WeatherService.search(text) } }
                .onSuccess {
                    hits = it
                    if (it.isEmpty()) problem = "Den Ort kennt der Wetterdienst nicht. Nimm den nächstgrößeren."
                }
                .onFailure { problem = "Open-Meteo ist nicht erreichbar. Prüfe das Netzwerk." }
        }
    }
    Column(Modifier.fillMaxSize().padding(48.dp).width(560.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Ort fürs Wetter", color = look.ink, fontSize = 38.sp, lineHeight = 42.sp, letterSpacing = (-1.3).sp, fontFamily = InterDisplay, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = text, onValueChange = { text = it.take(60) }, singleLine = true,
            placeholder = { Words("Ort", 17, look.quiet) },
            textStyle = TextStyle(color = look.ink, fontSize = 17.sp, fontFamily = InterText),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { search() }),
            shape = RoundedCornerShape(15.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Yolk, unfocusedBorderColor = look.line, cursorColor = look.ink),
            modifier = Modifier.width(420.dp).focusRequester(field)
        )
        problem?.let { Words(it, 15, look.onDanger) }
        Column(Modifier.width(420.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            hits.orEmpty().take(5).forEachIndexed { index, place ->
                MenuRow(
                    if (place.region.isBlank()) place.name else "${place.name}, ${place.region}", if (index == 0) Modifier.focusRequester(firstHit) else Modifier
                ) { model.choose(place) }
            }
        }
        Spacer(Modifier.weight(1f))
        Words("Die Pfanne fragt dafür alle 30 Minuten bei Open-Meteo.com nach und schickt nur den Ort mit.", 13, look.quiet, line = 18, lines = 2)
    }
}

/** For TVs without a settings page for it: the one command that lets Pfanne see what Spotify plays. */
@Composable
internal fun MusicAccessPage() {
    val look = LocalLook.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(Modifier.fillMaxSize().padding(48.dp).width(760.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(
            "Spotify-Karte einrichten", color = look.ink, fontSize = 38.sp, lineHeight = 42.sp, letterSpacing = (-1.3).sp, fontFamily = InterDisplay,
            fontWeight = FontWeight.Bold, modifier = Modifier.focusRequester(focus).focusable()
        )
        Words("Dein TV hat dafür keine eigene Einstellung. Am PC geht es einmal mit diesem Befehl:", 17, look.ink, line = 25, lines = 2)
        Text(
            "adb shell cmd notification allow_listener\napp.pfanne.tv/app.pfanne.tv.MusicAccess", color = look.greeting, fontSize = 19.sp, lineHeight = 28.sp,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
        )
        Words(
            "Android verrät nur Apps mit Zugriff auf Benachrichtigungen, was gerade läuft. Die Pfanne nutzt das nur für Spotify und liest keine " +
                "Benachrichtigungen. Wie du den PC mit dem TV verbindest, steht auf GitHub in der Anleitung.", 15, look.quiet, line = 22, lines = 4
        )
    }
}

/** Black, the egg asleep, the clock; all of it wanders a little each minute, so nothing burns in. */
@Composable
internal fun RestScreen(model: HomeModel) {
    val activity = LocalContext.current as? ComponentActivity
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val openedAt = remember { android.os.SystemClock.uptimeMillis() }
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    val minute = model.now.hour * 60 + model.now.minute
    val still = LocalReducedMotion.current
    val x by animateFloatAsState(WANDER_X[minute % WANDER_X.size], if (still) tween(0) else tween(6_000), label = "x")
    val y by animateFloatAsState(WANDER_Y[minute % WANDER_Y.size], if (still) tween(0) else tween(6_000), label = "y")
    Box(
        Modifier.fillMaxSize().background(Color.Black).focusRequester(focus)
            .onKeyEvent { event ->
                // Any key wakes it; on release, so that the key does nothing else on the start page.
                if (event.type == KeyEventType.KeyUp && event.nativeKeyEvent.downTime >= openedAt) model.goHome()
                true
            }
            .focusable()
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { translationX = x.dp.toPx(); translationY = y.dp.toPx() }) {
            Canvas(Modifier.fillMaxSize()) {
                val centre = Offset(280.dp.toPx(), 280.dp.toPx())
                rotate(162f, centre) {
                    drawRoundRect(PAN, centre + Offset(75.dp.toPx(), -11.dp.toPx()), Size(165.dp.toPx(), 22.dp.toPx()), CornerRadius(11.dp.toPx()))
                }
                drawCircle(PAN, 95.2.dp.toPx(), centre)
                drawCircle(Color(0xFF18181B), 87.dp.toPx(), centre)
            }
            Image(painterResource(R.drawable.egg_asleep), contentDescription = null, modifier = Modifier.offset(178.dp, 178.dp).requiredSize(204.dp))
            Text("z", color = DIM, fontSize = 34.sp, fontFamily = InterText, modifier = Modifier.offset(350.dp, 158.dp))
            Text("Z", color = DIM, fontSize = 40.sp, fontFamily = InterText, modifier = Modifier.offset(382.dp, 116.dp))
            Column(Modifier.offset(500.dp, 210.dp)) {
                Text(
                    model.now.format(DateTimeFormatter.ofPattern("HH:mm", Locale.GERMANY)), color = REST_INK, fontSize = 100.sp, lineHeight = 106.sp,
                    letterSpacing = (-5).sp, fontFamily = InterDisplay, fontWeight = FontWeight.SemiBold
                )
                Words(model.now.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMANY)), 20, REST_INK)
            }
        }
    }
}

private val PAN = Color(0xFF121214)
private val DIM = Color(0xFF6E6C67)
private val REST_INK = Color(0xFF8E8C86)
private val WANDER_X = floatArrayOf(0f, 60f, 110f, 40f, -50f, -20f, 90f, 130f, 20f)
private val WANDER_Y = floatArrayOf(0f, 50f, -40f, -80f, 30f, 90f, 70f, -20f, -60f)
