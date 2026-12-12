package cl.joshua.seguimientotc.util

import android.content.Context

object PrefsHelper {
    private const val PREFS_NAME = "seguimiento_tc_prefs"
    private const val KEY_API_URL = "api_url"
    private const val KEY_API_TOKEN = "api_token"
    private const val KEY_LOCAL_READ_ONLY = "local_read_only"
    private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"

    fun getApiUrl(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_API_URL, "").orEmpty()

    fun setApiUrl(context: Context, value: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_API_URL, value.trim()).apply()
    }

    fun getApiToken(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_API_TOKEN, "").orEmpty()

    fun setApiToken(context: Context, value: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_API_TOKEN, value.trim()).apply()
    }

    fun isLocalReadOnly(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_LOCAL_READ_ONLY, false)

    fun setLocalReadOnly(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_LOCAL_READ_ONLY, enabled).apply()
    }

    fun isBiometricEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_BIOMETRIC_ENABLED, false)

    fun setBiometricEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    }

    fun isConfigured(context: Context): Boolean =
        getApiUrl(context).startsWith("https://") && getApiToken(context).isNotBlank()
}
