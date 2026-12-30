package com.supersantsikhi.app.ui

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration.UI_MODE_TYPE_MASK
import android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import com.supersantsikhi.app.R
import com.supersantsikhi.app.game.Level

// ---------- colour ----------

val Night = Color(0xFF050A2B)       // the dark edge of the studio
val Royal = Color(0xFF1F46C8)       // its blue light
val Panel = Color(0xFF07194A)       // boxes and bars
val PanelUp = Color(0xFF14327F)     // a box on a box
val Line = Color(0xFF7F97E6)        // the lit edge round them
val Kesri = Color(0xFFFF9A1F)
val KesriLight = Color(0xFFFFD79A)
val Sky = Color(0xFF35B9F2)         // lifeline rings
val Pale = Color(0xFFF5F7FF)
val Dark = Color(0xFF14092B)        // words on kesri
val Leaf = Color(0xFF7BE59B)
val Right = Color(0xFF177F41)
val Wrong = Color(0xFFB3202C)

val Level.ground get() = Color(colour)
/** Dark enough for white words. */
val TEAM_COLOURS = listOf(0xFFC94C06, 0xFFC21A58, 0xFF12717F, 0xFF55740F, 0xFF3450A8, 0xFF8A2C2C).map(::Color)
val TEAM_NAMES = listOf("Team Kesri", "Team Rani", "Team Ferozi", "Team Mehndi", "Team Neela", "Team Laal")

// ---------- type: both families come from Ek Type, and both speak Gurmukhi ----------

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val Paaji = FontFamily(
    Font(R.font.baloo_paaji, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.baloo_paaji, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
)
val Mukta = FontFamily(Font(R.font.mukta_medium, FontWeight.Medium), Font(R.font.mukta_bold, FontWeight.Bold))

private val tight = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)
fun title(size: TextUnit, color: Color) = TextStyle(
    fontFamily = Paaji, fontWeight = FontWeight.ExtraBold, fontSize = size, lineHeight = size * 1.08f, color = color, lineHeightStyle = tight,
)
fun body(size: TextUnit, color: Color, bold: Boolean = false) = TextStyle(
    fontFamily = Mukta, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium, fontSize = size,
    lineHeight = size * 1.32f, color = color, lineHeightStyle = tight,
)

// ---------- icons, on a 24 grid ----------

object Icons {
    const val CAST = "M21 3H3C1.9 3 1 3.9 1 5V8H3V5H21V19H14V21H21C22.1 21 23 20.1 23 19V5C23 3.9 22.1 3 21 3ZM1 18V21H4C4 19.34 2.66 18 1 18ZM1 14V16C3.76 16 6 18.24 6 21H8C8 17.13 4.87 14 1 14ZM1 10V12C5.97 12 10 16.03 10 21H12C12 14.92 7.07 10 1 10Z"
    const val CLOSE = "M5.6 3.5L12 9.9L18.4 3.5L20.5 5.6L14.1 12L20.5 18.4L18.4 20.5L12 14.1L5.6 20.5L3.5 18.4L9.9 12L3.5 5.6Z"
    const val BACK = "M14.5 3.5L17 6L11 12L17 18L14.5 20.5L6 12Z"
    const val NEXT = "M9.5 3.5L7 6L13 12L7 18L9.5 20.5L18 12Z"
    const val CHECK = "M9.3 19.2L2.8 12.7L5.4 10.1L9.3 14L18.6 4.8L21.2 7.4Z"
    const val SPEAKER = "M3 9V15H7L13 20V4L7 9ZM15.5 8.2V15.8C17 15 18 13.6 18 12S17 9 15.5 8.2ZM15.5 3.6V5.7C18.2 6.6 20 9 20 12S18.2 17.4 15.5 18.3V20.4C19.3 19.4 22 16 22 12S19.3 4.6 15.5 3.6Z"
    const val HALF = "M12 1.5L22.5 12L12 22.5ZM10.5 4.6V7.6L6 12L10.5 16.4V19.4L3.1 12Z"
    const val PEOPLE = "M12 3.5A3.6 3.6 0 1 1 12 10.7A3.6 3.6 0 1 1 12 3.5ZM5 6.5A2.7 2.7 0 1 1 5 11.9A2.7 2.7 0 1 1 5 6.5ZM19 6.5A2.7 2.7 0 1 1 19 11.9A2.7 2.7 0 1 1 19 6.5ZM12 12.2C15.6 12.2 18 14.4 18 17.6V20.5H6V17.6C6 14.4 8.4 12.2 12 12.2ZM4.9 13.2C5.5 13.2 6 13.3 6.4 13.4C5 14.5 4.3 16 4.3 18V19H.8V17.2C.8 14.8 2.5 13.2 4.9 13.2ZM19.1 13.2C21.5 13.2 23.2 14.8 23.2 17.2V19H19.7V18C19.7 16 19 14.5 17.6 13.4C18 13.3 18.5 13.2 19.1 13.2Z"
    const val SWAP = "M7 3L2 8L7 13V9.6H15V6.4H7ZM17 11V14.4H9V17.6H17V21L22 16Z"
    const val PLAY = "M6 3.2C6 2.4 6.9 1.9 7.6 2.3L21 11C21.7 11.5 21.7 12.5 21 13L7.6 21.7C6.9 22.1 6 21.6 6 20.8Z"
    const val GEAR = "M10.2 1.5H13.8L14.4 4.6L16.4 5.5L19 3.7L21.5 6.2L19.7 8.8L20.4 10.7L23.5 11.3V13.8L20.4 14.4L19.6 16.3L21.4 18.9L18.9 21.4L16.3 19.6L14.4 20.4L13.8 23.5H10.2L9.6 20.4L7.7 19.6L5.1 21.4L2.6 18.9L4.4 16.3L3.6 14.4L.5 13.8V11.3L3.6 10.7L4.4 8.8L2.6 6.2L5.1 3.7L7.7 5.5L9.6 4.6ZM12 8.3A4 4 0 1 0 12 16.7A4 4 0 1 0 12 8.3Z"
    const val TROPHY = "M6 2H18V4H22V7C22 10 20 12 17.4 12.3C16.5 14 15 15.2 13.2 15.7V18.5H17V22H7V18.5H10.8V15.7C9 15.2 7.5 14 6.6 12.3C4 12 2 10 2 7V4H6ZM6 6.3H4.3V7C4.3 8.6 5 9.6 6 9.9ZM18 6.3V9.9C19 9.6 19.7 8.6 19.7 7V6.3Z"
    const val STAR = "M12 1.5L15.1 8.3L22.5 9.2L17 14.2L18.5 21.5L12 17.9L5.5 21.5L7 14.2L1.5 9.2L8.9 8.3Z"
    const val MINUS = "M4 10.2H20V13.8H4Z"
    const val PLUS = "M10.2 4H13.8V10.2H20V13.8H13.8V20H10.2V13.8H4V10.2H10.2Z"
}

@Composable
fun Icon(path: String, tint: Color, size: Dp = 24.dp) {
    val p = remember(path) { PathParser().parsePathString(path).toPath().apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd } }
    Canvas(Modifier.size(size)) { scale(this.size.width / 24f, pivot = Offset.Zero) { drawPath(p, tint) } }
}

// ---------- the stage ----------

/** The studio: dark, with a pool of light behind the action and a few soft beams from above. */
fun Modifier.stage(glow: Color = Royal): Modifier = stage { glow }

/** The same with lights that change. [glow] is only read while drawing, so a fade repaints this and nothing else. */
fun Modifier.stage(glow: () -> Color): Modifier = drawWithCache {
    val c = Offset(size.width / 2, size.height * .36f); val r = maxOf(size.width, size.height) * .78f
    val beams = (-3..3).map { k ->
        val top = size.width * (.5f + k * .11f); val foot = size.width * (.5f + k * .46f); val w = size.width * .09f
        Path().apply { moveTo(top - w * .12f, 0f); lineTo(top + w * .12f, 0f); lineTo(foot + w, size.height); lineTo(foot - w, size.height); close() }
    }
    val light = Brush.verticalGradient(listOf(Color.White.copy(alpha = .10f), Color.White.copy(alpha = 0f)), 0f, size.height * .72f)
    onDrawBehind {
        val g = glow()
        drawRect(Night)
        drawRect(Brush.radialGradient(listOf(g.copy(alpha = .95f), g.copy(alpha = .5f), g.copy(alpha = 0f)), c, r))
        beams.forEach { drawPath(it, light) }
    }
}

/** A bar that comes to a point at both ends. */
object Pointed : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val tip = minOf(size.height * .36f, size.width * .12f, with(density) { 26.dp.toPx() }); val h = size.height
        return Outline.Generic(Path().apply {
            moveTo(0f, h / 2); lineTo(tip, 0f); lineTo(size.width - tip, 0f); lineTo(size.width, h / 2); lineTo(size.width - tip, h); lineTo(tip, h); close()
        })
    }
}

/** The wire each bar hangs on, running off both sides of the screen. */
fun Modifier.wire(): Modifier = drawBehind { drawLine(Line.copy(alpha = .75f), Offset(-130.dp.toPx(), size.height / 2), Offset(size.width + 130.dp.toPx(), size.height / 2), 2.dp.toPx()) }

fun Modifier.box(shape: Shape = RoundedCornerShape(12.dp), fill: Color = Panel, edge: Color = Line): Modifier = background(fill, shape).border(2.dp, edge, shape)

/** One star for every right answer: fifteen of them, in rows of five. The last one won spins in. */
@Composable
fun Stars(done: Int, size: Dp, modifier: Modifier = Modifier) {
    val spin = remember(done) { Animatable(0f) }
    LaunchedEffect(done) { spin.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
    Column(modifier.box(RoundedCornerShape(16.dp)).padding(size * .45f).clearAndSetSemantics { contentDescription = "$done of 15 stars" }, verticalArrangement = Arrangement.spacedBy(size * .3f)) {
        (0..2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(size * .35f)) {
                (row * 5 until row * 5 + 5).forEach { i ->
                    val last = i == done - 1
                    Box(if (last) Modifier.graphicsLayer { scaleX = spin.value; scaleY = spin.value; rotationZ = (1 - spin.value) * -140f } else Modifier) { Icon(Icons.STAR, if (i < done) Kesri else Line.copy(alpha = .28f), size) }
                }
            }
        }
    }
}

// ---------- playing with a TV remote ----------

/** Boxes and sticks describe themselves in one of two ways, so ask both. */
fun Context.isTv() = resources.configuration.uiMode and UI_MODE_TYPE_MASK == UI_MODE_TYPE_TELEVISION || packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)

/** True on a Google TV, where there is no touch: something must always be lit, and OK presses it. */
val LocalTv = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Lights this up when the screen opens, and again whenever [keys] change. Does nothing on a phone. */
@Composable
fun Modifier.startsHere(vararg keys: Any?, on: Boolean = true): Modifier {
    if (!LocalTv.current) return this
    val r = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(on, *keys) { if (on) { androidx.compose.runtime.withFrameNanos { }; runCatching { r.requestFocus() } } }
    return focusRequester(r)
}

/** Something only to be read still has to be reachable on a TV, or the page could not be scrolled to it. */
@Composable
fun Modifier.readable(shape: Shape = RoundedCornerShape(12.dp)): Modifier {
    if (!LocalTv.current) return this
    val source = remember { MutableInteractionSource() }
    val lit by source.collectIsFocusedAsState()
    return focusable(interactionSource = source).then(if (lit) Modifier.border(4.dp, Color.White, shape) else Modifier)
}

/** A white ring while this, or something in it, is lit. */
@Composable
fun Modifier.lit(shape: Shape = RoundedCornerShape(12.dp)): Modifier {
    var on by remember { mutableStateOf(false) }
    return onFocusChanged { on = it.hasFocus }.then(if (on) Modifier.border(4.dp, Color.White, shape) else Modifier)
}

/** Clear of the notch and the system bars on a phone, and of the edge that some TVs cut off. */
@Composable
fun safe(): WindowInsets = if (LocalTv.current) WindowInsets(48.dp, 26.dp, 48.dp, 26.dp) else WindowInsets.safeDrawing

// ---------- controls ----------

/** Every button is one of the show's bars. It lights up and gives a little when pressed. */
@Composable
fun Block(
    onClick: () -> Unit, modifier: Modifier = Modifier, face: Color = Panel, edge: Color = Line, shape: Shape = Pointed,
    enabled: Boolean = true, label: String? = null, padding: Dp = 20.dp, content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val lit by source.collectIsFocusedAsState()
    val haptic = LocalHapticFeedback.current
    val give by animateFloatAsState(if (pressed) .965f else if (lit) 1.03f else 1f, spring(stiffness = Spring.StiffnessHigh), label = "press")
    Row(
        modifier.graphicsLayer { scaleX = give; scaleY = give }
            .box(shape, if ((pressed || lit) && face == Panel) PanelUp else face, edge)
            .then(if (lit) Modifier.border(5.dp, Color.White, shape) else Modifier)
            .clickable(source, null, enabled = enabled, role = Role.Button) { haptic.performHapticFeedback(HapticFeedbackType.ContextClick); onClick() }
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
            .padding(horizontal = padding),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, content = content,
    )
}

@Composable
fun RoundIcon(path: String, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 48.dp) =
    Block(onClick, modifier.size(size), shape = CircleShape, label = label, padding = 0.dp) { Icon(path, Pale, size * .42f) }

@Composable
fun Shield(size: Dp, modifier: Modifier = Modifier) = Image(androidx.compose.ui.res.painterResource(R.drawable.shield), null, modifier.size(size))

@Composable
fun Cast3D(res: Int, modifier: Modifier = Modifier, label: String? = null, align: Alignment = Alignment.BottomCenter) {
    Image(androidx.compose.ui.res.painterResource(res), label, modifier, contentScale = ContentScale.Fit, alignment = align)
}

@Composable
fun Words(text: String, style: TextStyle, modifier: Modifier = Modifier, center: Boolean = false, maxLines: Int = Int.MAX_VALUE) {
    Text(text, modifier, style = style, maxLines = maxLines,
        textAlign = if (center) androidx.compose.ui.text.style.TextAlign.Center else null,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
}

fun points(n: Int): String = "%,d".format(java.util.Locale.UK, n)

/** Tablets are held further away and shared, so everything grows with the screen. The words start large, so very large text settings stop at half as big again. */
@Composable
fun Sized(content: @Composable () -> Unit) {
    val window = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val d = LocalDensity.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val tv = remember(context) { context.isTv() }
    val short = minOf(window.width, window.height) / d.density
    val k = (short / 560f).coerceIn(1f, 1.5f)
    androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides Density(d.density * k, d.fontScale.coerceAtMost(1.5f)), LocalTv provides tv, content = content)
}
