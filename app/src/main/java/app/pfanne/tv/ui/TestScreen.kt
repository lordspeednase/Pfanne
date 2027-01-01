package app.pfanne.tv.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pfanne.tv.BuildConfig
import app.pfanne.tv.HomeModel
import app.pfanne.tv.HomeService
import app.pfanne.tv.Inputs
import app.pfanne.tv.Journal
import app.pfanne.tv.MusicAccess
import app.pfanne.tv.R
import app.pfanne.tv.Report
import app.pfanne.tv.SelfRepair
import app.pfanne.tv.Signal
import app.pfanne.tv.Store
import app.pfanne.tv.Suggestions
import app.pfanne.tv.TvInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What the test screen shows, read afresh every second. */
data class TestState(
    val clock: String,
    val switchedOn: Boolean,
    val running: Boolean,
    val enabled: Boolean,
    val lastHome: String?,
    val lastCatch: String?,
    val teaching: Boolean,
    val taught: Boolean,
    val mayRepair: Boolean,
    val selfRepair: Boolean,
    val repairs: Int,
    val catchGoogle: Boolean,
    val titlesAllowed: Boolean = false,
    val musicAllowed: Boolean = false
) {
    val works get() = enabled && running && lastHome != null

    companion object {
        fun read(context: Context): TestState {
            val store = Store(context)
            val time = SimpleDateFormat("HH:mm:ss", Locale.GERMANY)
            fun at(ms: Long) = if (ms > 0) time.format(Date(ms)) else null
            return TestState(
                SimpleDateFormat("HH:mm", Locale.GERMANY).format(Date()), SelfRepair.switchedOn(context), HomeService.running != null, store.enabled,
                at(store.lastHomeAt), at(store.lastCatchAt), HomeService.teaching, store.taughtKey > 0, SelfRepair.possible(context),
                store.selfRepair, store.repairs, store.catchGoogle, Suggestions.allowed(context), MusicAccess.granted(context)
            )
        }
    }
}

class TestActions(
    val accessibility: () -> Unit = {},
    val teach: () -> Unit = {},
    val selfRepair: () -> Unit = {},
    val catchGoogle: () -> Unit = {},
    val openInput: (TvInput) -> Unit = {},
    val switchOff: () -> Unit = {},
    val openGoogle: () -> Unit = {},
    val enabled: () -> Unit = {},
    val report: () -> Unit = {},
    val titles: () -> Unit = {},
    val music: () -> Unit = {}
)

private enum class Page { CODE, ADB }

@Composable
fun TestScreen(model: HomeModel) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(TestState.read(context)) }
    val inputs = remember { Inputs(context.applicationContext) }
    var list by remember { mutableStateOf(inputs.list()) }
    var page by remember { mutableStateOf<Page?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf<Suggestions.Found?>(null) }
    LaunchedEffect(state.titlesAllowed) { found = withContext(Dispatchers.IO) { runCatching { Suggestions.load(context) }.getOrNull() } }
    fun refresh() {
        state = TestState.read(context)
    }
    LaunchedEffect(Unit) {
        while (true) {
            refresh()
            list = inputs.list()
            delay(1_000)
        }
    }
    LaunchedEffect(message) {
        if (message != null) {
            delay(8_000)
            message = null
        }
    }
    DisposableEffect(Unit) {
        inputs.watch { list = inputs.list() }
        onDispose { inputs.stop() }
    }
    BackHandler(enabled = page != null) { page = null }
    when (page) {
        Page.CODE -> CodePage(remember { Report.text(context) })
        Page.ADB -> AdbPage()
        null -> TestContent(
            state, list, inputs.available, message, found,
            TestActions(
                accessibility = { if (!openAccessibility(context)) message = "Öffne am TV: Einstellungen → System → Bedienungshilfen → Pfanne." },
                teach = {
                    if (HomeService.running == null) message = "Schalte zuerst die Bedienungshilfe ein." else HomeService.teach()
                    refresh()
                },
                selfRepair = {
                    if (state.mayRepair) Store(context).selfRepair = !state.selfRepair else page = Page.ADB
                    refresh()
                },
                catchGoogle = {
                    Store(context).catchGoogle = !state.catchGoogle
                    refresh()
                },
                openInput = { if (!inputs.open(it)) message = "${it.name}: Dein TV lässt Apps nicht umschalten." },
                switchOff = {
                    val service = HomeService.running
                    val done = service?.switchOff() == true
                    Journal.note(context, "Ausschalten: ${if (service == null) "Bedienungshilfe läuft nicht" else if (done) "angenommen" else "abgelehnt"}")
                    if (!done) message = if (service == null) "Schalte zuerst die Bedienungshilfe ein." else "Dein TV lässt sich so nicht ausschalten."
                },
                openGoogle = { if (!HomeService.openGoogle(context)) message = "Google TV lässt sich nicht öffnen." },
                enabled = {
                    Store(context).enabled = !state.enabled
                    Journal.note(context, if (state.enabled) "Pfanne ausgeschaltet, Home gehört Google TV" else "Pfanne eingeschaltet")
                    if (!state.enabled) SelfRepair.ensure(context, "Pfanne eingeschaltet")
                    refresh()
                },
                report = { page = Page.CODE },
                titles = model::allowTitles,
                music = model::setUpMusic
            )
        )
    }
}

private fun openAccessibility(context: Context): Boolean {
    for (action in listOf(Settings.ACTION_ACCESSIBILITY_SETTINGS, Settings.ACTION_SETTINGS)) {
        if (runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return true
    }
    return false
}

@Composable
fun TestContent(state: TestState, inputs: List<TvInput>, inputsReadable: Boolean, message: String?, found: Suggestions.Found?, actions: TestActions) {
    val first = remember { FocusRequester() }
    val keys = usingKeys()
    LaunchedEffect(Unit) { if (keys) runCatching { first.requestFocus() } }
    Row(Modifier.fillMaxSize().background(Palette.Background).padding(start = 48.dp, end = 48.dp)) {
        Column(Modifier.width(330.dp).fillMaxHeight().padding(vertical = 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(state.clock, color = Palette.Label, fontSize = 72.sp, lineHeight = 76.sp, letterSpacing = (-3).sp, fontFamily = InterDisplay, fontWeight = FontWeight.Bold)
            Text("Home-Taste und Test", color = Palette.Yolk, fontSize = 17.sp, fontFamily = InterText, fontWeight = FontWeight.SemiBold)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                Image(painterResource(R.drawable.pan_hero), contentDescription = null, modifier = Modifier.size(200.dp))
            }
            Text(
                message ?: when {
                    !state.enabled -> "Die Pfanne ist aus. Home führt zu Google TV."
                    state.teaching -> "Drück jetzt die Taste, die Home sein soll."
                    !state.switchedOn -> "Schalte zuerst die Bedienungshilfe ein."
                    !state.running -> "Die Bedienungshilfe startet …"
                    !state.works -> "Drück jetzt Home auf der Fernbedienung."
                    else -> "Home klappt. Mit Zurück kommst du zur Startseite."
                },
                color = Palette.Label, fontSize = 20.sp, lineHeight = 27.sp, fontFamily = InterDisplay, fontWeight = FontWeight.SemiBold
            )
            Text(
                "Home lange drücken öffnet immer Google TV.", color = Palette.TertiaryLabel, fontSize = 13.sp, lineHeight = 18.sp, fontFamily = InterText
            )
        }
        Box(Modifier.width(44.dp))
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 40.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsGroup("Home-Taste", "Selbst einschalten heißt: Schaltet der TV die Bedienungshilfe ab, schaltet die Pfanne sie wieder ein.") {
                SettingRow(
                    "Bedienungshilfe", RowEnd.Value(if (state.running) "Läuft" else if (state.switchedOn) "Startet" else "Aus"),
                    Modifier.focusRequester(first), hint = if (state.switchedOn) null else "System → Bedienungshilfen → Pfanne", warning = !state.switchedOn, onClick = actions.accessibility
                )
                RowDivider()
                SettingRow(
                    "Home erkannt", RowEnd.Value(if (state.teaching) "Taste drücken …" else state.lastHome ?: "Noch nicht"),
                    hint = if (state.taught) "Eigene Taste" else "OK: andere Taste lernen", onClick = actions.teach
                )
                RowDivider()
                SettingRow(
                    "Google TV auffangen", RowEnd.Switch(state.catchGoogle), hint = state.lastCatch?.let { "Zuletzt $it" } ?: "Wenn es von selbst aufgeht",
                    onClick = actions.catchGoogle
                )
                RowDivider()
                if (state.mayRepair) {
                    SettingRow(
                        "Selbst wieder einschalten", RowEnd.Switch(state.selfRepair), hint = "Bisher ${state.repairs} Mal", onClick = actions.selfRepair
                    )
                } else {
                    SettingRow("Selbst wieder einschalten", RowEnd.Value("Braucht einmal den PC"), onClick = actions.selfRepair)
                }
            }
            SettingsGroup("Eingänge", "Drück OK auf einem Eingang. Zurück kommst du mit Home.") {
                if (inputs.isEmpty()) {
                    Text(
                        if (inputsReadable) "Dein TV zeigt Apps keine Eingänge." else "Dein TV hat dafür keinen Dienst.",
                        color = Palette.SecondaryLabel, fontSize = 16.sp, fontFamily = InterText, modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                    )
                }
                inputs.forEachIndexed { index, input ->
                    if (index > 0) RowDivider()
                    SettingRow(
                        input.name,
                        RowEnd.Value(
                            when (input.signal) {
                                Signal.ON -> "Signal da"
                                Signal.STANDBY -> "Standby"
                                Signal.OFF -> "Nichts dran"
                            }
                        ),
                        hint = if (input.isDevice) "Gerät" else input.kind.takeIf { it !in input.name }
                    ) { actions.openInput(input) }
                }
            }
            SettingsGroup("Empfehlungen und Spotify", Suggestions.others(LocalContext.current, found)) {
                if (!state.titlesAllowed) {
                    SettingRow("Empfehlungen", RowEnd.Value("Nicht erlaubt"), hint = "OK: Android fragt dich", warning = true, onClick = actions.titles)
                } else {
                    Suggestions.APPS.entries.forEachIndexed { index, (app, name) ->
                        if (index > 0) RowDivider()
                        val titles = found?.titles?.get(app).orEmpty()
                        val started = titles.count { it.watched > 0f }
                        SettingRow(
                            name, RowEnd.Value(if (found == null) "…" else if (titles.isEmpty()) "Liefert nichts" else if (titles.size == 1) "1 Titel" else "${titles.size} Titel"),
                            hint = if (started > 0) "$started angefangen" else null, onClick = actions.titles
                        )
                    }
                }
                RowDivider()
                SettingRow("Spotify-Karte", RowEnd.Value(if (state.musicAllowed) "Erlaubt" else "Nicht erlaubt"), onClick = actions.music)
            }
            SettingsGroup("Fernseher", "Pfanne ${BuildConfig.VERSION_NAME}, freie Software (GPL-3.0). Wetterdaten: Open-Meteo.com (CC BY 4.0).") {
                SettingRow("Ausschalten testen", RowEnd.Open, hint = "Mit der Fernbedienung wieder an", onClick = actions.switchOff)
                RowDivider()
                SettingRow("Protokoll als QR-Code", RowEnd.Open, onClick = actions.report)
                RowDivider()
                SettingRow("Google TV öffnen", RowEnd.Open, onClick = actions.openGoogle)
                RowDivider()
                SettingRow("Pfanne an", RowEnd.Switch(state.enabled), hint = "Aus: Home gehört wieder Google TV", onClick = actions.enabled)
            }
        }
    }
}

@Composable
private fun CodePage(text: String) {
    val code = remember(text) { Report.modules(text) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Row(
        Modifier.fillMaxSize().background(Palette.Background).padding(48.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(40.dp)
    ) {
        Canvas(Modifier.size(440.dp).semantics { contentDescription = "QR-Code" }) {
            // Whole pixels per module, with the white margin of 4 modules a reader needs.
            val module = (size.minDimension / (code.size + 8)).toInt().coerceAtLeast(1).toFloat()
            val side = module * (code.size + 8)
            drawRect(Color.White, Offset.Zero, Size(side, side))
            for (y in 0 until code.size) for (x in 0 until code.size) {
                if (code[x, y]) drawRect(Color.Black, Offset((x + 4) * module, (y + 4) * module), Size(module, module))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ScreenTitle("Ein Foto reicht")
            Text(
                "In dem Code steckt, was die Tests ergeben haben. Fotografier ihn gerade von vorn. Mit Zurück geht es weiter.",
                color = Palette.Label, fontSize = 17.sp, lineHeight = 25.sp, fontFamily = InterText, modifier = Modifier.focusRequester(focus)
            )
        }
    }
}

@Composable
private fun AdbPage() {
    Column(
        Modifier.fillMaxSize().background(Palette.Background).padding(48.dp), verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        ScreenTitle("Einmal am PC erlauben")
        Text(
            "Dein TV schaltet die Bedienungshilfe vielleicht alle paar Tage ab. Mit diesem Befehl darf die Pfanne sie selbst wieder einschalten:",
            color = Palette.Label, fontSize = 17.sp, lineHeight = 25.sp, fontFamily = InterText
        )
        Text(
            "adb shell pm grant app.pfanne.tv\nandroid.permission.WRITE_SECURE_SETTINGS",
            color = Palette.Yolk, fontSize = 19.sp, lineHeight = 28.sp, fontFamily = FontFamily.Monospace
        )
        Text(
            "Wie du den PC mit dem TV verbindest, steht auf GitHub in der Anleitung. Der Befehl gilt, bis du die Pfanne deinstallierst.",
            color = Palette.SecondaryLabel, fontSize = 15.sp, lineHeight = 22.sp, fontFamily = InterText
        )
    }
}
