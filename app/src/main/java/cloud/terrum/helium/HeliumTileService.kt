package cloud.terrum.helium

import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import org.json.JSONObject

/** Quick Settings tile: toggles the currently selected Helium profile. */
class HeliumTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val prefs = getSharedPreferences("helium_vpn", MODE_PRIVATE)
        val state = prefs.getString("state", "DISCONNECTED") ?: "DISCONNECTED"
        if (state == "CONNECTED" || state == "CONNECTING") {
            startService(Intent(this, HeliumVpnService::class.java).setAction(HeliumVpnService.ACTION_STOP))
            qsTile?.state = Tile.STATE_INACTIVE
            qsTile?.label = "Helium · Отключение"
            qsTile?.updateTile()
            return
        }
        val raw = prefs.getString("selected_profile_raw", null)
        if (raw.isNullOrBlank()) {
            openAppForSetup()
            return
        }
        if (VpnService.prepare(this) != null) {
            openAppForSetup()
            return
        }
        val intent = Intent(this, HeliumVpnService::class.java).apply {
            action = HeliumVpnService.ACTION_START
            putExtra(HeliumVpnService.EXTRA_RAW, raw)
            putExtra(HeliumVpnService.EXTRA_ENGINE_CONFIG, prefs.getString("selected_profile_engine", ""))
            putExtra(HeliumVpnService.EXTRA_NAME, prefs.getString("selected_profile_name", "Helium"))
        }
        ContextCompat.startForegroundService(this, intent)
        qsTile?.state = Tile.STATE_ACTIVE
        qsTile?.label = "Helium · Подключение"
        qsTile?.updateTile()
    }

    private fun openAppForSetup() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra("tile_request_connect", true)
        startActivityAndCollapse(intent)
    }

    private fun refreshTile() {
        val prefs = getSharedPreferences("helium_vpn", MODE_PRIVATE)
        val state = prefs.getString("state", "DISCONNECTED") ?: "DISCONNECTED"
        val connected = state == "CONNECTED"
        qsTile?.state = if (connected) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        qsTile?.label = if (connected) "Helium · Подключено" else "Helium VPN"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            qsTile?.subtitle = if (connected) prefs.getString("selected_profile_name", "Активно") else "Быстрое подключение"
        }
        qsTile?.updateTile()
    }
}
