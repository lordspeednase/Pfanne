package app.pfanne.tv

/** What Pfanne does with the Home key and with the TV's own home screen. No Android, so tests can run it. */
object HomePolicy {
    const val LONG_PRESS_MS = 600L

    enum class Press {
        /** Not ours: Android gets the key. */
        PASS,
        /** Ours, but nothing to do yet. */
        HOLD,
        PFANNE,
        /** Held for a while: the way back to Google TV, whatever else happens. */
        GOOGLE
    }

    /** Follows one key from down to up. */
    class KeyWatcher {
        private var down: Int? = null

        fun onKey(code: Int, isDown: Boolean, heldMs: Long, homeKeys: Set<Int>): Press {
            if (code !in homeKeys) return Press.PASS
            if (isDown) {
                down = code
                return Press.HOLD
            }
            // Pressed before the service came up: Android saw the down, so it gets the up too.
            if (down != code) return Press.PASS
            down = null
            return if (heldMs >= LONG_PRESS_MS) Press.GOOGLE else Press.PFANNE
        }
    }

    /**
     * Stops Pfanne and the TV's home screen from pushing each other away for ever: after
     * [LIMIT] times within [WINDOW_MS], Google TV stays for [PAUSE_MS].
     */
    class LoopGuard {
        private val times = ArrayDeque<Long>()
        private var pausedUntil = Long.MIN_VALUE

        fun mayCatch(nowMs: Long): Boolean {
            if (nowMs < pausedUntil) return false
            while (times.isNotEmpty() && nowMs - times.first() > WINDOW_MS) times.removeFirst()
            if (times.size >= LIMIT) {
                pausedUntil = nowMs + PAUSE_MS
                times.clear()
                return false
            }
            times.addLast(nowMs)
            return true
        }

        companion object {
            const val LIMIT = 4
            const val WINDOW_MS = 10_000L
            const val PAUSE_MS = 60_000L
        }
    }

    /** Keys that can't be taught as Home: without them the remote would be of little use. */
    fun teachable(code: Int): Boolean = code > 0 && code !in RESERVED

    // Back, D-pad with centre, volume, power, Enter, mute.
    private val RESERVED = setOf(4, 19, 20, 21, 22, 23, 24, 25, 26, 66, 160, 164)

    /** [list] of enabled accessibility services with [service] added; the others stay. */
    fun withService(list: String?, service: String): String {
        val entries = list.orEmpty().split(':').filter { it.isNotBlank() }
        return if (service in entries) entries.joinToString(":") else (entries + service).joinToString(":")
    }

    fun withoutService(list: String?, service: String): String =
        list.orEmpty().split(':').filter { it.isNotBlank() && it != service }.joinToString(":")
}
