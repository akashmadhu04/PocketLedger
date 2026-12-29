package com.pocketledger.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "pocketledger_prefs")

data class AppPrefs(
    val currencyCode: String = "INR",
    val themeMode: String = "DARK", // DARK, LIGHT, SYSTEM
    val dynamicColor: Boolean = false,
    val hideBalances: Boolean = false,
    val biometricEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val smsParserEnabled: Boolean = false,
    val autoBackupEnabled: Boolean = true,
    val lastUsedAccountId: Long = 1L,
    val lastBackupEpochMs: Long = 0L,
    val cachedSafeToSpendMinor: Long = 0L
)

class UserPreferences(private val context: Context) {
    private object Keys {
        val CURRENCY = stringPreferencesKey("currency_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val HIDE_BALANCES = booleanPreferencesKey("hide_balances")
        val BIOMETRIC = booleanPreferencesKey("biometric_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val SMS_PARSER = booleanPreferencesKey("sms_parser_enabled")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup_enabled")
        val LAST_ACCOUNT_ID = longPreferencesKey("last_used_account_id")
        val LAST_BACKUP_MS = longPreferencesKey("last_backup_epoch_ms")
        val CACHED_STS = longPreferencesKey("cached_sts_minor")
    }

    val prefsFlow: Flow<AppPrefs> = context.dataStore.data.map { p ->
        AppPrefs(
            currencyCode = p[Keys.CURRENCY] ?: "INR",
            themeMode = p[Keys.THEME_MODE] ?: "DARK",
            dynamicColor = p[Keys.DYNAMIC_COLOR] ?: false,
            hideBalances = p[Keys.HIDE_BALANCES] ?: false,
            biometricEnabled = p[Keys.BIOMETRIC] ?: false,
            pinHash = p[Keys.PIN_HASH] ?: "",
            pinSalt = p[Keys.PIN_SALT] ?: "",
            smsParserEnabled = p[Keys.SMS_PARSER] ?: false,
            autoBackupEnabled = p[Keys.AUTO_BACKUP] ?: true,
            lastUsedAccountId = p[Keys.LAST_ACCOUNT_ID] ?: 1L,
            lastBackupEpochMs = p[Keys.LAST_BACKUP_MS] ?: 0L,
            cachedSafeToSpendMinor = p[Keys.CACHED_STS] ?: 0L
        )
    }

    suspend fun setCurrency(code: String) { context.dataStore.edit { it[Keys.CURRENCY] = code } }
    suspend fun setThemeMode(mode: String) { context.dataStore.edit { it[Keys.THEME_MODE] = mode } }
    suspend fun setDynamicColor(enabled: Boolean) { context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled } }
    suspend fun setHideBalances(hide: Boolean) { context.dataStore.edit { it[Keys.HIDE_BALANCES] = hide } }
    suspend fun setBiometric(enabled: Boolean) { context.dataStore.edit { it[Keys.BIOMETRIC] = enabled } }
    suspend fun setPin(hash: String, salt: String) {
        context.dataStore.edit {
            it[Keys.PIN_HASH] = hash
            it[Keys.PIN_SALT] = salt
        }
    }
    suspend fun setSmsParserEnabled(enabled: Boolean) { context.dataStore.edit { it[Keys.SMS_PARSER] = enabled } }
    suspend fun setAutoBackupEnabled(enabled: Boolean) { context.dataStore.edit { it[Keys.AUTO_BACKUP] = enabled } }
    suspend fun setLastUsedAccountId(id: Long) { context.dataStore.edit { it[Keys.LAST_ACCOUNT_ID] = id } }
    suspend fun setLastBackupEpochMs(ms: Long) { context.dataStore.edit { it[Keys.LAST_BACKUP_MS] = ms } }
    suspend fun setCachedSafeToSpend(minor: Long) { context.dataStore.edit { it[Keys.CACHED_STS] = minor } }
}
