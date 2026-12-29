package cl.joshua.seguimientotc.util

import android.content.Context

object PrefsHelper {
    private const val PREFS_NAME = "seguimiento_tc_prefs"
    private const val KEY_API_URL = "api_url"
    private const val KEY_API_TOKEN = "api_token"
    private const val KEY_LOCAL_READ_ONLY = "local_read_only"
    private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
    private const val KEY_HIDE_AMOUNTS = "hide_amounts"
    private const val KEY_SCREEN_SECURE = "screen_secure"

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

    // Activo por defecto para solicitar huella / PIN desde el primer ingreso
    fun isBiometricEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_BIOMETRIC_ENABLED, true)

    fun setBiometricEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    }

    fun isHideAmounts(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_HIDE_AMOUNTS, false)

    fun setHideAmounts(context: Context, hidden: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_HIDE_AMOUNTS, hidden).apply()
    }

    // FLAG_SECURE activo por defecto para ocultar montos en Apps Recientes / capturas
    fun isScreenSecureEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SCREEN_SECURE, true)

    fun setScreenSecureEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SCREEN_SECURE, enabled).apply()
    }

    fun isConfigured(context: Context): Boolean =
        getApiUrl(context).startsWith("https://") && getApiToken(context).isNotBlank()
}
