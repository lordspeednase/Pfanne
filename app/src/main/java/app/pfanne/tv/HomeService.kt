package app.pfanne.tv

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent

import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import java.io.FileDescriptor
import java.io.PrintWriter

/**
 * Brings Home to Pfanne. Google TV keeps its own home screen as the default whatever is installed,
 * so this service takes the Home key before Android does, and steps in when Google TV's home screen
 * opens by itself. It asks for no window content and hears only of the TV's home screens.
 */
class HomeService : AccessibilityService() {
    private val watcher = HomePolicy.KeyWatcher()
    private val guard = HomePolicy.LoopGuard()
    private lateinit var store: Store
    private var googleHomes: Set<ComponentName> = emptySet()
    private var taughtDown: Int? = null
    private val handler = Handler(Looper.getMainLooper())
    private val sleep = Runnable {
        store.sleepAt = 0
        Journal.note(this, "Sleeptimer: Ausschalten ${if (switchOff()) "angenommen" else "abgelehnt"}")
    }
    private val sleepWarning = Runnable {
        Toast.makeText(this, "Der Fernseher geht in einer Minute aus. Abbrechen kannst du es in der Pfanne.", Toast.LENGTH_LONG).show()
    }
    private val screenOn = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // A moment later: a cast may have woken the TV, and then Spiegelei is in front.
            handler.postDelayed({ if (MainActivity.inFront) openStartApp() }, WAKE_MS)
        }
    }

    override fun onServiceConnected() {
        store = Store(this)
        running = this
        googleHomes = homes(this)
        // Window events only from the TV's home screens; no other app's.
        serviceInfo = serviceInfo.apply { packageNames = googleHomes.map { it.packageName }.distinct().toTypedArray() }
        Journal.note(this, "Bedienungshilfe läuft. Startbildschirme des TVs: ${googleHomes.joinToString { it.flattenToShortString() }.ifEmpty { "keine" }}")
        SelfRepair.schedule(this)
        registerReceiver(screenOn, IntentFilter(Intent.ACTION_SCREEN_ON))
        planSleep()
        // The TV was just switched on: its own home screen is up or about to be.
        if (store.enabled && store.catchGoogle && SystemClock.elapsedRealtime() < JUST_BOOTED_MS) {
            Journal.note(this, "TV gerade eingeschaltet, Pfanne öffnet")
            openPfanne(this)
            handler.postDelayed({ if (MainActivity.inFront) openStartApp() }, WAKE_MS)
        }
    }

    private fun openStartApp() {
        val app = store.startApp ?: return
        Journal.note(this, "Eingeschaltet, öffnet ${app.substringBefore('/')}")
        Apps.open(this, app)
    }

    /** Sets the sleep timer from the store, after a change or a restart of this service. */
    fun planSleep() {
        handler.removeCallbacks(sleep)
        handler.removeCallbacks(sleepWarning)
        val left = store.sleepAt - System.currentTimeMillis()
        if (store.sleepAt <= 0) return
        if (left <= 0) {
            // Missed while the TV was off: it did go off, so there is nothing left to do.
            store.sleepAt = 0
            return
        }
        handler.postDelayed(sleep, left)
        if (left > SLEEP_WARNING_MS) handler.postDelayed(sleepWarning, left - SLEEP_WARNING_MS)
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val isDown = event.action == KeyEvent.ACTION_DOWN
        if (teaching && isDown && HomePolicy.teachable(event.keyCode)) {
            teaching = false
            store.taughtKey = if (event.keyCode == KeyEvent.KEYCODE_HOME) 0 else event.keyCode
            Journal.note(this, "Taste gelernt: ${KeyEvent.keyCodeToString(event.keyCode)} (${event.keyCode}, Scan ${event.scanCode})")
            store.lastHomeAt = System.currentTimeMillis()
            taughtDown = event.keyCode
            return true
        }
        // Its release belongs to the lesson too, or Android would go Home with it.
        if (!isDown && event.keyCode == taughtDown) {
            taughtDown = null
            return true
        }
        if (!store.enabled) return false
        return when (watcher.onKey(event.keyCode, isDown, event.eventTime - event.downTime, store.homeKeys)) {
            HomePolicy.Press.PASS -> false
            HomePolicy.Press.HOLD -> true
            HomePolicy.Press.PFANNE -> {
                store.lastHomeAt = System.currentTimeMillis()
                Journal.note(this, "Home gedrückt (${KeyEvent.keyCodeToString(event.keyCode)}), Pfanne öffnet")
                googleWanted = false
                openPfanne(this)
                true
            }
            HomePolicy.Press.GOOGLE -> {
                store.lastHomeAt = System.currentTimeMillis()
                Journal.note(this, "Home lange gedrückt, Google TV öffnet")
                openGoogle(this)
                true
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val component = ComponentName(event.packageName?.toString() ?: return, event.className?.toString() ?: return)
        // Google TV's side panels belong to the same app: only its home screen itself counts.
        if (component !in googleHomes || !store.enabled || !store.catchGoogle || googleWanted) return
        if (!guard.mayCatch(SystemClock.elapsedRealtime())) {
            Journal.note(this, "Google TV drängt sich immer wieder vor. Pfanne lässt es kurz in Ruhe.")
            return
        }
        store.lastCatchAt = System.currentTimeMillis()
        Journal.note(this, "Google TV kam von selbst (${component.shortClassName}), Pfanne öffnet")
        openPfanne(this)
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        running = null
        handler.removeCallbacksAndMessages(null)
        runCatching { unregisterReceiver(screenOn) }
        Journal.note(this, "Bedienungshilfe wurde beendet")
        return super.onUnbind(intent)
    }

    /** Puts the TV to sleep, as its power key does; false if this Android can't. */
    fun switchOff(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)

    /** adb shell dumpsys activity service app.pfanne.tv/.HomeService */
    override fun dump(fd: FileDescriptor, writer: PrintWriter, args: Array<out String>?) = writer.println(Report.text(this))

    companion object {
        private const val JUST_BOOTED_MS = 120_000L
        private const val TEACH_MS = 10_000L
        private const val WAKE_MS = 2_500L
        private const val SLEEP_WARNING_MS = 60_000L

        /** The connected service; null while the TV has it off. */
        @Volatile var running: HomeService? = null
            private set

        /** The next key pressed becomes Home. */
        @Volatile var teaching = false
            private set

        /** The person asked for Google TV: it may stay until Home is pressed or Pfanne opened. */
        @Volatile var googleWanted = false

        fun teach() {
            teaching = true
            Handler(Looper.getMainLooper()).postDelayed({ teaching = false }, TEACH_MS)
        }

        fun component(context: Context) = ComponentName(context, HomeService::class.java)

        /** The home screens on this TV besides Pfanne, by the activities they really are. */
        fun homes(context: Context): Set<ComponentName> {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            return context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                .map { it.activityInfo }
                // Settings has an empty one, shown for a moment while the TV starts.
                .filter { it.packageName != context.packageName && !it.name.endsWith("FallbackHome") }
                .flatMap { listOfNotNull(ComponentName(it.packageName, it.name), it.targetActivity?.let { real -> ComponentName(it.packageName, real) }) }
                .toSet()
        }

        fun openPfanne(context: Context) {
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            )
        }

        /** Whether the TV's own home screen could be opened. */
        fun openGoogle(context: Context): Boolean {
            googleWanted = true
            // Android's own choice first; others, such as a recovery screen, only if that fails.
            val preferred = context.packageManager.resolveActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY
            )?.activityInfo?.let { ComponentName(it.packageName, it.name) }
            for (home in homes(context).sortedByDescending { it == preferred }) {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setComponent(home).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (runCatching { context.startActivity(intent) }.isSuccess) return true
            }
            Journal.note(context, "Kein anderer Startbildschirm lässt sich öffnen")
            return false
        }
    }
}
