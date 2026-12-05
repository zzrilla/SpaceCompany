package com.spacecompany.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spacecompany.game.Res
import com.spacecompany.game.formatAmount
import com.spacecompany.game.formatCost
import com.spacecompany.game.formatDuration

@Composable
fun ResourcesScreen(ui: GameUi, vm: GameViewModel) {
    val visible = ui.resources.filter { it.visible }
    // Region headings only once there is more than Earth to show.
    val offWorld = visible.any { it.res in Res.inner || it.res in Res.outer }
    val regions = listOf(
        "Earth" to Res.earth,
        "Inner Solar System" to Res.inner,
        "Outer Solar System" to Res.outer,
    )
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (ui.energyUnlocked) {
            item(key = ui.energy.res.id) { ResourceModule(ui.energy, ui, vm, Modifier.animateItem()) }
        }
        for ((title, members) in regions) {
            val list = visible.filter { it.res in members }
            if (list.isEmpty()) continue
            if (offWorld) {
                item(key = "region:$title") {
                    SectionRule(title, Modifier.animateItem().padding(top = 8.dp), trailing = "${list.size}", color = Hud.TextFaint)
                }
            }
            items(list, key = { it.res.id }) { r -> ResourceModule(r, ui, vm, Modifier.animateItem()) }
        }
        item(key = "next") { NextHint(ui) }
    }
}

@Composable
private fun ResourceModule(r: ResourceUi, ui: GameUi, vm: GameViewModel, modifier: Modifier) {
    val color = Hud.of(r.res)
    var open by rememberSaveable(r.res.id) { mutableStateOf(true) }
    val isEnergy = r.res == Res.Energy

    Panel(modifier, accent = color) {
        Column(Modifier.animateContentSize().padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
            // Header: name and amount
            Row(Modifier.fillMaxWidth().tap { open = !open }, verticalAlignment = Alignment.CenterVertically) {
                Text(r.res.title.uppercase(), style = MaterialTheme.typography.titleMedium, color = Hud.Text)
                Spacer(Modifier.width(8.dp))
                StencilText(if (open) "▾" else "▸", color = Hud.TextFaint)
                Spacer(Modifier.weight(1f))
                Text(
                    buildAnnotatedString {
                        append(formatAmount(r.amount))
                        withStyle(SpanStyle(color = Hud.TextFaint)) { append(" / " + formatCost(r.storage)) }
                    },
                    style = Readout.copy(fontSize = 15.sp),
                    color = if (r.full) color else Hud.Text,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(10.dp))
            Gauge(r.fraction, color, warn = isEnergy && ui.energyLow)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                RateText(r.perSecond)
                Spacer(Modifier.width(12.dp))
                val low = isEnergy && ui.energyLow && ui.gridOn
                StencilText(if (low) "Machines halted · need power" else status(r), color = if (low) Hud.Alert else if (r.full) color else Hud.TextFaint, modifier = Modifier.weight(1f))
                if (!isEnergy) {
                    val canGain = !r.full && (r.res != Res.Charcoal || ui.resources.first { it.res == Res.Wood }.amount >= 2)
                    HudButton(
                        if (r.res == Res.Charcoal) "Burn +1" else gainVerb(r.res) + " +1",
                        onClick = { vm.gain(r.res) },
                        enabled = canGain,
                        color = color,
                        filled = true,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }

            AnimatedVisibility(open) {
                Column {
                    when (r.res) {
                        Res.Energy -> ToggleRow(
                            "Power grid",
                            if (ui.gridOn) "All production and consumption online" else "All energy production and use is halted",
                            ui.gridOn,
                            vm::toggleGrid,
                        )
                        Res.Charcoal -> ToggleRow(
                            "Charcoal production",
                            if (ui.charcoalOn) "Woodburners and furnaces are burning wood" else "Burners idle; wood is kept",
                            ui.charcoalOn,
                            vm::toggleCharcoal,
                        )
                        else -> {}
                    }
                    r.storageUpgrade?.let { StorageRow(r, it, color) { vm.upgradeStorage(r.res) } }
                    MachineList(if (isEnergy) "Generators" else "Machines", r.machines, color, vm)
                    if (isEnergy) MachineList("Storage cells", ui.batteries, color, vm)
                }
            }
        }
    }
}

@Composable
fun MachineList(title: String, machines: List<MachineUi>, color: Color, vm: GameViewModel) {
    if (machines.isEmpty()) return
    SectionRule(title, trailing = "${machines.sumOf { it.count }} units")
    machines.forEachIndexed { i, m ->
        if (i > 0) Box(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(1.dp).background(Hud.Line))
        MachineRow(m, color, onBuy = { vm.buy(m.id) }, onDestroy = { vm.destroy(m.id) })
    }
}

private fun gainVerb(r: Res) = when (r) {
    Res.Metal, Res.Gem, Res.Lunarite, Res.Titanium, Res.Gold, Res.Silver, Res.Ice -> "Mine"
    Res.Wood -> "Cut"
    Res.Oil -> "Pump"
    Res.Methane, Res.Hydrogen, Res.Helium -> "Collect"
    Res.Silicon -> "Smelt"
    else -> "Gain"
}

private fun status(r: ResourceUi): String = when {
    r.full -> "Storage full"
    r.eta != null && r.perSecond > 0 -> "Full in ${formatDuration(r.eta!!)}"
    r.eta != null && r.perSecond < 0 -> "Empty in ${formatDuration(r.eta!!)}"
    else -> ""
}

@Composable
private fun ToggleRow(title: String, detail: String, on: Boolean, onToggle: () -> Unit) {
    Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            StencilText(title, color = Hud.Text)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Hud.TextDim)
        }
        Switch(
            checked = on,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedTrackColor = Hud.Signal,
                checkedThumbColor = Hud.Void,
                uncheckedTrackColor = Hud.Panel,
                uncheckedThumbColor = Hud.TextFaint,
                uncheckedBorderColor = Hud.LineStrong,
            ),
        )
    }
}

@Composable
private fun StorageRow(r: ResourceUi, s: StorageUi, color: Color, onUpgrade: () -> Unit) {
    SectionRule("Storage")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                buildAnnotatedString {
                    append(formatCost(r.storage))
                    withStyle(SpanStyle(color = Hud.TextFaint)) { append("  →  ") }
                    withStyle(SpanStyle(color = color)) { append(formatCost(s.next)) }
                },
                style = Readout,
                color = Hud.Text,
            )
            Spacer(Modifier.height(3.dp))
            Text(costText(s.costs), style = Readout.copy(fontSize = 11.sp))
        }
        Spacer(Modifier.width(12.dp))
        HudButton("Expand", onClick = onUpgrade, enabled = s.affordable)
    }
}

@Composable
fun MachineRow(m: MachineUi, color: Color, onBuy: () -> Unit, onDestroy: () -> Unit) {
    var info by rememberSaveable(m.id) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).tap { info = !info }) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(m.name, style = MaterialTheme.typography.titleSmall, color = Hud.Text)
                Spacer(Modifier.width(8.dp))
                Text("×${m.count}", style = Readout, color = if (m.count > 0) color else Hud.TextFaint)
                if (m.tier > 1) {
                    Spacer(Modifier.width(8.dp))
                    StencilText("T${m.tier}", color = Hud.TextFaint)
                }
            }
            Spacer(Modifier.height(3.dp))
            if (m.note != null) {
                Text(m.note, style = Readout.copy(fontSize = 11.sp), color = Hud.TextDim)
            } else {
                Text(flowText(m.flows), style = Readout.copy(fontSize = 11.sp))
            }
            Spacer(Modifier.height(2.dp))
            Text(costText(m.costs), style = Readout.copy(fontSize = 11.sp))
            AnimatedVisibility(info) {
                Text(
                    m.desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = Hud.TextDim,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            HudButton("Build", onClick = onBuy, enabled = m.affordable)
            if (m.canDestroy) {
                StencilText(
                    "Scrap",
                    color = Hud.TextFaint,
                    modifier = Modifier.padding(top = 8.dp, end = 4.dp).tap(onDestroy),
                )
            }
        }
    }
}

/** A quiet pointer at what to do next, for the first minutes of play. */
@Composable
private fun NextHint(ui: GameUi) {
    val hint = when {
        !ui.researchUnlocked -> "Build a Miner to set up your research division."
        ui.completed.isEmpty() -> "Labs produce Science. Spend it in Research to unlock storage and energy."
        !ui.energyUnlocked -> "Research Basic Energy Production to start a power grid."
        ui.techs.any { it.id == "unlockSolarSystem" } && !ui.spaceUnlocked ->
            "Research Space to open the Solar System and start a space programme."
        ui.spaceUnlocked && ui.space.rocket != RocketState.Launched ->
            "Build Chemical Plants and a rocket in the Solar System tab, then launch it."
        else -> null
    } ?: return
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).brackets().padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StencilText("Next", color = Hud.Signal)
        Spacer(Modifier.width(12.dp))
        Text(hint, style = MaterialTheme.typography.bodySmall, color = Hud.TextDim)
    }
}
