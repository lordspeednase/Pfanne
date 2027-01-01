package app.pfanne.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.pfanne.tv.ui.PfanneTheme
import app.pfanne.tv.ui.StartPage
import kotlinx.coroutines.launch
import java.io.FileDescriptor
import java.io.PrintWriter

class MainActivity : ComponentActivity() {
    private lateinit var model: HomeModel
    /** When it last came back from another app or a dark screen. */
    private var startedAt = 0L
    private var started = false

    private val askForTitles = registerForActivityResult(ActivityResultContracts.RequestPermission()) { model.titlesAnswered() }

    /** Installed, updated or removed: the lists follow. */
    private val packages = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = model.reloadApps()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model = HomeModel(applicationContext, lifecycleScope) { runCatching { askForTitles.launch(Suggestions.PERMISSION) } }
        SelfRepair.schedule(this)
        registerReceiver(
            packages,
            IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addDataScheme("package")
            }
        )
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.RESUMED) { model.keepFresh() } }
        setContent {
            PfanneTheme {
                // A home screen has nothing behind it: Back only ever returns to the start page.
                BackHandler { model.back() }
                StartPage(model)
                LaunchedEffect(Unit) { model.arrive() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home pressed: from anywhere in Pfanne to its start page.
        // Android starts the page before it hands over the key press.
        model.homePressed(wasAway = !started || SystemClock.elapsedRealtime() - startedAt < 1_500)
    }

    override fun onResume() {
        super.onResume()
        inFront = true
        HomeService.googleWanted = false
        SelfRepair.ensure(this, "Pfanne geöffnet")
        // Switched on but not running a while later: the TV killed it.
        window.decorView.postDelayed({ if (!isDestroyed) SelfRepair.restart(this) }, 10_000)
    }

    override fun onPause() {
        inFront = false
        super.onPause()
    }

    override fun onStart() {
        super.onStart()
        started = true
        startedAt = SystemClock.elapsedRealtime()
    }

    override fun onStop() {
        started = false
        super.onStop()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(packages) }
        super.onDestroy()
    }

    /** adb shell dumpsys activity app.pfanne.tv */
    override fun dump(prefix: String, fd: FileDescriptor?, writer: PrintWriter, args: Array<out String>?) = writer.println(Report.text(this))

    companion object {
        @Volatile var inFront = false
            private set
    }
}
