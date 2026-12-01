package com.equal.ui

import android.media.projection.MediaProjectionManager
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
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.equal.R
import com.equal.audio.EqualAudioSessions
import com.equal.audio.EqualCaptureEngine
import com.equal.audio.EqualCaptureService
import com.equal.audio.EqualDspSelfTest
import com.equal.audio.EqualNoiseGenerator
import com.equal.audio.ProjectionHolder
import com.equal.core.SpectrumMath

/** Local diagnostics from Amla's AI/diagnostics screen and capture tools (MIT), simplified to Equal's data. */
@Composable
fun DiagnosticsScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val lufs by EqualDspSelfTest.estimatedLufs.collectAsStateWithLifecycle(initialValue = null)
    DisposableEffect(Unit) {
        onDispose {
            EqualDspSelfTest.stop()
            EqualNoiseGenerator.stop()
            EqualCaptureEngine.stop()
        }
    }
    val projection = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK && result.data != null) {
            val manager = context.getSystemService(MediaProjectionManager::class.java)
            ProjectionHolder.projection = runCatching { manager.getMediaProjection(result.resultCode, result.data!!) }.getOrNull()
            if (ProjectionHolder.projection != null) EqualCaptureService.start(context)
        }
    }
    MaterialTheme {
        Surface(Modifier.fillMaxSize().background(pal.bg)) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.diag_title), style = Type.rowName, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text(stringResource(R.string.action_close), color = pal.accent) }
                }
                Row {
                    TextButton(onClick = {
                        if (EqualDspSelfTest.isRunning) EqualDspSelfTest.stop() else EqualDspSelfTest.start()
                    }) { Text(stringResource(if (EqualDspSelfTest.isRunning) R.string.diag_stop_test else R.string.diag_start_test), color = pal.accent) }
                    TextButton(onClick = {
                        if (EqualNoiseGenerator.isRunning) EqualNoiseGenerator.stop() else EqualNoiseGenerator.start()
                    }) { Text(stringResource(if (EqualNoiseGenerator.isRunning) R.string.diag_stop_noise else R.string.diag_start_noise), color = pal.accent) }
                }
                Text(stringResource(R.string.diag_lufs, lufs ?: Float.NaN), style = MaterialTheme.typography.bodySmall)
                Text("${stringResource(R.string.diag_sessions)}: ${EqualAudioSessions.lastEvent}", style = MaterialTheme.typography.bodySmall)
                EqualAudioSessions.ids.forEach { Text("  $it", style = MaterialTheme.typography.bodySmall) }
                Row {
                    TextButton(onClick = {
                        val manager = context.getSystemService(MediaProjectionManager::class.java)
                        projection.launch(manager.createScreenCaptureIntent())
                    }) { Text(stringResource(R.string.diag_capture_start), color = pal.accent) }
                    TextButton(onClick = { EqualCaptureEngine.stop() }) { Text(stringResource(R.string.diag_capture_stop), color = pal.accent) }
                }
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.Bottom) {
                    EqualCaptureEngine.levels.forEachIndexed { i, db ->
                        val fraction = ((db + 30f) / 40f).coerceIn(0f, 1f)
                        Column(Modifier.weight(1f).padding(horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxHeight(fraction).fillMaxWidth().background(pal.accent))
                            Text(SpectrumMath.bandNames[i], style = Type.label)
                        }
                    }
                }
            }
        }
    }
}
