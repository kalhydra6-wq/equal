package com.equal.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.equal.R
import com.equal.audio.PhoneEqEngine

/**
 * Settings with a working phone equalizer: the bands, their frequencies and their ranges are read from the phone,
 * every slider writes to the effect and reads the value back, and the levels survive a restart. This is separate
 * from the USB DAC EQ, which is still only written on HOLD TO SEND.
 */
@Composable
fun SettingsScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val engine = PhoneEqEngine
    MaterialTheme {
        Surface(Modifier.fillMaxSize().background(pal.bg)) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings_title), style = Type.rowName, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text(stringResource(R.string.action_close), color = pal.accent) }
                }
                Text(stringResource(R.string.eq_status, engine.status), style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.eq_master), style = Type.segment, modifier = Modifier.weight(1f))
                    Switch(
                        checked = engine.enabled,
                        onCheckedChange = { engine.setEnabled(it) },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { engine.applyPreset("FLAT") }) { Text(stringResource(R.string.eq_flat), color = pal.accent) }
                    TextButton(onClick = { engine.applyPreset("BASS") }) { Text(stringResource(R.string.eq_bass), color = pal.accent) }
                    TextButton(onClick = { engine.applyPreset("TREBLE") }) { Text(stringResource(R.string.eq_treble), color = pal.accent) }
                    TextButton(onClick = { engine.applyPreset("VOCAL") }) { Text(stringResource(R.string.eq_vocal), color = pal.accent) }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    engine.bands.forEach { band ->
                        item {
                            Column(Modifier.fillMaxWidth()) {
                                Text(
                                    if (band.freqHz >= 1000) "${band.freqHz / 1000} kHz · ${band.levelDb} dB"
                                    else "${band.freqHz} Hz · ${band.levelDb} dB",
                                    style = Type.small,
                                )
                                Slider(
                                    value = band.levelDb.toFloat(),
                                    valueRange = band.minDb.toFloat()..band.maxDb.toFloat(),
                                    onValueChange = { engine.setBand(band, it.toInt()) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
