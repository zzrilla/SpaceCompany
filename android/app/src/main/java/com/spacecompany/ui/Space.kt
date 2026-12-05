package com.spacecompany.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spacecompany.game.Region
import com.spacecompany.game.Res
import com.spacecompany.game.formatAmount
import com.spacecompany.game.formatCost
import com.spacecompany.game.formatDuration
import kotlin.math.ln

/** The Solar System tab: a trajectory map, the launch vehicle, fuel production and destinations. */
@Composable
fun SolarSystemScreen(ui: GameUi, vm: GameViewModel) {
    val space = ui.space
    val inner = space.planets.filter { it.region == Region.Inner && it.visible }
    val outer = space.planets.filter { it.region == Region.Outer && it.visible }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "map") { TrajectoryMap(space) }
        item(key = "rocket") { RocketPanel(space, vm, Modifier.animateItem()) }
        item(key = "fuel") { FuelModule(space, vm, Modifier.animateItem()) }
        if (inner.isNotEmpty()) {
            item(key = "inner") { SectionRule("Inner Solar System", Modifier.padding(top = 8.dp), color = Hud.TextFaint) }
            items(inner, key = { it.id }) { PlanetCard(it, space.fuel.amount, vm, Modifier.animateItem()) }
        }
        if (outer.isNotEmpty()) {
            item(key = "outer") { SectionRule("Outer Solar System", Modifier.padding(top = 8.dp), color = Hud.TextFaint) }
            items(outer, key = { it.id }) { PlanetCard(it, space.fuel.amount, vm, Modifier.animateItem()) }
        }
        item(key = "hint") {
            val hint = when {
                space.rocket != RocketState.Launched -> "Launch the rocket to reach the Moon and the inner planets."
                outer.isEmpty() -> "Explore the Asteroid Belt to chart a course to the outer planets."
                else -> null
            }
            if (hint != null) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp).brackets().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StencilText("Next", color = Hud.Signal)
                    Spacer(Modifier.width(12.dp))
                    Text(hint, style = MaterialTheme.typography.bodySmall, color = Hud.TextDim)
                }
            }
        }
    }
}

/** Bodies on the map, at their distance from the Sun in AU (log scale). */
private class Body(
    val id: String?,
    val label: String,
    val au: Double,
    val color: Color,
    val radius: Float,
    /** Close neighbours take turns above and below the line so labels never collide. */
    val above: Boolean = false,
)

private val bodies = listOf(
    Body("Venus", "VEN", 0.72, Hud.of(Res.Methane), 4.5f, above = true),
    Body(null, "EARTH", 1.0, Hud.Blue, 5f),
    Body("Mars", "MAR", 1.52, Hud.Signal, 4f),
    Body("AsteroidBelt", "AST", 2.7, Hud.of(Res.Gold), 0f),
    Body("Jupiter", "JUP", 5.2, Hud.of(Res.Hydrogen), 8f),
    Body("Saturn", "SAT", 9.5, Hud.of(Res.Helium), 7f),
    Body("Pluto", "PLU", 39.5, Hud.of(Res.Ice), 3f, above = true),
    Body("KuiperBelt", "KBO", 46.0, Hud.TextDim, 0f),
)

@Composable
private fun TrajectoryMap(space: SpaceUi) {
    val measurer = rememberTextMeasurer()
    val byId = space.planets.associateBy { it.id }
    val label = TextStyle(fontFamily = PlexMono, fontSize = 9.sp, letterSpacing = 0.8.sp)
    Panel {
        Column(Modifier.padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StencilText("Trajectory · Sol", color = Hud.TextDim, modifier = Modifier.weight(1f))
                val surveyed = space.planets.count { it.explored && !it.laterStage }
                val total = space.planets.count { !it.laterStage }
                StencilText("$surveyed / $total surveyed", color = Hud.TextFaint)
            }
            Spacer(Modifier.height(8.dp))
            Canvas(Modifier.fillMaxWidth().height(92.dp).clipToBounds()) {
                val y = size.height * 0.52f
                val left = 18.dp.toPx()
                val right = size.width - 10.dp.toPx()
                fun x(au: Double) = (left + (right - left) * (ln(au / 0.5) / ln(50.0 / 0.5))).toFloat()

                // The Sun, cut by the edge, and the ecliptic.
                drawCircle(Hud.Amber.copy(alpha = 0.14f), radius = 26.dp.toPx(), center = Offset(-6.dp.toPx(), y))
                drawCircle(Hud.Amber, radius = 12.dp.toPx(), center = Offset(-6.dp.toPx(), y))
                drawLine(Hud.Line, Offset(left, y), Offset(right, y), strokeWidth = 1.dp.toPx())
                for (au in listOf(1.0, 10.0)) {
                    val tx = x(au)
                    drawLine(Hud.LineStrong, Offset(tx, y + 14.dp.toPx()), Offset(tx, y + 18.dp.toPx()), 1.dp.toPx())
                }

                for (b in bodies) {
                    val p = b.id?.let { byId[it] }
                    val cx = x(b.au)
                    val reached = b.id == null || p?.explored == true
                    val known = b.id == null || p?.visible == true
                    val color = when {
                        reached -> b.color
                        known -> Hud.TextDim
                        else -> Hud.LineStrong
                    }
                    if (b.radius == 0f) {
                        belt(cx, y, color)
                    } else if (reached) {
                        drawCircle(color, radius = b.radius.dp.toPx(), center = Offset(cx, y))
                    } else {
                        drawCircle(Hud.Panel, radius = b.radius.dp.toPx(), center = Offset(cx, y))
                        drawCircle(
                            color, radius = b.radius.dp.toPx(), center = Offset(cx, y),
                            style = Stroke(1.dp.toPx(), pathEffect = if (known) null else PathEffect.dashPathEffect(floatArrayOf(3f, 3f))),
                        )
                    }
                    val text = measurer.measure(b.label, label.copy(color = if (reached) Hud.TextDim else Hud.TextFaint))
                    val ty = if (b.above) y - 20.dp.toPx() - text.size.height else y + 20.dp.toPx()
                    drawText(text, topLeft = Offset(cx - text.size.width / 2f, ty))
                }

                // The Moon rides above the Earth; the rocket sits beside it once launched.
                val earth = x(1.0)
                val moon = byId["Moon"]
                val moonCenter = Offset(earth + 7.dp.toPx(), y - 12.dp.toPx())
                if (moon?.explored == true) {
                    drawCircle(Hud.of(Res.Lunarite), radius = 2.5.dp.toPx(), center = moonCenter)
                } else {
                    drawCircle(if (moon?.visible == true) Hud.TextDim else Hud.LineStrong, radius = 2.5.dp.toPx(), center = moonCenter, style = Stroke(1.dp.toPx()))
                }
                if (space.rocket == RocketState.Launched) {
                    val tip = Offset(earth - 9.dp.toPx(), y - 22.dp.toPx())
                    val path = Path().apply {
                        moveTo(tip.x, tip.y)
                        lineTo(tip.x - 3.5.dp.toPx(), tip.y + 9.dp.toPx())
                        lineTo(tip.x + 3.5.dp.toPx(), tip.y + 9.dp.toPx())
                        close()
                    }
                    drawPath(path, Hud.Signal)
                }
            }
        }
    }
}

private fun DrawScope.belt(cx: Float, y: Float, color: Color) {
    val r = 1.2.dp.toPx()
    val offsets = listOf(-7f to -3f, -4f to 4f, -1f to -6f, 2f to 2f, 5f to -4f, 7f to 5f, 0f to 7f, -6f to 7f, 4f to -8f)
    for ((dx, dy) in offsets) drawCircle(color, radius = r, center = Offset(cx + dx.dp.toPx(), y + dy.dp.toPx()))
}

@Composable
private fun RocketPanel(space: SpaceUi, vm: GameViewModel, modifier: Modifier) {
    val (status, statusColor) = when (space.rocket) {
        RocketState.NotBuilt -> "Not built" to Hud.TextFaint
        RocketState.OnPad -> "On the pad" to Hud.Amber
        RocketState.Launched -> "In flight" to Hud.Nominal
    }
    Panel(modifier, accent = Hud.Signal) {
        Column(Modifier.animateContentSize().padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("LAUNCH VEHICLE", style = MaterialTheme.typography.titleMedium, color = Hud.Text)
                Spacer(Modifier.weight(1f))
                if (space.rocket == RocketState.Launched) Dot(statusColor, 6.dp)
                if (space.rocket == RocketState.Launched) Spacer(Modifier.width(6.dp))
                StencilText(status, color = statusColor)
            }
            Spacer(Modifier.height(6.dp))
            when (space.rocket) {
                RocketState.NotBuilt -> {
                    Text(
                        "You only need one rocket. Once it is up, it is reused with fuel alone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Hud.TextDim,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(costText(space.rocketCosts), style = Readout.copy(fontSize = 11.sp), modifier = Modifier.weight(1f))
                        HudButton("Build", onClick = vm::buildRocket, enabled = space.canBuildRocket, color = Hud.Signal)
                    }
                }
                RocketState.OnPad -> {
                    Text(
                        "Launching opens space mining, exploration and the other planets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Hud.TextDim,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            costText(listOf(CostUi(Res.RocketFuel, 20.0, space.fuel.amount >= 20))),
                            style = Readout.copy(fontSize = 11.sp),
                            modifier = Modifier.weight(1f),
                        )
                        HudButton("Launch", onClick = vm::launchRocket, enabled = space.canLaunch, color = Hud.Signal, filled = true)
                    }
                }
                RocketState.Launched -> Text(
                    "In orbit. Spend Rocket Fuel to send it on to new destinations.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Hud.TextDim,
                )
            }
        }
    }
}

@Composable
private fun FuelModule(space: SpaceUi, vm: GameViewModel, modifier: Modifier) {
    val fuel = space.fuel
    val color = Hud.of(Res.RocketFuel)
    // The next place to aim for, and how long until the tank holds enough for it.
    val next = space.planets.firstOrNull { it.visible && !it.explored && !it.laterStage }
    Panel(modifier, accent = color) {
        Column(Modifier.animateContentSize().padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ROCKET FUEL", style = MaterialTheme.typography.titleMedium, color = Hud.Text)
                Spacer(Modifier.weight(1f))
                Text(formatAmount(fuel.amount), style = Readout.copy(fontSize = 15.sp), color = Hud.Text, maxLines = 1)
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                RateText(fuel.perSecond)
                Spacer(Modifier.width(12.dp))
                val eta = next?.let {
                    when {
                        fuel.amount >= it.fuel -> "Enough for ${it.name}"
                        fuel.perSecond > 0 -> "${it.name} in ${formatDuration((it.fuel - fuel.amount) / fuel.perSecond)}"
                        else -> null
                    }
                }
                StencilText(eta.orEmpty(), color = Hud.TextFaint, modifier = Modifier.weight(1f))
            }
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    StencilText("Fuel production", color = Hud.Text)
                    Text(
                        if (space.fuelOn) "Plants turn Oil and Charcoal into fuel" else "Plants idle; Oil and Charcoal are kept",
                        style = MaterialTheme.typography.bodySmall,
                        color = Hud.TextDim,
                    )
                }
                Switch(
                    checked = space.fuelOn,
                    onCheckedChange = { vm.toggleRocketFuel() },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = Hud.Signal,
                        checkedThumbColor = Hud.Void,
                        uncheckedTrackColor = Hud.Panel,
                        uncheckedThumbColor = Hud.TextFaint,
                        uncheckedBorderColor = Hud.LineStrong,
                    ),
                )
            }
            MachineList("Fuel plants", fuel.machines, color, vm)
        }
    }
}

@Composable
private fun PlanetCard(p: PlanetUi, fuel: Double, vm: GameViewModel, modifier: Modifier) {
    val color = p.resources.firstOrNull()?.let(Hud::of) ?: Hud.TextDim
    var open by rememberSaveable(p.id) { mutableStateOf(!p.explored) }
    Panel(modifier, accent = if (p.explored) color else null) {
        Column(Modifier.animateContentSize().padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
            Row(Modifier.fillMaxWidth().tap { open = !open }, verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(22.dp)) {
                    val r = size.minDimension / 2
                    if (p.explored) {
                        drawCircle(color, radius = r * 0.8f)
                    } else {
                        drawCircle(Hud.TextDim, radius = r * 0.8f, style = Stroke(1.dp.toPx()))
                    }
                    if (p.region == Region.Outer) drawCircle(Hud.LineStrong, radius = r, style = Stroke(1.dp.toPx()))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name.uppercase(), style = MaterialTheme.typography.titleMedium, color = Hud.Text)
                    Text(
                        buildAnnotatedString {
                            if (p.resources.isEmpty()) {
                                withStyle(SpanStyle(color = Hud.TextFaint)) { append("No resources") }
                            }
                            p.resources.forEachIndexed { i, r ->
                                if (i > 0) withStyle(SpanStyle(color = Hud.TextFaint)) { append(" · ") }
                                withStyle(SpanStyle(color = Hud.of(r))) { append(r.title) }
                            }
                        },
                        style = Readout.copy(fontSize = 11.sp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                when {
                    p.explored -> StencilText("Surveyed", color = Hud.Nominal)
                    p.laterStage -> StencilText("Later update", color = Hud.TextFaint)
                    else -> HudButton("Explore", onClick = { vm.explore(p.id) }, enabled = p.canExplore, color = Hud.Signal)
                }
            }
            AnimatedVisibility(open) {
                Column(Modifier.padding(top = 8.dp)) {
                    Text(p.desc, style = MaterialTheme.typography.bodySmall, color = Hud.TextDim)
                    if (!p.explored && !p.laterStage) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = Hud.TextFaint)) { append("Costs ") }
                                withStyle(SpanStyle(color = if (fuel >= p.fuel) Hud.Text else Hud.Alert)) {
                                    append(formatCost(p.fuel))
                                }
                                withStyle(SpanStyle(color = Hud.TextFaint)) { append(" Rocket Fuel") }
                            },
                            style = Readout.copy(fontSize = 11.sp),
                        )
                    }
                    if (p.laterStage && !p.explored) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "What lies here arrives in a later update of the app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Hud.TextFaint,
                        )
                    }
                }
            }
        }
    }
}
