package com.shunyx.os.data.apps

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.shunyx.os.domain.model.ManagedApp
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.managedAppsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "shunyx_managed_apps"
)

interface ManagedAppRepository {
    val managedAppsFlow: Flow<List<ManagedApp>>
    suspend fun upsertManagedApp(app: ManagedApp)
    suspend fun upsertManagedApps(apps: List<ManagedApp>)
    suspend fun removeManagedApp(packageName: String)
    suspend fun clearAllManagedApps()
    suspend fun updateProtection(packageName: String, isProtected: Boolean)
    suspend fun updateCustomAlias(packageName: String, alias: String?)
    suspend fun updateLastAuthenticated(packageName: String, timestampMillis: Long)
}

class DataStoreManagedAppRepository(
    private val context: Context
) : ManagedAppRepository {

    private val appsJsonKey = stringPreferencesKey("managed_apps_json")

    override val managedAppsFlow: Flow<List<ManagedApp>> =
        context.managedAppsDataStore.data
            .catch { exception ->
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }
            .map { prefs ->
                decodeApps(prefs[appsJsonKey]).sortedWith(
                    compareBy(String.CASE_INSENSITIVE_ORDER) { it.appName }
                )
            }

    override suspend fun upsertManagedApp(app: ManagedApp) {
        upsertManagedApps(listOf(app))
    }

    override suspend fun upsertManagedApps(apps: List<ManagedApp>) {
        if (apps.isEmpty()) return
        context.managedAppsDataStore.edit { prefs ->
            val current = decodeApps(prefs[appsJsonKey]).associateBy { it.packageName }.toMutableMap()
            apps.forEach { current[it.packageName] = it }
            prefs[appsJsonKey] = encodeApps(current.values.toList())
        }
    }

    override suspend fun removeManagedApp(packageName: String) {
        context.managedAppsDataStore.edit { prefs ->
            val filtered = decodeApps(prefs[appsJsonKey]).filterNot { it.packageName == packageName }
            prefs[appsJsonKey] = encodeApps(filtered)
        }
    }

    override suspend fun clearAllManagedApps() {
        context.managedAppsDataStore.edit { prefs ->
            prefs[appsJsonKey] = "[]"
        }
    }

    override suspend fun updateProtection(packageName: String, isProtected: Boolean) {
        context.managedAppsDataStore.edit { prefs ->
            val updated = decodeApps(prefs[appsJsonKey]).map { app ->
                if (app.packageName == packageName) app.copy(isProtected = isProtected) else app
            }
            prefs[appsJsonKey] = encodeApps(updated)
        }
    }

    override suspend fun updateCustomAlias(packageName: String, alias: String?) {
        context.managedAppsDataStore.edit { prefs ->
            val updated = decodeApps(prefs[appsJsonKey]).map { app ->
                if (app.packageName == packageName) app.copy(customAlias = alias) else app
            }
            prefs[appsJsonKey] = encodeApps(updated)
        }
    }

    override suspend fun updateLastAuthenticated(packageName: String, timestampMillis: Long) {
        context.managedAppsDataStore.edit { prefs ->
            val updated = decodeApps(prefs[appsJsonKey]).map { app ->
                if (app.packageName == packageName) {
                    app.copy(lastAuthenticatedTimestamp = timestampMillis)
                } else {
                    app
                }
            }
            prefs[appsJsonKey] = encodeApps(updated)
        }
    }

    private fun encodeApps(apps: List<ManagedApp>): String {
        val array = JSONArray()
        apps.forEach { app ->
            array.put(
                JSONObject().apply {
                    put("pkg", app.packageName)
                    put("name", app.appName)
                    put("ts", app.importTimestamp)
                    put("imported", app.isImported)
                    put("protected", app.isProtected)
                    if (app.customAlias != null) put("alias", app.customAlias)
                    if (app.lastAuthenticatedTimestamp != null) {
                        put("lastAuth", app.lastAuthenticatedTimestamp)
                    }
                    put("ver", app.configurationVersion)
                }
            )
        }
        return array.toString()
    }

    private fun decodeApps(raw: String?): List<ManagedApp> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val pkg = obj.optString("pkg")
                    val name = obj.optString("name")
                    if (pkg.isBlank() || name.isBlank()) continue
                    add(
                        ManagedApp(
                            packageName = pkg,
                            appName = name,
                            importTimestamp = obj.optLong("ts", 0L),
                            isImported = obj.optBoolean("imported", true),
                            isProtected = obj.optBoolean("protected", false),
                            customAlias = obj.optString("alias").takeIf { it.isNotBlank() },
                            lastAuthenticatedTimestamp = if (obj.has("lastAuth")) {
                                obj.optLong("lastAuth")
                            } else {
                                null
                            },
                            isInstalled = true,
                            configurationVersion = obj.optInt("ver", 1)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
