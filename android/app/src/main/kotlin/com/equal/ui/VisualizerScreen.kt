package com.equal.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.equal.R
import com.equal.audio.PhoneVisualizer
import com.equal.core.SpectrumMath
import kotlin.math.roundToInt

/** The optional live spectrum screen from Amla (MIT), shown only on the amla-full-port branch. */
@Composable
fun VisualizerScreen(visualizer: PhoneVisualizer, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    DisposableEffect(Unit) { onDispose { visualizer.stop() } }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) visualizer.start()
    }
    MaterialTheme {
        Surface(Modifier.fillMaxSize().background(pal.bg)) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.visual_title), style = Type.rowName, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text(stringResource(R.string.action_close), color = pal.accent) }
                }
                Text(stringResource(R.string.visual_detail), style = MaterialTheme.typography.bodySmall)
                Row {
                    TextButton(onClick = { permission.launch(Manifest.permission.RECORD_AUDIO) }) {
                        Text(stringResource(R.string.visual_start), color = pal.accent)
                    }
                    TextButton(onClick = { visualizer.stop() }) {
                        Text(stringResource(R.string.visual_stop), color = pal.accent)
                    }
                }
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.Bottom) {
                    visualizer.levels.forEachIndexed { i, db ->
                        val fraction = ((db + 30f) / 40f).coerceIn(0f, 1f)
                        Column(Modifier.weight(1f).padding(horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .fillMaxHeight(fraction)
                                    .fillMaxWidth()
                                    .background(if (i % 2 == 0) pal.accent else pal.textDim),
                            )
                            Box(Modifier.height(2.dp).fillMaxWidth().background(pal.track))
                            Text(SpectrumMath.bandNames[i], style = Type.label)
                        }
                    }
                }
                Text(
                    stringResource(R.string.visual_db, visualizer.levels.getOrNull(0)?.roundToInt() ?: 0),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
