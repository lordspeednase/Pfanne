package app.pfanne.tv

import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.os.Handler
import android.os.Looper

/** An HDMI socket or a device on one, as Android names it. */
data class TvInput(val id: String, val name: String, val kind: String, val signal: Signal, val isDevice: Boolean)

enum class Signal { ON, STANDBY, OFF }

/** The TV's inputs. What they report and whether apps may switch to them differs by maker. */
class Inputs(private val context: Context) {
    private val manager = context.getSystemService(TvInputManager::class.java)
    private var callback: TvInputManager.TvInputCallback? = null

    val available get() = manager != null

    fun list(): List<TvInput> = runCatching {
        manager?.tvInputList.orEmpty().filter { it.isPassthroughInput }.map { info ->
            TvInput(
                id = info.id,
                name = (info.loadCustomLabel(context) ?: info.loadLabel(context))?.toString().orEmpty().ifBlank { info.id },
                kind = kind(info.type),
                signal = when (manager!!.getInputState(info.id)) {
                    TvInputManager.INPUT_STATE_CONNECTED -> Signal.ON
                    TvInputManager.INPUT_STATE_CONNECTED_STANDBY -> Signal.STANDBY
                    else -> Signal.OFF
                },
                isDevice = info.parentId != null
            )
        }.sortedBy { it.name }
    }.onFailure { Journal.note(context, "Eingänge nicht lesbar: ${it.message}") }.getOrDefault(emptyList())

    /** Shows [input] as the TV's own source menu would; false if no app takes it. */
    fun open(input: TvInput): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(input.id)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val target = intent.resolveActivity(context.packageManager)?.flattenToShortString()
        return runCatching { context.startActivity(intent) }
            .onSuccess { Journal.note(context, "Eingang ${input.name}: geöffnet mit ${target ?: "?"}") }
            .onFailure { Journal.note(context, "Eingang ${input.name}: geht nicht (${it.javaClass.simpleName}: ${it.message?.take(80)})") }
            .isSuccess
    }

    fun watch(onChange: () -> Unit) {
        val changes = object : TvInputManager.TvInputCallback() {
            override fun onInputStateChanged(inputId: String, state: Int) {
                Journal.note(context, "Eingang $inputId meldet Zustand $state")
                onChange()
            }
            override fun onInputAdded(inputId: String) = onChange()
            override fun onInputRemoved(inputId: String) = onChange()
        }
        callback = changes
        runCatching { manager?.registerCallback(changes, Handler(Looper.getMainLooper())) }
    }

    fun stop() {
        callback?.let { runCatching { manager?.unregisterCallback(it) } }
        callback = null
    }

    private fun kind(type: Int) = when (type) {
        TvInputInfo.TYPE_HDMI -> "HDMI"
        TvInputInfo.TYPE_COMPOSITE -> "AV"
        TvInputInfo.TYPE_COMPONENT -> "Komponente"
        TvInputInfo.TYPE_VGA -> "VGA"
        TvInputInfo.TYPE_DISPLAY_PORT -> "DisplayPort"
        TvInputInfo.TYPE_TUNER -> "Tuner"
        else -> "Typ $type"
    }
}
