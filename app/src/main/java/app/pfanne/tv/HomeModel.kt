package app.pfanne.tv

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

enum class Screen { HOME, MENU, MOVE, QUICK, ALL, PLACE, HOME_KEY, MUSIC_ACCESS, REST }

/** What the start page shows and does. Lives as long as the activity; main thread only. */
class HomeModel(private val context: Context, private val scope: CoroutineScope, private val askForTitles: () -> Unit) {
    private val store = Store(context)
    private val inputSource = Inputs(context)

    var screen by mutableStateOf(Screen.HOME)
        private set
    var now by mutableStateOf(LocalDateTime.now())
        private set
    var apps by mutableStateOf<List<AppEntry>>(emptyList())
        private set
    private var order by mutableStateOf(store.favourites.orEmpty())
    val favourites by derivedStateOf { order.mapNotNull { id -> apps.firstOrNull { it.id == id } } }
    var inputs by mutableStateOf<List<TvInput>>(emptyList())
        private set
    var weather by mutableStateOf(store.weather)
        private set
    var place by mutableStateOf(store.place)
        private set
    /** Whether Spiegelei could mirror now; null if it doesn't say. */
    var spiegeleiReady by mutableStateOf<Boolean?>(null)
        private set
    /** Home doesn't lead here yet: the accessibility service is off. */
    var needsHomeKey by mutableStateOf(false)
        private set
    var showWeather by mutableStateOf(store.showWeather)
        private set
    var showRing by mutableStateOf(store.showRing)
        private set
    var showGreeting by mutableStateOf(store.showGreeting)
        private set
    var lightByDay by mutableStateOf(store.lightByDay)
        private set
    private var titles by mutableStateOf<Map<String, List<Title>>>(emptyMap())
    private var quietApps by mutableStateOf(store.quietApps)
    private var titlesAllowed by mutableStateOf(Suggestions.allowed(context))
    var music by mutableStateOf<Music?>(null)
        private set
    var showMusic by mutableStateOf(store.showMusic)
        private set
    var musicAllowed by mutableStateOf(MusicAccess.granted(context))
        private set
    private var answered by mutableStateOf(setOf(TITLES_HINT, MUSIC_HINT).filter { store.answered(it) }.toSet())
    private val musicSource = MusicSource(context) { music = it }
    var startApp by mutableStateOf(store.startApp)
        private set
    var sleepAt by mutableStateOf(store.sleepAt)
        private set
    var sleepMinutes by mutableIntStateOf(0)
        private set
    /** The app whose menu is open, or that is being moved. */
    var chosen by mutableStateOf<AppEntry?>(null)
        private set
    private var menuFrom by mutableStateOf(Screen.HOME)
    val menuOverAll get() = menuFrom == Screen.ALL
    /** Where the focus was on the start page, to return to. */
    var lastFocus by mutableStateOf<String?>(null)
    /** Counts arrivals on the start page: the egg wobbles a little each time. */
    var arrivals by mutableIntStateOf(0)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    val light: Boolean get() = lightByDay && Greeting.isDay(now, freshWeather(), System.currentTimeMillis())
    val greeting: String get() = Greeting.of(now)

    fun freshWeather(): Weather? = weather?.takeIf { showWeather && place != null && System.currentTimeMillis() - it.atMs < Weather.STALE_MS }

    init {
        reloadApps()
    }

    fun reloadApps() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { runCatching { Apps.load(context) }.getOrDefault(emptyList()) }
            apps = loaded
            if (store.favourites == null && loaded.isNotEmpty()) saveOrder(Apps.firstFavourites(loaded.map { it.id }))
        }
    }

    /** Runs while the page is in front. */
    suspend fun keepFresh() {
        var weatherTriedAt = 0L
        var titlesAt = 0L
        inputSource.watch { inputs = inputSource.list().filter { it.kind != "AV" } }
        try {
            while (true) {
                now = LocalDateTime.now()
                needsHomeKey = store.enabled && !SelfRepair.switchedOn(context)
                sleepAt = store.sleepAt
                inputs = withContext(Dispatchers.IO) { inputSource.list() }.filter { it.kind != "AV" }
                    // Named ones ("PS5") first, then HDMI 2, HDMI 3.
                    .sortedWith(compareBy({ it.name.startsWith("HDMI", ignoreCase = true) }, { it.name.lowercase() }))
                spiegeleiReady = withContext(Dispatchers.IO) { Spiegelei.ready(context) }
                musicAllowed = MusicAccess.granted(context)
                if (showMusic && musicAllowed) musicSource.look()
                if (titlesAt == 0L || SystemClock.elapsedRealtime() - titlesAt > TITLES_MS) {
                    titlesAt = SystemClock.elapsedRealtime()
                    loadTitles()
                }
                val due = weather.let { it == null || System.currentTimeMillis() - it.atMs > Weather.REFRESH_MS }
                val elapsed = SystemClock.elapsedRealtime()
                if (showWeather && due && (weatherTriedAt == 0L || elapsed - weatherTriedAt > RETRY_MS)) {
                    weatherTriedAt = elapsed
                    refreshWeather()
                }
                delay(TICK_MS)
            }
        } finally {
            inputSource.stop()
            musicSource.stop()
            music = null
        }
    }

    private fun loadTitles() {
        titlesAllowed = Suggestions.allowed(context)
        scope.launch { titles = withContext(Dispatchers.IO) { runCatching { Suggestions.load(context).titles } }.getOrDefault(emptyMap()) }
    }

    /** What [app] recommends; empty too if that is switched off. */
    fun titles(app: AppEntry): List<Title> = if (app.packageName in quietApps) emptyList() else titles[app.packageName].orEmpty()

    fun canRecommend(app: AppEntry) = app.packageName in Suggestions.APPS
    fun recommends(app: AppEntry) = titlesAllowed && app.packageName !in quietApps

    /** One of the three apps is here, Android hasn't been asked yet, and nobody has said no. */
    val hintTitles: Boolean get() = !titlesAllowed && TITLES_HINT !in answered && apps.any(::canRecommend)
    val hintMusic: Boolean get() = !musicAllowed && showMusic && MUSIC_HINT !in answered && apps.any { it.packageName in MusicSource.PLAYERS }

    private fun answer(hint: String) {
        store.answer(hint)
        answered = answered + hint
    }

    fun allowTitles() {
        askForTitles()
    }

    /** What the person said to Android's question. */
    fun titlesAnswered() {
        answer(TITLES_HINT)
        loadTitles()
        if (!Suggestions.allowed(context)) say("Ohne die Erlaubnis bleiben die Empfehlungen aus.")
    }

    fun toggleTitles() {
        val app = chosen ?: return
        when {
            !titlesAllowed -> {
                quietApps = quietApps - app.packageName
                askForTitles()
            }
            app.packageName in quietApps -> quietApps = quietApps - app.packageName
            else -> quietApps = quietApps + app.packageName
        }
        store.quietApps = quietApps
    }

    fun openTitle(title: Title) {
        if (!Suggestions.open(context, title)) {
            apps.firstOrNull { it.packageName == title.packageName }?.let(::openApp) ?: say("Der Titel lässt sich nicht öffnen.")
        }
    }

    fun setUpMusic() {
        answer(MUSIC_HINT)
        if (Apps.openSettings(context, MUSIC_SETTINGS)) return
        screen = Screen.MUSIC_ACCESS
    }

    fun toggleMusic() {
        if (showMusic && musicAllowed) {
            showMusic = false
            musicSource.stop()
            music = null
        } else {
            showMusic = true
            if (!musicAllowed) setUpMusic()
        }
        store.showMusic = showMusic
    }

    fun playOrPause() {
        musicSource.playOrPause()
    }

    fun nextSong() {
        musicSource.next()
    }

    fun openMusic() {
        apps.firstOrNull { it.packageName == musicSource.packageName }?.let(::openApp)
    }

    private fun refreshWeather() {
        val here = place ?: return
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { WeatherService.now(here) } }
                .onSuccess {
                    // The place may have been changed meanwhile.
                    if (place == here) {
                        weather = it
                        store.weather = it
                    }
                }
                .onFailure { Journal.note(context, "Wetter nicht erreichbar: ${it.javaClass.simpleName}") }
        }
    }

    fun arrive() {
        arrivals++
    }

    /** The Home key. On the start page already, or last on a button like Ausschalten: to the first app. */
    fun homePressed(wasAway: Boolean) {
        if ((screen == Screen.HOME && !wasAway) || lastFocus in TOOL_IDS) lastFocus = null
        goHome()
        arrive()
    }

    fun goHome() {
        if (screen == Screen.MOVE) store.favourites = order
        screen = Screen.HOME
        chosen = null
    }

    /** Back: one step, never out of the start page. */
    fun back() = when (screen) {
        Screen.PLACE, Screen.MUSIC_ACCESS -> screen = Screen.QUICK
        Screen.MENU -> if (menuFrom == Screen.ALL) screen = Screen.ALL else goHome()
        Screen.HOME -> Unit
        else -> goHome()
    }

    fun show(target: Screen) {
        screen = target
    }

    fun openApp(app: AppEntry) {
        if (!Apps.open(context, app.id)) say("${app.name} lässt sich nicht öffnen.")
    }

    fun openMenu(app: AppEntry) {
        if (screen != Screen.HOME && screen != Screen.ALL) return
        menuFrom = screen
        chosen = app
        screen = Screen.MENU
    }

    fun isFavourite(app: AppEntry) = app.id in order

    fun startMoving() {
        lastFocus = chosen?.id
        screen = Screen.MOVE
    }

    fun move(by: Int) {
        val app = chosen ?: return
        // Only among those that are installed: a gap would look like a key that does nothing.
        val shown = favourites.map { it.id }
        order = Apps.moved(shown, app.id, by) + order.filterNot { it in shown }
    }

    fun toggleFavourite() {
        val app = chosen ?: return
        if (app.id in order) {
            saveOrder(order - app.id)
            if (menuFrom == Screen.HOME) lastFocus = null
        } else {
            saveOrder(order + app.id)
            lastFocus = app.id
        }
        goHome()
    }

    private fun saveOrder(ids: List<String>) {
        order = ids
        store.favourites = ids
    }

    fun toggleStartApp() {
        val app = chosen ?: return
        startApp = if (startApp == app.id) null else app.id
        store.startApp = startApp
    }

    fun showInfo() {
        chosen?.let { if (!Apps.showInfo(context, it)) say("Dein TV hat dafür keine Seite.") }
        goHome()
    }

    fun uninstall() {
        chosen?.let { if (!Apps.uninstall(context, it)) say("${it.name} lässt sich hier nicht deinstallieren.") }
        goHome()
    }

    fun openInput(input: TvInput) {
        if (!inputSource.open(input)) say("${input.name} lässt sich nicht öffnen.")
    }

    fun openSettings(vararg actions: String) {
        if (!Apps.openSettings(context, *actions, android.provider.Settings.ACTION_SETTINGS)) say("Die Einstellungen lassen sich nicht öffnen.")
    }

    fun toggleWeather() {
        if (!showWeather || place == null) {
            showWeather = true
            store.showWeather = true
            if (place == null) screen = Screen.PLACE else refreshWeather()
        } else {
            showWeather = false
            store.showWeather = false
        }
    }

    fun choose(newPlace: Place) {
        place = newPlace
        store.place = newPlace
        weather = null
        store.weather = null
        showWeather = true
        store.showWeather = true
        refreshWeather()
        screen = Screen.QUICK
    }

    fun toggleRing() {
        showRing = !showRing
        store.showRing = showRing
    }

    fun toggleGreeting() {
        showGreeting = !showGreeting
        store.showGreeting = showGreeting
    }

    fun toggleLight() {
        lightByDay = !lightByDay
        store.lightByDay = lightByDay
    }

    /** 0 for off. */
    fun setSleep(minutes: Int) {
        val service = HomeService.running
        if (minutes > 0 && service == null) {
            say("Schalte zuerst die Bedienungshilfe ein, dann geht der Sleeptimer.")
            return
        }
        store.sleepAt = if (minutes == 0) 0 else System.currentTimeMillis() + minutes * 60_000L
        sleepAt = store.sleepAt
        sleepMinutes = minutes
        service?.planSleep()
    }

    fun switchOff() {
        when (HomeService.running?.switchOff()) {
            null -> say("Schalte zuerst die Bedienungshilfe ein, dann geht das Ausschalten.")
            false -> say("Dein TV lässt sich so nicht ausschalten.")
            // Not left on this button: the next OK would switch it off again.
            true -> homePressed(wasAway = true)
        }
    }

    private fun say(text: String) {
        message = text
        scope.launch {
            delay(5_000)
            if (message == text) message = null
        }
    }

    companion object {
        const val QUICK_ID = "schnell"
        const val REST_ID = "ruhe"
        const val OFF_ID = "aus"
        const val SONG_ID = "musik"
        const val PAUSE_ID = "musik-pause"
        const val NEXT_ID = "musik-weiter"
        private val TOOL_IDS = setOf(QUICK_ID, REST_ID, OFF_ID, SONG_ID, PAUSE_ID, NEXT_ID)
        const val TITLES_HINT = "empfehlungen"
        const val MUSIC_HINT = "spotify"
        private const val MUSIC_SETTINGS = "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"
        private const val TITLES_MS = 5 * 60_000L
        private const val TICK_MS = 1_000L
        private const val RETRY_MS = 5 * 60_000L
    }
}
