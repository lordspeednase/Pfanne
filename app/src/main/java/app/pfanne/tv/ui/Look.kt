package app.pfanne.tv.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** The start page's colours: a black pan by night, a bright kitchen by day. */
@Immutable
data class Look(
    val background: Color, val ink: Color, val quiet: Color, val card: Color, val panel: Color, val fill: Color, val line: Color,
    /** The one thing in focus. */
    val plate: Color, val onPlate: Color,
    val pan: Color, val panInside: Color, val track: Color, val greeting: Color, val veil: Color, val danger: Color, val onDanger: Color
) {
    companion object {
        val Night = Look(
            background = Color(0xFF0C0C0E), ink = Color(0xFFF7F5F0), quiet = Color(0xFFB4B2AC), card = Color(0xFF18181B), panel = Color(0xFF18181C),
            fill = Color(0xFF26262B), line = Color(0xFF34343A), plate = Color(0xFFFFFFFF), onPlate = Color(0xFF111113), pan = Color(0xFF17171A),
            panInside = Color(0xFF1F1F23), track = Color(0xFF222226), greeting = Color(0xFFFFB81F), veil = Color(0xAD08080A),
            danger = Color(0xFF3A1E1D), onDanger = Color(0xFFFFB4AC)
        )
        val Day = Look(
            background = Color(0xFFF1F1F3), ink = Color(0xFF141416), quiet = Color(0xFF5A5A61), card = Color(0xFFFFFFFF), panel = Color(0xFFFFFFFF),
            fill = Color(0xFFECECEF), line = Color(0xFFDCDCE1), plate = Color(0xFF141416), onPlate = Color(0xFFFFFFFF), pan = Color(0xFF2A2A2F),
            panInside = Color(0xFF37373D), track = Color(0xFFDADADF), greeting = Color(0xFF8A5A00), veil = Color(0x59141416),
            danger = Color(0xFFFBE4E2), onDanger = Color(0xFFA32018)
        )
    }
}

val LocalLook = staticCompositionLocalOf { Look.Night }
val Yolk = Color(0xFFFFB81F)
val OnYolk = Color(0xFF1A1204)
val Ready = Color(0xFF34A853)
