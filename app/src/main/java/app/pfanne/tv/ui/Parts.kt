package app.pfanne.tv.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pfanne.tv.R

/** The pieces Pfanne's screens are made of, as in Spiegelei, in the shapes of iOS settings, sized for a TV. */

/** An icon on a rounded square, as beside an iPhone setting. */
@Composable
fun IconTile(@DrawableRes icon: Int, size: Dp = 32.dp, tile: Color = Palette.Tile, tint: Color = Palette.Label) {
    Box(
        modifier = Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(tile),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.58f))
    }
}

/** A round-ended button with an optional icon; white with dark text while focused. */
@Composable
fun PillButton(text: String, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, onClick: () -> Unit) {
    Pressable(
        onClick = onClick, modifier = modifier, label = text, focusedScale = 1.05f,
        focusShape = CircleShape, focusBorderColor = Color.Transparent
    ) { state ->
        val ink = if (state.focused) Palette.OnFocus else Palette.Label
        Row(
            modifier = Modifier
                .height(36.dp)
                .clip(CircleShape)
                .background(if (state.focused) Palette.Focus else Palette.Fill)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) Icon(painterResource(icon), contentDescription = null, tint = ink, modifier = Modifier.size(17.dp))
            Text(text, color = ink, fontSize = 14.sp, fontFamily = InterText, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** Settings that belong together on one card, with a title above and a remark below. */
@Composable
fun SettingsGroup(title: String, note: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            title, color = Palette.TertiaryLabel, fontSize = 14.sp, fontFamily = InterText, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 18.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Palette.Panel),
            content = content
        )
        if (note != null) {
            Text(
                note, color = Palette.TertiaryLabel, fontSize = 13.sp, lineHeight = 18.sp, fontFamily = InterText,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp)
            )
        }
    }
}

@Composable
fun RowDivider() {
    Spacer(Modifier.padding(start = 18.dp).fillMaxWidth().height(1.dp).background(Palette.Hairline))
}

/** What a settings row shows at its end. */
sealed interface RowEnd {
    data class Value(val text: String) : RowEnd
    data class Check(val on: Boolean) : RowEnd
    data class Switch(val on: Boolean) : RowEnd
    data object Open : RowEnd
}

/** One setting: the whole row is the button, so the remote only ever goes up and down. */
@Composable
fun SettingRow(
    label: String,
    end: RowEnd,
    modifier: Modifier = Modifier,
    hint: String? = null,
    /** The hint names the recommended choice. */
    highlightHint: Boolean = false,
    warning: Boolean = false,
    onClick: () -> Unit
) {
    Pressable(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        label = listOfNotNull(label, hint, (end as? RowEnd.Value)?.text).joinToString(", "),
        role = if (end is RowEnd.Switch) Role.Switch else if (end is RowEnd.Check) Role.RadioButton else Role.Button,
        selected = when (end) {
            is RowEnd.Check -> end.on
            is RowEnd.Switch -> end.on
            else -> null
        },
        focusedScale = 1f,
        focusShape = RoundedCornerShape(12.dp),
        focusBorderColor = Color.Transparent
    ) { state ->
        val focused = state.focused
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(if (focused) Palette.Focus else Color.Transparent)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                color = if (focused) Palette.OnFocus else if (warning) Palette.Red else Palette.Label,
                fontSize = 16.sp, fontFamily = InterText, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = if (hint == null) Modifier.weight(1f).padding(vertical = 10.dp) else Modifier.padding(vertical = 10.dp)
            )
            if (hint != null) {
                Text(
                    hint,
                    color = if (focused) Color(0xFF6B5200).takeIf { highlightHint } ?: Color(0xFF5C5B57)
                    else if (highlightHint) Palette.Yolk else Palette.TertiaryLabel,
                    fontSize = 13.sp, fontFamily = InterText, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 10.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            when (end) {
                is RowEnd.Value -> Text(
                    end.text, color = if (focused) Color(0xFF3D3C39) else Palette.SecondaryLabel,
                    fontSize = 15.sp, fontFamily = InterText, maxLines = 1
                )
                is RowEnd.Check -> if (end.on) Icon(
                    painterResource(R.drawable.ion_check), contentDescription = null,
                    tint = if (focused) Palette.OnFocus else Palette.Yolk, modifier = Modifier.size(22.dp)
                )
                is RowEnd.Switch -> SwitchMark(end.on, focused)
                RowEnd.Open -> Icon(
                    painterResource(R.drawable.ion_chevron), contentDescription = null,
                    tint = if (focused) Palette.OnFocus else Palette.TertiaryLabel, modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SwitchMark(on: Boolean, focused: Boolean) {
    val track = if (on) Palette.Green else if (focused) Color(0xFF8A8A92) else Color(0xFF4A4A52)
    Box(
        modifier = Modifier.size(width = 46.dp, height = 27.dp).clip(CircleShape).background(track).padding(2.5.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(Modifier.size(22.dp).clip(CircleShape).background(Color.White))
    }
}

/** A screen's large title. */
@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, color = Palette.Label, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-0.8).sp,
        fontFamily = InterDisplay, fontWeight = FontWeight.Bold, modifier = modifier
    )
}
