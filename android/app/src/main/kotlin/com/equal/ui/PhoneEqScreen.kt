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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.equal.R
import com.equal.audio.AudioDeviceDetector
import com.equal.audio.PhoneAudioEngine

/**
 * The optional phone-side EQ screen from Amla, adapted to Equal's visual language. This is only reached from this
 * branch: the normal Equal build writes EQ into a USB DAC and does not touch the phone's audio stream.
 */
@Composable
fun PhoneEqScreen(engine: PhoneAudioEngine, detector: AudioDeviceDetector, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    // The effect is created in the LaunchedEffect below, so its real bands are only known after that;
    // reading them during the first composition gave an empty list and no sliders at all.
    var freqs by remember { mutableStateOf(emptyList<Int>()) }
    var levels by remember { mutableStateOf(emptyList<Float>()) }
    var bass by remember { mutableStateOf(0f) }
    var virtual by remember { mutableStateOf(0f) }
    var loudness by remember { mutableStateOf(0f) }

    LaunchedEffect(Unit) {
        engine.ensure()
        detector.start()
        freqs = engine.bandFrequencies()
        levels = List(freqs.size) { 0f }
    }

    MaterialTheme {
        Surface(Modifier.fillMaxSize().background(pal.bg)) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.phoneeq_title), style = Type.rowName, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text(stringResource(R.string.action_close), color = pal.accent) }
                }
                Text("${stringResource(R.string.phoneeq_output)}: ${detector.current}", style = MaterialTheme.typography.bodySmall)
                Text(engine.status.detail, style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.phoneeq_enabled), style = Type.segment, modifier = Modifier.weight(1f))
                    Switch(checked = engine.status.enabled, onCheckedChange = { engine.setEnabled(it) })
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    freqs.forEachIndexed { i, hz ->
                        item {
                            Column {
                                Text(if (hz >= 1000) "${hz / 1000}k Hz" else "$hz Hz", style = Type.small)
                                Slider(
                                    value = levels.getOrNull(i) ?: 0f,
                                    valueRange = -15f..15f,
                                    onValueChange = { value ->
                                        levels = levels.toMutableList().also { it[i] = value }
                                        engine.setBand(i.toShort(), (value * 100).toInt().toShort())
                                    },
                                )
                            }
                        }
                    }
                    item {
                        PhoneSlider(stringResource(R.string.phoneeq_bass), bass) { bass = it; engine.setBass((it * 100).toInt().toShort()) }
                        PhoneSlider(stringResource(R.string.phoneeq_virtual), virtual) { virtual = it; engine.setVirtualizer((it * 100).toInt().toShort()) }
                        PhoneSlider(stringResource(R.string.phoneeq_loudness), loudness) { loudness = it; engine.setLoudness((it * 1000).toInt()) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = Type.small)
        Slider(value = value, valueRange = 0f..1f, onValueChange = onChange)
    }
}
