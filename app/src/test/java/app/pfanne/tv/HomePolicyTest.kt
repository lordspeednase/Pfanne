package app.pfanne.tv

import app.pfanne.tv.HomePolicy.Press
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomePolicyTest {
    private val home = 3
    private val keys = setOf(home)

    @Test
    fun aShortPressOpensPfanneOnRelease() {
        val watcher = HomePolicy.KeyWatcher()
        assertEquals(Press.HOLD, watcher.onKey(home, true, 0, keys))
        assertEquals(Press.PFANNE, watcher.onKey(home, false, 90, keys))
    }

    @Test
    fun aLongPressAlwaysLeadsToGoogle() {
        val watcher = HomePolicy.KeyWatcher()
        watcher.onKey(home, true, 0, keys)
        // A held key repeats.
        assertEquals(Press.HOLD, watcher.onKey(home, true, 500, keys))
        assertEquals(Press.GOOGLE, watcher.onKey(home, false, 700, keys))
    }

    @Test
    fun otherKeysAndHalfPressesGoToAndroid() {
        val watcher = HomePolicy.KeyWatcher()
        assertEquals(Press.PASS, watcher.onKey(23, true, 0, keys))
        assertEquals(Press.PASS, watcher.onKey(23, false, 50, keys))
        assertEquals(Press.PASS, watcher.onKey(home, false, 50, keys))
        assertEquals(Press.HOLD, watcher.onKey(284, true, 0, keys + 284))
        assertEquals(Press.PFANNE, watcher.onKey(284, false, 50, keys + 284))
    }

    @Test
    fun aTugOfWarEndsForAWhile() {
        val guard = HomePolicy.LoopGuard()
        repeat(HomePolicy.LoopGuard.LIMIT) { assertTrue(guard.mayCatch(it * 1_000L)) }
        assertFalse(guard.mayCatch(5_000))
        assertFalse(guard.mayCatch(60_000))
        assertTrue(guard.mayCatch(66_000))
        // Now and then is fine for as long as it likes.
        val calm = HomePolicy.LoopGuard()
        repeat(50) { assertTrue(calm.mayCatch(it * 5_000L)) }
    }

    @Test
    fun backArrowsVolumeAndPowerCantBeTaught() {
        for (code in listOf(4, 19, 20, 21, 22, 23, 24, 25, 26, 66, 0, -1)) assertFalse("$code", HomePolicy.teachable(code))
        for (code in listOf(3, 284, 170, 82)) assertTrue("$code", HomePolicy.teachable(code))
    }

    @Test
    fun otherAccessibilityServicesStay() {
        val me = "app.pfanne.tv/app.pfanne.tv.HomeService"
        assertEquals(me, HomePolicy.withService(null, me))
        assertEquals("a/b:$me", HomePolicy.withService("a/b", me))
        assertEquals("a/b:$me:c/d", HomePolicy.withService("a/b:$me:c/d", me))
        assertEquals("a/b:c/d", HomePolicy.withoutService("a/b:$me:c/d", me))
        assertEquals("", HomePolicy.withoutService(null, me))
    }
}
