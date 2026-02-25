package com.midxv.cloudx

import android.content.Context
import android.content.SharedPreferences

class SettingsManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("CloudX_Prefs", Context.MODE_PRIVATE)

    fun saveCredentials(bucketName: String, region: String, keyId: String, appKey: String) {
        prefs.edit()
            .putString("BUCKET_NAME", bucketName)
            .putString("REGION", region)
            .putString("KEY_ID", keyId)
            .putString("APP_KEY", appKey)
            .apply()
    }

    fun hasCredentials(): Boolean = prefs.getString("KEY_ID", "")?.isNotEmpty() == true
    fun getBucketName(): String = prefs.getString("BUCKET_NAME", "") ?: ""
    fun getRegion(): String = prefs.getString("REGION", "") ?: ""
    fun getKeyId(): String = prefs.getString("KEY_ID", "") ?: ""
    fun getAppKey(): String = prefs.getString("APP_KEY", "") ?: ""

    fun setDarkTheme(isDark: Boolean) = prefs.edit().putBoolean("DARK_THEME", isDark).apply()
    fun isDarkTheme(): Boolean = prefs.getBoolean("DARK_THEME", true)

    fun setWifiOnly(wifiOnly: Boolean) = prefs.edit().putBoolean("WIFI_ONLY", wifiOnly).apply()
    fun isWifiOnly(): Boolean = prefs.getBoolean("WIFI_ONLY", false)

    fun setCacheSize(sizeMb: Int) = prefs.edit().putInt("CACHE_SIZE", sizeMb).apply()
    fun getCacheSize(): Int = prefs.getInt("CACHE_SIZE", 500)

    fun setGridColumns(cols: Int) = prefs.edit().putInt("GRID_COLS", cols).apply()
    fun getGridColumns(): Int = prefs.getInt("GRID_COLS", 1)

    fun getLastUpdateCheck(): Long = prefs.getLong("LAST_UPDATE_CHECK", 0L)
    fun setLastUpdateCheck(timeMillis: Long) = prefs.edit().putLong("LAST_UPDATE_CHECK", timeMillis).apply()

    // NEW: Biometric Lock Settings
    fun setBiometricLock(enabled: Boolean) = prefs.edit().putBoolean("BIOMETRIC_LOCK", enabled).apply()
    fun isBiometricLockEnabled(): Boolean = prefs.getBoolean("BIOMETRIC_LOCK", false)

    fun logout() = prefs.edit().clear().apply()
}