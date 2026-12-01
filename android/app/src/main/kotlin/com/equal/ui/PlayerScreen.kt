package com.equal.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.equal.R
import com.equal.core.Presets
import com.equal.player.EqualEngineAdapter
import com.equal.player.EqualEngineProcessor
import com.equal.player.EqualRenderersFactory
import kotlinx.coroutines.delay

/**
 * The optional local music player from Amla (MIT, kalhydra6-wq; see THIRD_PARTY_NOTICES.md), rebased on Equal's
 * preset model. A file the person picks is played by Media3 through the native DSP; nothing is uploaded and
 * playback stays bit-identical while the processor is bypassed.
 */
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val processor = remember { EqualEngineProcessor() }
    val player = remember {
        ExoPlayer.Builder(context, EqualRenderersFactory(context, processor)).build().apply {
            setHandleAudioBecomingNoisy(true)
        }
    }
    var picked by remember { mutableStateOf<Uri?>(null) }
    var playing by remember { mutableStateOf(false) }
    var bypass by remember { mutableStateOf(true) }
    var gain by remember { mutableStateOf(0f) }

    DisposableEffect(Unit) {
        onDispose {
            player.release()
            EqualEngineAdapter.pause(processor)
        }
    }
    LaunchedEffect(playing) {
        while (playing) {
            gain = processor.gainReductionDb()
            delay(200)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            picked = uri
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.play()
        }
    }
    LaunchedEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
        }
        player.addListener(listener)
    }

    MaterialTheme {
        Surface(Modifier.fillMaxSize().background(pal.bg)) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.player_title), style = Type.rowName, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text(stringResource(R.string.action_close), color = pal.accent) }
                }
                Text(
                    picked?.lastPathSegment ?: stringResource(R.string.player_no_file),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(stringResource(R.string.player_gain, gain), style = MaterialTheme.typography.bodySmall)
                Row {
                    TextButton(onClick = { picker.launch(arrayOf("audio/*")) }) {
                        Text(stringResource(R.string.player_open), color = pal.accent)
                    }
                    TextButton(onClick = { if (playing) player.pause() else player.play() }) {
                        Text(stringResource(if (playing) R.string.player_pause else R.string.player_play), color = pal.accent)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.player_bypass), style = Type.segment, modifier = Modifier.weight(1f))
                    Switch(checked = bypass, onCheckedChange = { bypass = it; processor.setBypass(it) })
                }
                LazyColumn {
                    item { Text(stringResource(R.string.player_presets), style = Type.rowName) }
                    Presets.all.forEach { preset ->
                        item {
                            TextButton(onClick = {
                                EqualEngineAdapter.apply(processor, Presets.bands(preset))
                                bypass = false
                                processor.setBypass(false)
                            }) { Text(preset.label, color = pal.accent) }
                        }
                    }
                }
            }
        }
    }
}
