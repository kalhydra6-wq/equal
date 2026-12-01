package com.equal.player

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink

/**
 * Renderers factory that attaches the native DSP to Media3's audio sink,
 * adapted from Amla (MIT, kalhydra6-wq), see THIRD_PARTY_NOTICES.md.
 *
 * Media3 1.11.1 attaches audio processors through DefaultAudioSink, not the
 * ExoPlayer builder, so both the player screen and the foreground service use
 * this factory instead of the default one.
 */
@UnstableApi
class EqualRenderersFactory(
    context: Context,
    private val dsp: EqualEngineProcessor,
) : DefaultRenderersFactory(context) {

    @UnstableApi
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink = DefaultAudioSink.Builder(context)
        .setAudioProcessors(arrayOf(dsp))
        .setEnableFloatOutput(enableFloatOutput)
        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
        .build()
}
