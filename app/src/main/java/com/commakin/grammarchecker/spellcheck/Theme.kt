package com.commakin.grammarchecker.spellcheck

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class Palette(
    val back: Color, val card: Color, val raised: Color, val line: Color, val ink: Color, val muted: Color, val onInk: Color,
    val red: Color, val blue: Color, val gold: Color, val good: Color,
) {
    fun of(g: Group) = when (g) { Group.SPELLING -> red; Group.GRAMMAR -> blue; Group.STYLE -> gold }
}

private val Light = Palette(
    Color(0xFFEFF1F6), Color.White, Color(0xFFE3E7F0), Color(0xFFD0D6E3), Color(0xFF17203A), Color(0xFF566079), Color.White,
    Color(0xFFCB3216), Color(0xFF1F5BD8), Color(0xFF8A5B00), Color(0xFF1B7A4B),
)
private val Dark = Palette(
    Color(0xFF0F1422), Color(0xFF1A2135), Color(0xFF283149), Color(0xFF38425E), Color(0xFFF1F4FB), Color(0xFFA7B1CB), Color(0xFF17203A),
    Color(0xFFFF8A73), Color(0xFF8FB4FF), Color(0xFFFFCB52), Color(0xFF6FDBA4),
)
/** The mascot's own yellow, the same in both themes. */
val Sun = Color(0xFFFFC93C)
val SunInk = Color(0xFF17203A)

val LocalPalette = staticCompositionLocalOf { Light }
val C @Composable get() = LocalPalette.current

@OptIn(ExperimentalTextApi::class)
private fun family(file: Int) = FontFamily(listOf(400, 600, 750).map { w ->
    Font(file, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
})
val Display = family(R.font.bricolage)
val Body = family(R.font.atkinson)
val Semi = FontWeight(600)
val Heavy = FontWeight(750)
val EaseOut = CubicBezierEasing(.23f, 1f, .32f, 1f)

object T {
    val title = TextStyle(fontFamily = Display, fontSize = 30.sp, lineHeight = 35.sp, fontWeight = Heavy, letterSpacing = (-.6).sp)
    val head = TextStyle(fontFamily = Display, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = Heavy, letterSpacing = (-.2).sp)
    val number = TextStyle(fontFamily = Display, fontSize = 34.sp, lineHeight = 38.sp, fontWeight = Heavy, fontFeatureSettings = "tnum")
    val body = TextStyle(fontFamily = Body, fontSize = 16.sp, lineHeight = 23.sp)
    val write = TextStyle(fontFamily = Body, fontSize = 19.sp, lineHeight = 31.sp)
    val small = TextStyle(fontFamily = Body, fontSize = 14.sp, lineHeight = 20.sp)
}

@Composable
fun CommakinTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val p = if (dark) Dark else Light
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = p.ink, onPrimary = p.onInk, background = p.back, onBackground = p.ink, surface = p.card, onSurface = p.ink,
        surfaceVariant = p.raised, onSurfaceVariant = p.muted, outline = p.line, error = p.red, surfaceContainerHigh = p.card, inverseSurface = p.ink, inverseOnSurface = p.onInk, inversePrimary = if (dark) SunInk else Sun,
    )
    MaterialTheme(scheme) {
        CompositionLocalProvider(LocalPalette provides p, LocalTextStyle provides T.body, LocalContentColor provides p.ink, content = content)
    }
}

@Composable
fun Glyph(icon: Int, label: String? = null, tint: Color = C.ink, size: Dp = 24.dp) = Icon(painterResource(icon), label, Modifier.size(size), tint)

@Composable
fun Mascot(image: Int, size: Dp, modifier: Modifier = Modifier) = Image(painterResource(image), null, modifier.size(size))

@Composable
fun Heading(text: String, modifier: Modifier = Modifier, style: TextStyle = T.head) = Text(text, modifier.semantics { heading() }, style = style)

@Composable
fun Note(text: String, modifier: Modifier = Modifier) = Text(text, modifier, C.muted, style = T.small)

@Composable
fun Panel(modifier: Modifier = Modifier, color: Color = C.card, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(color).padding(18.dp), content = content)

@Composable
fun IconButton(icon: Int, label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) = Box(
    modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).clickable(enabled, role = Role.Button, onClick = onClick), Alignment.Center,
) { Glyph(icon, label, if (enabled) C.ink else C.muted.copy(alpha = .5f)) }

enum class Look { SOLID, SUN, QUIET }

@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, look: Look = Look.SOLID, enabled: Boolean = true, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .97f else 1f, tween(140, easing = EaseOut), label = "press")
    val (back, ink) = when (look) { Look.SOLID -> C.ink to C.onInk; Look.SUN -> Sun to SunInk; Look.QUIET -> C.raised to C.ink }
    Button(
        onClick, modifier.heightIn(min = 52.dp).graphicsLayer { scaleX = scale; scaleY = scale }, enabled, RoundedCornerShape(18.dp),
        ButtonDefaults.buttonColors(back, ink, C.raised, C.muted), contentPadding = PaddingValues(18.dp, 12.dp), interactionSource = touch,
    ) { Text(text, style = T.body, fontWeight = Heavy) }
}

@Composable
fun SwitchRow(title: String, detail: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).padding(vertical = 8.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) { Text(title, fontWeight = Semi); Note(detail) }
    Switch(on, null, colors = SwitchDefaults.colors(checkedThumbColor = SunInk, checkedTrackColor = Sun, uncheckedThumbColor = C.muted, uncheckedTrackColor = C.raised, uncheckedBorderColor = C.line))
}

@Composable
fun LinkRow(icon: Int, title: String, detail: String? = null, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(vertical = 8.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) {
    Glyph(icon)
    Column(Modifier.weight(1f)) { Text(title, fontWeight = Semi); if (detail != null) Note(detail) }
    Glyph(R.drawable.ic_next, tint = C.muted, size = 20.dp)
}

@Composable
fun Choice(text: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) = Box(
    modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).background(if (on) C.ink else C.raised)
        .selectable(on, role = Role.Tab, onClick = onClick).padding(horizontal = 12.dp), Alignment.Center,
) { Text(text, maxLines = 1, color = if (on) C.onInk else C.ink, fontWeight = Semi) }
