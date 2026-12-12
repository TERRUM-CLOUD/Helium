package cloud.terrum.helium

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A condition over a profile entity. Values are persisted as user-authored rules. */
data class PresetCondition(
    val entity: String = "protocol",
    val operator: String = "equals",
    val value: String = ""
)

/** A data-driven connection scenario with AND/OR condition groups. */
data class ConnectionPreset(
    val id: String,
    val name: String,
    val strategy: String = "fastest",
    val protocol: String = "Все",
    val timeoutSeconds: Int = 5,
    val autoSwitch: Boolean = false,
    val intervalMinutes: Int = 5,
    val minImprovementPercent: Int = 20,
    val conditionLogic: String = "all",
    val conditions: List<PresetCondition> = emptyList(),
    val action: String = "connect"
) {
    private fun extract(raw: String, keys: List<String>, fallback: String = ""): String {
        keys.forEach { key ->
            val json = Regex("(?i)[\"']$key[\"']\\s*:\\s*[\"']([^\"']+)").find(raw)?.groupValues?.getOrNull(1)
            if (!json.isNullOrBlank()) return json
            val query = Regex("(?i)(?:[?&])$key=([^&#]+)").find(raw)?.groupValues?.getOrNull(1)
            if (!query.isNullOrBlank()) return query
        }
        return fallback
    }

    fun matches(profile: Profile): Boolean {
        if (id == "builtin-fastest" && conditions.isEmpty()) return true
        val active = conditions.filter { it.value.isNotBlank() }
        if (active.isEmpty()) return protocol == "Все" || profile.protocol.equals(protocol, true)
        val results = active.map { condition ->
            val actual = when (condition.entity) {
                "name" -> profile.name
                "address" -> profile.address
                "protocol" -> profile.protocol
                "transport" -> extract(profile.raw, listOf("network", "type", "transport"))
                "port" -> extract(profile.raw, listOf("port"), Regex("@[^:/?#]+:(\\d{2,5})").find(profile.raw)?.groupValues?.getOrNull(1).orEmpty())
                "country" -> Regex("(?i)\\b(US|USA|United States|FR|France|DE|Germany|FI|Finland|NL|Netherlands|LV|Latvia|RU|Russia)\\b").find(profile.name + " " + profile.address + " " + profile.raw)?.value.orEmpty()
                "security" -> extract(profile.raw, listOf("security"))
                "tls" -> extract(profile.raw, listOf("tls", "reality"))
                "flow" -> extract(profile.raw, listOf("flow"))
                "subscription" -> if (profile.isSubscription) (profile.sourceId ?: "subscription") else "manual"
                "raw" -> profile.raw
                else -> ""
            }
            val expected = condition.value
            when (condition.operator) {
                "equals" -> actual.equals(expected, true)
                "not_equals" -> !actual.equals(expected, true)
                "contains" -> actual.contains(expected, true)
                "not_contains" -> !actual.contains(expected, true)
                "starts_with" -> actual.startsWith(expected, true)
                "ends_with" -> actual.endsWith(expected, true)
                "regex" -> runCatching { Regex(expected, RegexOption.IGNORE_CASE).containsMatchIn(actual) }.getOrDefault(false)
                else -> false
            }
        }
        return if (conditionLogic == "any") results.any { it } else results.all { it }
    }
}

internal object ConnectionPresetStore {
    private const val PREFS = "helium_store"
    private const val KEY = "connection_presets_v2"
    private const val LEGACY_KEY = "connection_presets_v1"

    fun load(context: Context): List<ConnectionPreset> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, null) ?: prefs.getString(LEGACY_KEY, null)
        val saved = runCatching {
            val array = JSONArray(raw ?: "[]")
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                val rules = o.optJSONArray("conditions") ?: JSONArray()
                val conditions = (0 until rules.length()).mapNotNull { j ->
                    val r = rules.optJSONObject(j) ?: return@mapNotNull null
                    PresetCondition(r.optString("entity", "protocol"), r.optString("operator", "equals"), r.optString("value"))
                }
                ConnectionPreset(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    name = o.optString("name", "Мой пресет"),
                    strategy = o.optString("strategy", "fastest"),
                    protocol = o.optString("protocol", "Все"),
                    timeoutSeconds = o.optInt("timeout", 5).coerceIn(2, 15),
                    autoSwitch = o.optBoolean("autoSwitch", false),
                    intervalMinutes = o.optInt("interval", 5).coerceIn(1, 30),
                    minImprovementPercent = o.optInt("improvement", 20).coerceIn(5, 80),
                    conditionLogic = o.optString("conditionLogic", "all"),
                    conditions = conditions,
                    action = o.optString("action", "connect")
                )
            }
        }.getOrDefault(emptyList())
        return listOf(ConnectionPreset("builtin-fastest", "Самый быстрый", "fastest", autoSwitch = true)) + saved.filterNot { it.id == "builtin-fastest" }
    }

    fun save(context: Context, presets: List<ConnectionPreset>) {
        val array = JSONArray()
        presets.filterNot { it.id == "builtin-fastest" }.forEach { p ->
            val rules = JSONArray()
            p.conditions.forEach { r -> rules.put(JSONObject().put("entity", r.entity).put("operator", r.operator).put("value", r.value)) }
            array.put(JSONObject().put("id", p.id).put("name", p.name).put("strategy", p.strategy)
                .put("protocol", p.protocol).put("timeout", p.timeoutSeconds).put("autoSwitch", p.autoSwitch)
                .put("interval", p.intervalMinutes).put("improvement", p.minImprovementPercent)
                .put("conditionLogic", p.conditionLogic).put("conditions", rules).put("action", p.action))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }
}
