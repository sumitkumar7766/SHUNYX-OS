package com.shunyx.os.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.shunyx.os.domain.model.ClockFormatMode
import com.shunyx.os.domain.model.MatrixPowerMode
import com.shunyx.os.domain.model.TerminalFontSize
import com.shunyx.os.domain.model.UserPreferences
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.shunyxPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "shunyx_os_preferences"
)

interface SettingsRepository {
    val preferencesFlow: Flow<UserPreferences>
    suspend fun setMatrixEnabled(enabled: Boolean)
    suspend fun setClockFormatMode(mode: ClockFormatMode)
    suspend fun setHapticFeedbackEnabled(enabled: Boolean)
    suspend fun setTerminalFontSize(fontSize: TerminalFontSize)
    suspend fun setShowSystemApps(show: Boolean)
    suspend fun setTerminalHistoryEnabled(enabled: Boolean)
    suspend fun setTerminalSuggestionsEnabled(enabled: Boolean)
    suspend fun setHideSensitiveNotifications(hide: Boolean)
    suspend fun setImmersiveModeEnabled(enabled: Boolean)
    suspend fun setMatrixPowerMode(mode: MatrixPowerMode)
    suspend fun setBatterySaverProfileEnabled(enabled: Boolean)
    suspend fun setOperatorIdentityName(name: String)
}

class SettingsDataStore(
    private val context: Context
) : SettingsRepository {

    private object Keys {
        val MATRIX_ENABLED = booleanPreferencesKey("matrix_enabled")
        val CLOCK_FORMAT_MODE = stringPreferencesKey("clock_format_mode")
        val HAPTIC_FEEDBACK_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")
        val TERMINAL_FONT_SIZE = stringPreferencesKey("terminal_font_size")
        val SHOW_SYSTEM_APPS = booleanPreferencesKey("show_system_apps")
        val TERMINAL_HISTORY_ENABLED = booleanPreferencesKey("terminal_history_enabled")
        val TERMINAL_SUGGESTIONS_ENABLED = booleanPreferencesKey("terminal_suggestions_enabled")
        val HIDE_SENSITIVE_NOTIFICATIONS = booleanPreferencesKey("hide_sensitive_notifications")
        val IMMERSIVE_MODE_ENABLED = booleanPreferencesKey("immersive_mode_enabled")
        val MATRIX_POWER_MODE = stringPreferencesKey("matrix_power_mode")
        val BATTERY_SAVER_PROFILE = booleanPreferencesKey("battery_saver_profile")
        val OPERATOR_IDENTITY_NAME = stringPreferencesKey("operator_identity_name")
    }

    override val preferencesFlow: Flow<UserPreferences> =
        context.shunyxPreferencesDataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { prefs ->
                UserPreferences(
                    matrixEnabled = prefs[Keys.MATRIX_ENABLED] ?: true,
                    clockFormatMode = parseEnum(
                        raw = prefs[Keys.CLOCK_FORMAT_MODE],
                        fallback = ClockFormatMode.SYSTEM
                    ),
                    hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK_ENABLED] ?: true,
                    terminalFontSize = parseEnum(
                        raw = prefs[Keys.TERMINAL_FONT_SIZE],
                        fallback = TerminalFontSize.STANDARD
                    ),
                    showSystemApps = prefs[Keys.SHOW_SYSTEM_APPS] ?: false,
                    terminalHistoryEnabled = prefs[Keys.TERMINAL_HISTORY_ENABLED] ?: true,
                    terminalSuggestionsEnabled = prefs[Keys.TERMINAL_SUGGESTIONS_ENABLED] ?: true,
                    hideSensitiveNotifications = prefs[Keys.HIDE_SENSITIVE_NOTIFICATIONS] ?: true,
                    immersiveModeEnabled = prefs[Keys.IMMERSIVE_MODE_ENABLED] ?: false,
                    matrixPowerMode = parseEnum(
                        raw = prefs[Keys.MATRIX_POWER_MODE],
                        fallback = MatrixPowerMode.LOW
                    ),
                    batterySaverProfileEnabled = prefs[Keys.BATTERY_SAVER_PROFILE] ?: false,
                    operatorIdentityName = prefs[Keys.OPERATOR_IDENTITY_NAME] ?: ""
                )
            }

    override suspend fun setMatrixEnabled(enabled: Boolean) {
        context.shunyxPreferencesDataStore.edit { prefs ->
            prefs[Keys.MATRIX_ENABLED] = enabled
        }
    }

    override suspend fun setClockFormatMode(mode: ClockFormatMode) {
        context.shunyxPreferencesDataStore.edit { prefs ->
            prefs[Keys.CLOCK_FORMAT_MODE] = mode.name
        }
    }

    override suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
        context.shunyxPreferencesDataStore.edit { prefs ->
            prefs[Keys.HAPTIC_FEEDBACK_ENABLED] = enabled
        }
    }

    override suspend fun setTerminalFontSize(fontSize: TerminalFontSize) {
        context.shunyxPreferencesDataStore.edit { prefs ->
            prefs[Keys.TERMINAL_FONT_SIZE] = fontSize.name
        }
    }

    override suspend fun setShowSystemApps(show: Boolean) {
        context.shunyxPreferencesDataStore.edit { prefs ->
            prefs[Keys.SHOW_SYSTEM_APPS] = show
        }
    }

    override suspend fun setTerminalHistoryEnabled(enabled: Boolean) {
        context.shunyxPreferencesDataStore.edit { prefs ->
            prefs[Keys.TERMINAL_HISTORY_ENABLED] = enabled
        }
    }

    override suspend fun setTerminalSuggestionsEnabled(enabled: Boolean) {
        context.shunyxPreferencesDataStore.edit { prefs ->
            prefs[Keys.TERMINAL_SUGGESTIONS_ENABLED] = enabled
        }
    }

    override suspend fun setHideSensitiveNotifications(hide: Boolean) {
        context.shunyxPreferencesDataStore.edit { prefs ->
            prefs[Keys.HIDE_SENSITIVE_NOTIFICATIONS] = hide
        }
    }

    override suspend fun setImmersiveModeEnabled(enabled: Boolean) {
        context.shunyxPreferencesDataStore.edit { prefs ->
            prefs[Keys.IMMERSIVE_MODE_ENABLED] = enabled
        }
    }

    override suspend fun setMatrixPowerMode(mode: MatrixPowerMode) {
        context.shunyxPreferencesDataStore.edit { prefs ->
            prefs[Keys.MATRIX_POWER_MODE] = mode.name
        }
    }

    override suspend fun setBatterySaverProfileEnabled(enabled: Boolean) {
        context.shunyxPreferencesDataStore.edit { prefs ->
            prefs[Keys.BATTERY_SAVER_PROFILE] = enabled
        }
    }

    override suspend fun setOperatorIdentityName(name: String) {
        context.shunyxPreferencesDataStore.edit { prefs ->
            prefs[Keys.OPERATOR_IDENTITY_NAME] = name.trim()
        }
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
