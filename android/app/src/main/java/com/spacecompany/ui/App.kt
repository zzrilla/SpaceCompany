package com.spacecompany.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

enum class Tab(val label: String) { Resources("Resources"), Research("Research"), Space("Space"), System("System") }

@Composable
fun SpaceCompanyApp(vm: GameViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val away by vm.away.collectAsStateWithLifecycle()
    val keepScreenOn by vm.keepScreenOn.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.Resources) }

    val tabs = buildList {
        add(Tab.Resources)
        if (ui.researchUnlocked) add(Tab.Research)
        if (ui.spaceUnlocked) add(Tab.Space)
        add(Tab.System)
    }
    // A hard reset or import can take a tab away.
    LaunchedEffect(tabs) { if (tab !in tabs) tab = Tab.Resources }

    Column(Modifier.fillMaxSize().background(Hud.Void)) {
        MissionHeader(ui, away, vm::dismissAway)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hud.Line))
        Box(Modifier.weight(1f)) {
            AnimatedContent(tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tab") { t ->
                when (t) {
                    Tab.Resources -> ResourcesScreen(ui, vm)
                    Tab.Research -> ResearchScreen(ui, vm)
                    Tab.Space -> SolarSystemScreen(ui, vm)
                    Tab.System -> SettingsScreen(keepScreenOn, vm)
                }
            }
        }
        NavBar(tabs, tab, ui) { tab = it }
    }
}

@Composable
private fun NavBar(tabs: List<Tab>, selected: Tab, ui: GameUi, onSelect: (Tab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Hud.Panel).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hud.Line))
        Row(Modifier.fillMaxWidth()) {
            tabs.forEach { t ->
                val on = t == selected
                val badge = t == Tab.Research && ui.techs.any { it.affordable }
                Column(
                    Modifier.weight(1f).tap { onSelect(t) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(2.dp).background(if (on) Hud.Signal else Hud.Panel))
                    Row(Modifier.padding(top = 14.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        StencilText(t.label, color = if (on) Hud.Text else Hud.TextFaint)
                        if (badge) {
                            Spacer(Modifier.width(6.dp))
                            Dot(Hud.of(com.spacecompany.game.Res.Science), 5.dp)
                        }
                    }
                }
            }
        }
    }
}
