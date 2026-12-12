package cloud.terrum.helium

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import org.json.JSONArray

/** Small dialog launched from the expanded foreground notification. */
class NotificationProfilePickerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val themeMode = getSharedPreferences("helium_store", MODE_PRIVATE).getString("theme_mode", "dark") ?: "dark"
        val light = themeMode == "light" || themeMode == "system"
        setTheme(if (light) android.R.style.Theme_Material_Light_Dialog_Alert else android.R.style.Theme_Material_Dialog_Alert)
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("helium_store", MODE_PRIVATE)
        val profiles = runCatching {
            val array = JSONArray(prefs.getString("profiles", "[]"))
            (0 until array.length()).mapNotNull { i ->
                val item = array.optJSONObject(i) ?: return@mapNotNull null
                val id = item.optString("id")
                val raw = item.optString("raw")
                if (id.isBlank() || raw.isBlank()) null else id to item.optString("name", "Сервер ${i + 1}")
            }
        }.getOrDefault(emptyList())
        if (profiles.isEmpty()) {
            AlertDialog.Builder(this).setTitle("Выбор сервера").setMessage("Нет сохранённых серверов")
                .setPositiveButton("Закрыть") { _, _ -> finish() }.setOnCancelListener { finish() }.show()
            return
        }
        val labels = profiles.map { it.second }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Выберите сервер").setItems(labels) { _, which ->
            startService(Intent(this, HeliumVpnService::class.java).setAction(HeliumVpnService.ACTION_SELECT_PROFILE)
                .putExtra(HeliumVpnService.EXTRA_SELECT_PROFILE_ID, profiles[which].first))
            finish()
        }.setOnCancelListener { finish() }.show()
    }
}
