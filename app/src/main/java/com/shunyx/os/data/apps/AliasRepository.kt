package com.shunyx.os.data.apps

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.shunyx.os.domain.model.AppAlias
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.aliasesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "shunyx_aliases"
)

sealed interface AliasMutationResult {
    data class Success(val alias: AppAlias) : AliasMutationResult
    data class Error(val message: String) : AliasMutationResult
}

object AliasValidator {
    private val aliasPattern = Regex("^[a-z0-9_-]{1,24}$")

    val reservedCommands: Set<String> = setOf(
        "help", "clear", "status", "time", "about", "version",
        "apps", "import", "launch", "open", "lock", "unlock",
        "remove", "pin", "app", "alias", "settings", "battery", "network"
    )

    fun normalize(raw: String): String = raw.trim().lowercase(Locale.ENGLISH)

    fun validate(rawAlias: String, existingAliases: List<AppAlias>): String? {
        val normalized = normalize(rawAlias)
        if (normalized.isEmpty()) return "Alias cannot be empty."
        if (!aliasPattern.matches(normalized)) {
            return "Alias must be 1–24 chars using a-z, 0-9, '_' or '-'."
        }
        if (normalized in reservedCommands) {
            return "Alias '$normalized' conflicts with a reserved SHUNYX command."
        }
        if (existingAliases.any { it.alias == normalized }) {
            return "Alias '$normalized' already exists."
        }
        return null
    }
}

interface AliasRepository {
    val aliasesFlow: Flow<List<AppAlias>>
    suspend fun createAlias(
        rawAlias: String,
        packageName: String,
        nowMillis: Long = System.currentTimeMillis()
    ): AliasMutationResult

    suspend fun deleteAlias(rawAlias: String): Boolean
    suspend fun deleteAliasesForPackage(packageName: String)
    suspend fun clearAllAliases()
}

class DataStoreAliasRepository(
    private val context: Context
) : AliasRepository {

    private val aliasesJsonKey = stringPreferencesKey("aliases_json")

    override val aliasesFlow: Flow<List<AppAlias>> =
        context.aliasesDataStore.data
            .catch { exception ->
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }
            .map { prefs ->
                decodeAliases(prefs[aliasesJsonKey]).sortedBy { it.alias }
            }

    override suspend fun createAlias(
        rawAlias: String,
        packageName: String,
        nowMillis: Long
    ): AliasMutationResult {
        val normalized = AliasValidator.normalize(rawAlias)
        var result: AliasMutationResult = AliasMutationResult.Error("Unknown error")

        context.aliasesDataStore.edit { prefs ->
            val current = decodeAliases(prefs[aliasesJsonKey])
            val error = AliasValidator.validate(normalized, current)
            if (error != null) {
                result = AliasMutationResult.Error(error)
                return@edit
            }
            val created = AppAlias(
                alias = normalized,
                packageName = packageName,
                createdAt = nowMillis,
                enabled = true
            )
            prefs[aliasesJsonKey] = encodeAliases(current + created)
            result = AliasMutationResult.Success(created)
        }
        return result
    }

    override suspend fun deleteAlias(rawAlias: String): Boolean {
        val normalized = AliasValidator.normalize(rawAlias)
        var removed = false
        context.aliasesDataStore.edit { prefs ->
            val current = decodeAliases(prefs[aliasesJsonKey])
            val filtered = current.filterNot { it.alias == normalized }
            removed = filtered.size != current.size
            if (removed) {
                prefs[aliasesJsonKey] = encodeAliases(filtered)
            }
        }
        return removed
    }

    override suspend fun deleteAliasesForPackage(packageName: String) {
        context.aliasesDataStore.edit { prefs ->
            val filtered = decodeAliases(prefs[aliasesJsonKey]).filterNot { it.packageName == packageName }
            prefs[aliasesJsonKey] = encodeAliases(filtered)
        }
    }

    override suspend fun clearAllAliases() {
        context.aliasesDataStore.edit { prefs ->
            prefs[aliasesJsonKey] = "[]"
        }
    }

    private fun encodeAliases(list: List<AppAlias>): String {
        val array = JSONArray()
        list.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("alias", item.alias)
                    put("pkg", item.packageName)
                    put("ts", item.createdAt)
                    put("enabled", item.enabled)
                }
            )
        }
        return array.toString()
    }

    private fun decodeAliases(raw: String?): List<AppAlias> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val alias = obj.optString("alias")
                    val pkg = obj.optString("pkg")
                    if (alias.isBlank() || pkg.isBlank()) continue
                    add(
                        AppAlias(
                            alias = alias,
                            packageName = pkg,
                            createdAt = obj.optLong("ts", 0L),
                            enabled = obj.optBoolean("enabled", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
