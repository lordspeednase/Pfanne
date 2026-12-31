package app.pfanne.tv

import android.Manifest
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * Turns Pfanne's accessibility service back on when the TV forgets it, as some TCL sets do every few
 * days. Only with the permission the person gave once over adb, only for this one service, and not
 * after "Pfanne aus" or with the repair switched off.
 */
object SelfRepair {
    private const val JOB_ON_CHANGE = 1
    private const val JOB_NOW_AND_THEN = 2

    fun possible(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    private fun list(context: Context): String? =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)

    /** Whether the TV has the service switched on (it may still take a moment to run). */
    fun switchedOn(context: Context): Boolean {
        val me = HomeService.component(context)
        return Settings.Secure.getInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 1 &&
            list(context).orEmpty().split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    /** Checks and, where needed and allowed, repairs; true if the service is on afterwards. */
    fun ensure(context: Context, why: String): Boolean {
        val store = Store(context)
        if (switchedOn(context)) return true
        if (!store.enabled || !store.selfRepair) return false
        if (!possible(context)) {
            Journal.note(context, "Bedienungshilfe ist aus ($why). Selbst einschalten darf Pfanne sie nicht.")
            return false
        }
        switchOn(context)
        val on = switchedOn(context)
        if (on) {
            store.repairs += 1
            store.lastRepairAt = System.currentTimeMillis()
        }
        Journal.note(context, if (on) "Bedienungshilfe wieder eingeschaltet ($why)" else "Einschalten hat nicht geklappt ($why)")
        return on
    }

    private fun switchOn(context: Context) = runCatching {
        val me = HomeService.component(context).flattenToString()
        // The list may name it in short form.
        val short = HomeService.component(context).flattenToShortString()
        val others = HomePolicy.withoutService(HomePolicy.withoutService(list(context), me), short)
        val resolver = context.contentResolver
        Settings.Secure.putString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, HomePolicy.withService(others, me))
        Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
    }.onFailure { Journal.note(context, "Einstellung nicht änderbar: ${it.message}") }

    /** Switched on in the settings but not running (its process was killed): off and on again. */
    fun restart(context: Context) {
        if (!possible(context) || !switchedOn(context) || HomeService.running != null) return
        Journal.note(context, "Bedienungshilfe ist an, läuft aber nicht. Neustart.")
        runCatching {
            val me = HomeService.component(context)
            val rest = HomePolicy.withoutService(HomePolicy.withoutService(list(context), me.flattenToString()), me.flattenToShortString())
            Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, rest)
        }
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ switchOn(context.applicationContext) }, 1_000)
    }

    /** Looks as soon as the setting changes, and every quarter of an hour in case that was missed. */
    fun schedule(context: Context) {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        val job = ComponentName(context, RepairJob::class.java)
        runCatching {
            scheduler.schedule(
                JobInfo.Builder(JOB_ON_CHANGE, job)
                    .addTriggerContentUri(JobInfo.TriggerContentUri(Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), 0))
                    .setTriggerContentUpdateDelay(1_000).setTriggerContentMaxDelay(5_000).build()
            )
            if (scheduler.getPendingJob(JOB_NOW_AND_THEN) == null) {
                scheduler.schedule(JobInfo.Builder(JOB_NOW_AND_THEN, job).setPeriodic(15 * 60_000L).setPersisted(true).build())
            }
        }.onFailure { Journal.note(context, "Überwachung nicht möglich: ${it.message}") }
    }
}

class RepairJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        SelfRepair.ensure(this, "Prüfung im Hintergrund")
        // A job for a change runs once: the next change needs a new one.
        SelfRepair.schedule(this)
        return false
    }

    override fun onStopJob(params: JobParameters) = false
}

/** After the TV starts or Pfanne was updated. */
class StartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val why = when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> "TV gestartet"
            Intent.ACTION_MY_PACKAGE_REPLACED -> "Pfanne aktualisiert"
            else -> return
        }
        Journal.note(context, why)
        SelfRepair.ensure(context, why)
        SelfRepair.schedule(context)
    }
}
