package com.spacecompany.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import com.spacecompany.game.formatAmount
import com.spacecompany.game.formatCost
import com.spacecompany.game.formatDuration

/** Mission header: company mark, mission clock, grid status and the two global readouts. */
@Composable
fun MissionHeader(ui: GameUi, away: Double?, onDismissAway: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Hud.Void)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Livery(height = 22.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("SPACE COMPANY", style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 3.sp), color = Hud.Text)
                StencilText("${ui.location} · MET ${missionClock(ui.timePlayed)}", color = Hud.TextFaint)
            }
            if (ui.energyUnlocked) GridStatus(ui)
        }

        if (ui.energyUnlocked || ui.researchUnlocked) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (ui.energyUnlocked) {
                    val e = ui.energy
                    Telemetry("Energy", Modifier.weight(1f)) {
                        ReadoutLine(e.amount, e.storage)
                        Spacer(Modifier.height(5.dp))
                        Gauge(e.fraction, Hud.of(Res.Energy), height = 4.dp, segments = 24, warn = ui.energyLow)
                        Spacer(Modifier.height(4.dp))
                        RateText(e.perSecond, Readout.copy(fontSize = 11.sp))
                    }
                }
                if (ui.researchUnlocked) {
                    val s = ui.science
                    Telemetry("Science", Modifier.weight(1f)) {
                        ReadoutLine(s.amount, null)
                        Spacer(Modifier.height(5.dp))
                        Box(Modifier.fillMaxWidth().height(4.dp).background(Hud.of(Res.Science).copy(alpha = 0.25f)))
                        Spacer(Modifier.height(4.dp))
                        RateText(s.perSecond, Readout.copy(fontSize = 11.sp))
                    }
                }
            }
        }

        AnimatedVisibility(away != null) {
            Row(
                Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .background(Hud.PanelHi, ButtonShape)
                    .tap(onDismissAway)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Dot(Hud.Nominal)
                Spacer(Modifier.width(10.dp))
                Text(
                    "Welcome back. Operations ran for ${formatDuration(away ?: 0.0)} while you were away.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Hud.Text,
                    modifier = Modifier.weight(1f),
                )
                StencilText("OK", color = Hud.Signal, modifier = Modifier.padding(start = 10.dp))
            }
        }
    }
}

@Composable
private fun ReadoutLine(amount: Double, storage: Double?) {
    Text(
        buildAnnotatedString {
            append(formatAmount(amount))
            if (storage != null && storage > 0) {
                withStyle(SpanStyle(color = Hud.TextFaint)) { append(" / " + formatCost(storage)) }
            }
        },
        style = Readout.copy(fontSize = 15.sp),
        color = Hud.Text,
        maxLines = 1,
    )
}

@Composable
private fun GridStatus(ui: GameUi) {
    val (label, color) = when {
        !ui.gridOn -> "GRID OFFLINE" to Hud.TextFaint
        ui.energyLow -> "POWER LOW" to Hud.Alert
        else -> "GRID NOMINAL" to Hud.Nominal
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        val pulse = if (ui.energyLow && ui.gridOn) rememberBlink() else 1f
        Dot(color.copy(alpha = pulse))
        Spacer(Modifier.width(7.dp))
        StencilText(label, color = color)
    }
}

/** Mission elapsed time, DDD:HH:MM:SS. */
fun missionClock(seconds: Double): String {
    val s = seconds.toLong().coerceAtLeast(0)
    return "%03d:%02d:%02d:%02d".format(s / 86400, s % 86400 / 3600, s % 3600 / 60, s % 60)
}
