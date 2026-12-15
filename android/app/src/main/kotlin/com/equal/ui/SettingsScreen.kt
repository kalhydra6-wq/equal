package com.equal.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.equal.R
import com.equal.audio.PhoneEqEngine
import com.equal.core.Band
import com.equal.core.BrandEqCatalog
import com.equal.core.ColorMath
import com.equal.core.Dsp
import com.equal.core.FilterType
import com.equal.core.ShelfForm
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer

/**
 * Settings with a working phone equalizer: the bands, their frequencies and their ranges are read from the phone,
 * every slider writes to the effect and reads the value back, and the levels survive a restart. The curve is drawn
 * from the same RBJ response maths Equal uses for the DAC EQ. This path never touches a DAC.
 */
@OptIn(UnstableApi::class)
@Composable
fun SettingsScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val engine = PhoneEqEngine
    var name by remember { mutableStateOf("") }
    var profiles by remember { mutableStateOf(engine.profiles()) }
    var brand by remember { mutableStateOf(BrandEqCatalog.brands.first()) }
    var version by remember { mutableStateOf(BrandEqCatalog.versions.first()) }
    val brandCurves = remember(brand, version) { BrandEqCatalog.forBrand(brand, version) }

    // A global effect on session 0 is ignored on most phones. Playing through this ExoPlayer and attaching the
    // same effect to its audio session makes the curve actually change the music.
    val player = remember { ExoPlayer.Builder(context).build() }
    var track by remember { mutableStateOf<String?>(null) }
    var playing by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            track = uri.lastPathSegment ?: uri.toString()
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.play()
        }
    }
    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                playing = player.isPlaying
                if (events.contains(Player.EVENT_AUDIO_SESSION_ID)) {
                    val id = player.audioSessionId
                    if (id != C.AUDIO_SESSION_ID_UNSET) engine.attach(id)
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // The device's peaking bands as Equal's display model, so the graph uses the same response maths as the EQ page.
    val response = remember(engine.bands) {
        val bands = engine.bands.map {
            Band("eq${it.index}", FilterType.PEAK, it.freqHz.toDouble(), it.levelDb.toDouble(), 1.0)
        }
        Dsp.responseDb(bands, ShelfForm.SLOPE)
    }
    // FPlay's WCAG contrast rule: a curve must stay readable even when the accent is a light colour.
    val bg = pal.surface.toArgb()
    val accent = if (ColorMath.contrastRatio(pal.accent.toArgb(), bg) < 3.0) pal.text else pal.accent
    val grid = pal.grid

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
                    Switch(checked = engine.enabled, onCheckedChange = { engine.setActive(it) })
                }

                Text(stringResource(R.string.eq_bass_boost), style = Type.small)
                Slider(
                    value = engine.bassStrength.toFloat(),
                    valueRange = 0f..1000f,
                    onValueChange = { engine.setBass(it.toInt()) },
                )
                Text(stringResource(R.string.eq_surround), style = Type.small)
                Slider(
                    value = engine.surroundStrength.toFloat(),
                    valueRange = 0f..1000f,
                    onValueChange = { engine.setSurround(it.toInt()) },
                )

                Text(stringResource(R.string.eq_player_title), style = Type.small)
                Text(stringResource(R.string.eq_player_hint), style = MaterialTheme.typography.bodySmall)
                Text(track ?: stringResource(R.string.eq_no_track), style = Type.small)
                Text(stringResource(R.string.eq_attached, engine.attachedSession()), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { picker.launch(arrayOf("audio/*")) }) {
                        Text(stringResource(R.string.eq_open), color = pal.accent)
                    }
                    TextButton(onClick = { player.play() }) { Text(stringResource(R.string.eq_play), color = pal.accent) }
                    TextButton(onClick = { player.pause() }) { Text(stringResource(R.string.eq_pause), color = pal.accent) }
                }

                // Frequency response, 20 Hz (left) to 20 kHz (right); the centre line is 0 dB.
                Canvas(Modifier.fillMaxWidth().height(120.dp).background(pal.surface)) {
                    val mid = size.height / 2f
                    drawLine(grid, Offset(0f, mid), Offset(size.width, mid), strokeWidth = 1f)
                    val path = Path()
                    response.forEachIndexed { i, db ->
                        val x = size.width * i / (response.size - 1).coerceAtLeast(1)
                        val y = (mid - (db.coerceIn(-12.0, 12.0) / 12.0) * (mid * 0.9f)).toFloat()
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, accent, style = Stroke(width = 3.dp.toPx()))
                }

                Text(stringResource(R.string.eq_presets), style = Type.small)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    engine.presetNames.forEach { kind ->
                        item {
                            TextButton(onClick = { engine.applyPreset(kind) }) {
                                Text(kind, color = pal.accent, style = Type.segment)
                            }
                        }
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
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
                    item {
                        Text(stringResource(R.string.eq_brand_title), style = Type.small)
                Text(stringResource(R.string.eq_brand_note), style = MaterialTheme.typography.bodySmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    BrandEqCatalog.brands.forEach { b ->
                        item {
                            TextButton(onClick = { brand = b }) {
                                Text(b, color = if (b == brand) pal.accent else pal.textDim, style = Type.segment)
                            }
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    BrandEqCatalog.versions.forEach { v ->
                        item {
                            TextButton(onClick = { version = v }) {
                                Text(v, color = if (v == version) pal.accent else pal.textDim, style = Type.segment)
                            }
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    brandCurves.forEach { curve ->
                        item {
                            TextButton(onClick = { engine.applyShape(curve.shape.map { it.toInt() }) }) {
                                Text(curve.name.removePrefix(brand).trim(), color = pal.accent, style = Type.segment)
                            }
                        }
                    }
                }

                Text(stringResource(R.string.eq_profiles), style = Type.small)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text(stringResource(R.string.eq_profile_name)) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = {
                                engine.saveProfile(name)
                                profiles = engine.profiles()
                                name = ""
                            }) { Text(stringResource(R.string.eq_save), color = pal.accent) }
                        }
                    }
                    profiles.forEach { profile ->
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(profile.name, style = Type.segment, modifier = Modifier.weight(1f))
                                TextButton(onClick = { engine.loadProfile(profile) }) {
                                    Text(stringResource(R.string.eq_load), color = pal.accent)
                                }
                                TextButton(onClick = {
                                    engine.deleteProfile(profile.name)
                                    profiles = engine.profiles()
                                }) { Text(stringResource(R.string.eq_delete), color = pal.accent) }
                            }
                        }
                    }
                }
            }
        }
    }
}
