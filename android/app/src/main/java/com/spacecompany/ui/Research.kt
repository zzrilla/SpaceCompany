package com.spacecompany.ui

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spacecompany.game.Res
import com.spacecompany.game.formatCost

@Composable
fun ResearchScreen(ui: GameUi, vm: GameViewModel) {
    val blue = Hud.of(Res.Science)
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "labs") {
            Panel(accent = blue) {
                Column(Modifier.padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("LABORATORIES", style = MaterialTheme.typography.titleMedium, color = Hud.Text)
                        Spacer(Modifier.weight(1f))
                        RateText(ui.science.perSecond)
                    }
                    ui.labs.forEachIndexed { i, m ->
                        Box(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(1.dp).background(Hud.Line))
                        MachineRow(m, blue, onBuy = { vm.buy(m.id) }, onDestroy = {})
                    }
                }
            }
        }
        item(key = "rule") { SectionRule("Research programme", trailing = "${ui.techs.size} open") }
        items(ui.techs, key = { it.id }) { t ->
            TechCard(t, onResearch = { vm.research(t.id) }, modifier = Modifier.animateItem())
        }
        if (ui.completed.isNotEmpty()) {
            item(key = "done") {
                Column(Modifier.animateItem()) {
                    SectionRule("Completed", trailing = "${ui.completed.size}")
                    ui.completed.forEach { name ->
                        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Dot(Hud.Nominal, 5.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(name, style = MaterialTheme.typography.bodySmall, color = Hud.TextDim)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TechCard(t: TechUi, onResearch: () -> Unit, modifier: Modifier) {
    val blue = Hud.of(Res.Science)
    Panel(modifier) {
        Column(Modifier.padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StencilText(t.code, color = Hud.Signal)
                Spacer(Modifier.width(10.dp))
                Text(t.name, style = MaterialTheme.typography.titleSmall, color = Hud.Text, modifier = Modifier.weight(1f))
                if (t.repeatable) {
                    StencilText(
                        if (t.maxLevel > 0) "Lv ${t.level}/${t.maxLevel}" else "Lv ${t.level}",
                        color = Hud.TextDim,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(t.desc, style = MaterialTheme.typography.bodySmall, color = Hud.TextDim)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = if (t.affordable) Hud.Text else Hud.Alert)) { append(formatCost(t.cost)) }
                        withStyle(SpanStyle(color = Hud.TextDim)) { append(" SCIENCE") }
                    },
                    style = Readout.copy(fontSize = 12.sp),
                    modifier = Modifier.weight(1f),
                )
                HudButton("Research", onClick = onResearch, enabled = t.affordable, color = blue)
            }
        }
    }
}

/** Stage 2 lands here: rockets, the Moon and the rest of the Solar System. */
@Composable
fun LaunchScreen() {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .brackets(Hud.Signal, arm = 16.dp)
                .padding(24.dp),
        ) {
            Livery(height = 28.dp, band = 4.dp)
            Spacer(Modifier.height(18.dp))
            Text("LAUNCH COMPLEX", style = MaterialTheme.typography.headlineSmall, color = Hud.Text)
            Spacer(Modifier.height(4.dp))
            StencilText("Status: under construction", color = Hud.Amber)
            Spacer(Modifier.height(16.dp))
            Text(
                "Space travel is researched. Rockets, rocket fuel, the Moon and the rest of the Solar System " +
                    "arrive in the next update of the app. Your progress carries over.",
                style = MaterialTheme.typography.bodyMedium,
                color = Hud.TextDim,
            )
        }
    }
}
