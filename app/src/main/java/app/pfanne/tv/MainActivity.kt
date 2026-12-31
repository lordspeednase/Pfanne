package app.pfanne.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import app.pfanne.tv.ui.PfanneTheme
import app.pfanne.tv.ui.TestScreen
import java.io.FileDescriptor
import java.io.PrintWriter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SelfRepair.schedule(this)
        setContent {
            PfanneTheme {
                // A home screen has nothing behind it to go back to.
                BackHandler { }
                TestScreen()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        HomeService.googleWanted = false
        SelfRepair.ensure(this, "Pfanne geöffnet")
        // Switched on but not running a moment later: the TV killed it.
        window.decorView.postDelayed({ if (!isDestroyed) SelfRepair.restart(this) }, 10_000)
    }

    /** adb shell dumpsys activity app.pfanne.tv */
    override fun dump(prefix: String, fd: FileDescriptor?, writer: PrintWriter, args: Array<out String>?) = writer.println(Report.text(this))
}
