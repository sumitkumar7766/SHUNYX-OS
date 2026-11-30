package com.shunyx.os.data.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.shunyx.os.domain.model.SecurityEvent
import com.shunyx.os.domain.model.SecurityEventSeverity
import com.shunyx.os.domain.model.SecurityEventType
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.securityEventsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "shunyx_security_events"
)

interface SecurityEventRepository {
    val eventsFlow: Flow<List<SecurityEvent>>
    suspend fun recordEvent(event: SecurityEvent)
    suspend fun clearEvents()
}

/**
 * Bounded local-only security event log (max 100 events).
 * Never stores PINs, hashes, or raw authentication inputs.
 */
class DataStoreSecurityEventRepository(
    private val context: Context
) : SecurityEventRepository {

    private val eventsKey = stringPreferencesKey("events_json")

    override val eventsFlow: Flow<List<SecurityEvent>> =
        context.securityEventsDataStore.data
            .catch { err ->
                if (err is IOException) emit(emptyPreferences()) else throw err
            }
            .map { prefs -> decode(prefs[eventsKey]) }

    override suspend fun recordEvent(event: SecurityEvent) {
        context.securityEventsDataStore.edit { prefs ->
            val current = decode(prefs[eventsKey])
            val next = (listOf(event) + current).take(MAX_EVENTS)
            prefs[eventsKey] = encode(next)
        }
    }

    override suspend fun clearEvents() {
        context.securityEventsDataStore.edit { prefs ->
            prefs[eventsKey] = "[]"
        }
    }

    private fun encode(events: List<SecurityEvent>): String {
        val arr = JSONArray()
        events.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("type", e.type.name)
                    put("ts", e.timestampMillis)
                    if (e.packageName != null) put("pkg", e.packageName)
                    put("res", e.resultLabel)
                    put("sev", e.severity.name)
                    put("desc", e.description.take(160))
                }
            )
        }
        return arr.toString()
    }

    private fun decode(raw: String?): List<SecurityEvent> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length().coerceAtMost(MAX_EVENTS)) {
                for (i in 0 until arr.length().coerceAtMost(MAX_EVENTS)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val type = runCatching { SecurityEventType.valueOf(obj.optString("type")) }.getOrNull()
                    val sev = runCatching { SecurityEventSeverity.valueOf(obj.optString("sev")) }
                        .getOrDefault(SecurityEventSeverity.INFO)
                    if (id.isBlank() || type == null) continue
                    add(
                        SecurityEvent(
                            id = id,
                            type = type,
                            timestampMillis = obj.optLong("ts", 0L),
                            packageName = obj.optString("pkg").takeIf { it.isNotBlank() },
                            resultLabel = obj.optString("res", "OK"),
                            severity = sev,
                            description = obj.optString("desc", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        const val MAX_EVENTS = 100
    }
}
