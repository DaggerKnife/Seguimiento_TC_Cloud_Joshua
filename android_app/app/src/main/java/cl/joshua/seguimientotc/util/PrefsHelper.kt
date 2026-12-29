package cl.joshua.seguimientotc.util

import android.content.Context
import cl.joshua.seguimientotc.data.UserProfile

object PrefsHelper {
    private const val PREFS_NAME = "seguimiento_tc_prefs"
    private const val KEY_API_URL = "api_url"
    private const val KEY_API_TOKEN = "api_token"
    private const val KEY_LOCAL_READ_ONLY = "local_read_only"
    private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
    private const val KEY_HIDE_AMOUNTS = "hide_amounts"
    private const val KEY_SCREEN_SECURE = "screen_secure"

    // Sesión de usuario autenticado contra pestaña "Usuarios"
    private const val KEY_SESSION_TOKEN = "session_token"
    private const val KEY_USER_RUT = "user_rut"
    private const val KEY_USER_NOMBRE = "user_nombre"
    private const val KEY_USER_ROL = "user_rol"
    private const val KEY_USER_PERSONAS = "user_personas"
    private const val KEY_USER_NOTAS = "user_notas"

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

    fun getSessionToken(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SESSION_TOKEN, "").orEmpty()

    fun getSavedUser(context: Context): UserProfile? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val token = prefs.getString(KEY_SESSION_TOKEN, "").orEmpty()
        val rut = prefs.getString(KEY_USER_RUT, "").orEmpty()
        if (token.isBlank() || rut.isBlank()) return null
        val nombre = prefs.getString(KEY_USER_NOMBRE, rut).orEmpty().ifBlank { rut }
        val rol = prefs.getString(KEY_USER_ROL, "CONSULTA").orEmpty().ifBlank { "CONSULTA" }
        val personasRaw = prefs.getString(KEY_USER_PERSONAS, "").orEmpty()
        val personas = personasRaw.split("||").map { it.trim() }.filter { it.isNotEmpty() }
        val notas = prefs.getString(KEY_USER_NOTAS, "").orEmpty()
        return UserProfile(
            rut = rut,
            nombre = nombre,
            rol = rol,
            personasPermitidas = personas,
            habilitado = true,
            notas = notas
        )
    }

    fun saveSession(context: Context, sessionToken: String, user: UserProfile) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SESSION_TOKEN, sessionToken.trim())
            .putString(KEY_USER_RUT, user.rut.trim())
            .putString(KEY_USER_NOMBRE, user.nombre.trim())
            .putString(KEY_USER_ROL, user.rol.trim().uppercase())
            .putString(KEY_USER_PERSONAS, user.personasPermitidas.joinToString("||"))
            .putString(KEY_USER_NOTAS, user.notas.trim())
            .apply()
    }

    fun updateSavedUserProfile(context: Context, user: UserProfile) {
        val currentToken = getSessionToken(context)
        if (currentToken.isNotBlank()) {
            saveSession(context, currentToken, user)
        }
    }

    fun clearSession(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SESSION_TOKEN)
            .remove(KEY_USER_RUT)
            .remove(KEY_USER_NOMBRE)
            .remove(KEY_USER_ROL)
            .remove(KEY_USER_PERSONAS)
            .remove(KEY_USER_NOTAS)
            .apply()
    }

    fun isConfigured(context: Context): Boolean =
        getApiUrl(context).startsWith("https://") && getApiToken(context).isNotBlank()
}
