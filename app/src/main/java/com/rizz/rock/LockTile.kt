package com.rizz.rock

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class LockTile:TileService() {
    override fun onStartListening() {
        qsTile?.apply {
            state=Tile.STATE_INACTIVE
            subtitle="End all sessions"
            updateTile()
        }
    }
    override fun onClick() {
        rock.lockDeviceSessions()
        rock.log("Sessions locked")
        qsTile?.apply { subtitle="Sessions cleared"; updateTile() }
    }
}
