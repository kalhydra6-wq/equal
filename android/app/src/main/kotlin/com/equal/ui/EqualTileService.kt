package com.equal.ui

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.equal.audio.EqualAudioControl

/** Quick Settings tile that toggles the phone EQ switch, adapted from Amla (MIT, see THIRD_PARTY_NOTICES.md). */
class EqualTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        update()
    }

    override fun onClick() {
        super.onClick()
        EqualAudioControl.toggle()
        update()
    }

    private fun update() {
        val tile = qsTile ?: return
        tile.state = if (EqualAudioControl.enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (EqualAudioControl.enabled) "Equal EQ on" else "Equal EQ off"
        tile.contentDescription = "Toggle Equal phone EQ"
        runCatching { tile.updateTile() }
    }

    companion object {
        fun requestUpdate(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                runCatching {
                    TileService.requestListeningState(context, ComponentName(context, EqualTileService::class.java))
                }
            }
        }
    }
}
