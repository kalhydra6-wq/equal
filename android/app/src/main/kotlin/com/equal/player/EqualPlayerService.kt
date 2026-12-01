package com.equal.player

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.equal.MainActivity

/**
 * Foreground media playback service for Equal Player, adapted from Amla
 * (MIT, kalhydra6-wq), see THIRD_PARTY_NOTICES.md.
 *
 * It plays only what the person opens locally; no global audio effect is
 * touched and nothing is uploaded. The manifest registers this service with
 * foregroundServiceType="mediaPlayback" and the MediaSessionService action.
 */
@UnstableApi
class EqualPlayerService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var session: MediaSession? = null
    private var processor: EqualEngineProcessor? = null

    override fun onCreate() {
        super.onCreate()
        val dsp = EqualEngineProcessor()
        processor = dsp
        EqualEngineAdapter.pause(dsp)

        val exoPlayer = ExoPlayer.Builder(this, EqualRenderersFactory(this, dsp))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        player = exoPlayer

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(openApp)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        player?.release()
        session?.release()
        processor?.release()
        player = null
        session = null
        processor = null
        super.onDestroy()
    }
}
