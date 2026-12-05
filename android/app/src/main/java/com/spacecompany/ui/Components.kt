package com.spacecompany.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.spacecompany.game.formatCost
import com.spacecompany.game.formatRate
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.min

val PanelShape: Shape = CutCornerShape(topEnd = 14.dp)
val ButtonShape: Shape = CutCornerShape(topStart = 0.dp, topEnd = 7.dp, bottomEnd = 0.dp, bottomStart = 7.dp)

/** A hull panel: dark plate, hairline edge, one clipped corner. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    accent: Color? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .background(Hud.Panel, PanelShape)
            .border(BorderStroke(1.dp, Hud.Line), PanelShape)
            .drawBehind {
                if (accent != null) {
                    // A short accent tick on the leading edge, like a module ID marking.
                    drawRect(accent, Offset(0f, 14.dp.toPx()), Size(2.dp.toPx(), 18.dp.toPx()))
                }
            },
    ) { content() }
}

/** Corner brackets drawn around a region, a viewfinder-style frame. */
fun Modifier.brackets(color: Color = Hud.LineStrong, arm: Dp = 10.dp, stroke: Dp = 1.dp): Modifier = drawBehind {
    val a = arm.toPx()
    val s = stroke.toPx()
    val w = size.width
    val h = size.height
    for ((x, y, dx, dy) in listOf(
        listOf(0f, 0f, 1f, 1f), listOf(w, 0f, -1f, 1f), listOf(0f, h, 1f, -1f), listOf(w, h, -1f, -1f),
    )) {
        drawRect(color, Offset(if (dx > 0) x else x - a, if (dy > 0) y else y - s), Size(a, s))
        drawRect(color, Offset(if (dx > 0) x else x - s, if (dy > 0) y else y - a), Size(s, a))
    }
}

/** The four-band company livery. */
@Composable
fun Livery(modifier: Modifier = Modifier, band: Dp = 3.dp, gap: Dp = 2.dp, height: Dp = 16.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(gap)) {
        Hud.Livery.forEach { Box(Modifier.size(band, height).background(it)) }
    }
}

@Composable
fun StencilText(text: String, modifier: Modifier = Modifier, color: Color = Hud.TextDim, style: TextStyle = Stencil) {
    Text(text.uppercase(), modifier = modifier, color = color, style = style, maxLines = 1)
}

/** Section divider: label, then a hairline running to the edge. */
@Composable
fun SectionRule(label: String, modifier: Modifier = Modifier, trailing: String? = null, color: Color = Hud.TextDim) {
    Row(modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        StencilText(label, color = color)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f).height(1.dp).background(Hud.Line))
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            StencilText(trailing, color = Hud.TextFaint)
        }
    }
}

/**
 * A segmented gauge. The fill glides between the 10 updates a second at the display's
 * frame rate, so it moves continuously.
 */
@Composable
fun Gauge(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    segments: Int = 32,
    warn: Boolean = false,
) {
    val shown = rememberGlide(fraction.coerceIn(0f, 1f))
    Canvas(modifier.fillMaxWidth().height(height)) {
        val gap = 2.dp.toPx()
        val segW = (size.width - gap * (segments - 1)) / segments
        val fill = shown.floatValue * segments
        for (i in 0 until segments) {
            val x = i * (segW + gap)
            drawRect(Hud.Line, Offset(x, 0f), Size(segW, size.height))
            val part = (fill - i).coerceIn(0f, 1f)
            if (part > 0f) {
                drawRect(if (warn) Hud.Alert else color, Offset(x, 0f), Size(segW * part, size.height))
            }
        }
    }
}

@Composable
private fun rememberGlide(target: Float): MutableFloatState {
    val goal by rememberUpdatedState(target)
    val shown = remember { mutableFloatStateOf(target) }
    LaunchedEffect(Unit) {
        var last = 0L
        var speed = 0f
        var aimed = shown.floatValue
        while (true) {
            if (shown.floatValue == goal) {
                snapshotFlow { goal }.first { it != shown.floatValue }
                last = 0L
            }
            withFrameNanos { now ->
                val g = goal
                if (g != aimed) {
                    aimed = g
                    speed = abs(g - shown.floatValue) / GLIDE_MS
                }
                val dt = if (last == 0L) 16f else min((now - last) / 1e6f, 50f)
                last = now
                val pos = shown.floatValue
                shown.floatValue = if (pos < aimed) min(aimed, pos + speed * dt) else maxOf(aimed, pos - speed * dt)
            }
        }
    }
    return shown
}

private const val GLIDE_MS = 150f

/** Outlined, chamfered action button with a stencilled label. */
@Composable
fun HudButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Hud.Signal,
    filled: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val edge = if (enabled) color else Hud.LineStrong
    val bg = when {
        !enabled -> Color.Transparent
        pressed -> color.copy(alpha = 0.35f)
        filled -> color.copy(alpha = 0.16f)
        else -> Color.Transparent
    }
    Box(
        modifier
            .background(bg, ButtonShape)
            .border(1.dp, edge, ButtonShape)
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) (if (pressed) Hud.Text else color) else Hud.TextFaint,
            maxLines = 1,
        )
    }
}

/** "31 METAL · 16 WOOD", with what you can't afford dimmed red. */
@Composable
fun costText(costs: List<CostUi>): AnnotatedString = buildAnnotatedString {
    costs.forEachIndexed { i, c ->
        if (i > 0) withStyle(SpanStyle(color = Hud.TextFaint)) { append("  ·  ") }
        withStyle(SpanStyle(color = if (c.enough) Hud.Text else Hud.Alert)) { append(formatCost(c.amount)) }
        withStyle(SpanStyle(color = if (c.enough) Hud.TextDim else Hud.Alert.copy(alpha = 0.7f))) {
            append(" " + c.res.title.uppercase())
        }
    }
}

/** "+1.5 ENERGY  −1 CHARCOAL" per unit. */
@Composable
fun flowText(flows: List<FlowUi>): AnnotatedString = buildAnnotatedString {
    flows.forEachIndexed { i, f ->
        if (i > 0) append("   ")
        val positive = f.perSecond >= 0
        withStyle(SpanStyle(color = if (positive) Hud.of(f.res) else Hud.TextDim)) {
            append((if (positive) "+" else "−") + formatRate(abs(f.perSecond)))
        }
        withStyle(SpanStyle(color = Hud.TextFaint)) { append(" " + f.res.title.uppercase()) }
    }
}

/** Signed per-second rate, coloured by direction. */
@Composable
fun RateText(perSecond: Double, style: TextStyle = Readout, modifier: Modifier = Modifier) {
    val color = when {
        perSecond > 0 -> Hud.Nominal
        perSecond < 0 -> Hud.Alert
        else -> Hud.TextFaint
    }
    val sign = if (perSecond > 0) "+" else if (perSecond < 0) "−" else "±"
    Text("$sign${formatRate(abs(perSecond))}/s", style = style, color = color, modifier = modifier, maxLines = 1)
}

@Composable
fun Dot(color: Color, size: Dp = 6.dp) {
    Box(Modifier.size(size).background(color))
}

/** A labelled value block used in the HUD header. */
@Composable
fun Telemetry(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier) {
        StencilText(label, color = Hud.TextFaint)
        Spacer(Modifier.height(3.dp))
        content()
    }
}

/** Click without ripple. */
fun Modifier.tap(onClick: () -> Unit): Modifier = clickable(
    interactionSource = null,
    indication = null,
    onClick = onClick,
)

/** Slow warning blink between full and dim, for alarms. */
@Composable
fun rememberBlink(): Float {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "blink")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(600),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "alpha",
    )
    return alpha
}
