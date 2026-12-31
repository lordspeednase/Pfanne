package app.pfanne.tv

import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.decoder.Decoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ReportTest {
    @Test
    fun aLongReportStillFitsOneReadableCode() {
        val random = Random(3)
        val text = (listOf("PFANNE PROTOKOLL", "Pfanne 0.1.0", "", "ABLAUF") + List(150) { "31.12. 14:${it % 60}:${random.nextInt(60)} Ereignis ${random.nextLong()}" }).joinToString("\n")
        val code = Report.code(text)
        assertTrue(code.startsWith(Report.PREFIX) && code.length <= 1_950)
        val modules = Report.modules(text)
        val bits = BitMatrix(modules.size)
        for (y in 0 until modules.size) for (x in 0 until modules.size) if (modules[x, y]) bits.set(x, y)
        assertEquals(code, Decoder().decode(bits).text)
    }
}
