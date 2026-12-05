package com.spacecompany.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(keepScreenOn: Boolean, vm: GameViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var importOpen by remember { mutableStateOf(false) }
    var resetOpen by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SettingsPanel("Display") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Keep screen awake", style = MaterialTheme.typography.bodyLarge, color = Hud.Text)
                    Text(
                        "Production also continues while the app is closed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Hud.TextDim,
                    )
                }
                Switch(
                    checked = keepScreenOn,
                    onCheckedChange = vm::setKeepScreenOn,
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

        SettingsPanel("Data") {
            Text(
                "Progress is saved on this device. Save strings work in both directions with the web version of " +
                    "Space Company.",
                style = MaterialTheme.typography.bodySmall,
                color = Hud.TextDim,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HudButton("Export", modifier = Modifier.weight(1f), filled = true, onClick = {
                    clipboard.setText(AnnotatedString(vm.exportSave()))
                    Toast.makeText(context, "Save copied to clipboard", Toast.LENGTH_SHORT).show()
                })
                HudButton("Import", modifier = Modifier.weight(1f), onClick = { importOpen = true })
            }
        }

        SettingsPanel("Danger zone") {
            HudButton("Hard reset", modifier = Modifier.fillMaxWidth(), color = Hud.Alert, onClick = { resetOpen = true })
        }

        Text(
            "Space Company was created by sparticle999 and contributors and is released under the MIT License. " +
                "This app is an unofficial port.",
            style = MaterialTheme.typography.bodySmall,
            color = Hud.TextFaint,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )
    }

    if (importOpen) {
        var text by remember { mutableStateOf(clipboard.getText()?.text.orEmpty()) }
        AlertDialog(
            onDismissRequest = { importOpen = false },
            containerColor = Hud.PanelHi,
            shape = PanelShape,
            title = { Text("IMPORT SAVE", style = MaterialTheme.typography.titleMedium, color = Hud.Text) },
            text = {
                Column {
                    Text("This replaces your current progress.", style = MaterialTheme.typography.bodySmall, color = Hud.TextDim)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = { Text("Paste save string") },
                        maxLines = 4,
                        textStyle = Readout,
                        shape = ButtonShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Hud.Signal,
                            unfocusedBorderColor = Hud.LineStrong,
                            cursorColor = Hud.Signal,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                HudButton("Import", onClick = {
                    val ok = vm.importSave(text)
                    Toast.makeText(context, if (ok) "Save imported" else "That doesn't look like a save", Toast.LENGTH_SHORT).show()
                    if (ok) importOpen = false
                })
            },
            dismissButton = { HudButton("Cancel", color = Hud.TextDim, onClick = { importOpen = false }) },
        )
    }

    if (resetOpen) {
        AlertDialog(
            onDismissRequest = { resetOpen = false },
            containerColor = Hud.PanelHi,
            shape = PanelShape,
            title = { Text("HARD RESET?", style = MaterialTheme.typography.titleMedium, color = Hud.Text) },
            text = { Text("All progress will be permanently deleted.", color = Hud.TextDim) },
            confirmButton = {
                HudButton("Delete everything", color = Hud.Alert, onClick = {
                    resetOpen = false
                    vm.hardReset()
                })
            },
            dismissButton = { HudButton("Cancel", color = Hud.TextDim, onClick = { resetOpen = false }) },
        )
    }
}

@Composable
private fun SettingsPanel(title: String, content: @Composable () -> Unit) {
    Panel {
        Column(Modifier.padding(18.dp)) {
            StencilText(title, color = Hud.Signal)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
