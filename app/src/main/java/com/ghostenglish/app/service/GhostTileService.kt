package com.ghostenglish.app.service

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.ghostenglish.app.data.PrefsManager

class GhostTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pi = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
                startActivityAndCollapse(pi)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
            return
        }

        val nextState = !PrefsManager.isOverlayEnabled(this)
        PrefsManager.setOverlayEnabled(this, nextState)
        if (nextState) {
            GhostOverlayService.sendCommand(this, GhostOverlayService.ACTION_START_OVERLAY)
        } else {
            GhostOverlayService.sendCommand(this, GhostOverlayService.ACTION_STOP_ALL)
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val enabled = PrefsManager.isOverlayEnabled(this) && Settings.canDrawOverlays(this)
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = if (enabled) "Ativo na tela" else "Pausado"
        tile.updateTile()
    }
}
