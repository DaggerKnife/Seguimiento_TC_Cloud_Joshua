package cl.joshua.seguimientotc.util

import java.util.Base64

data class QuickConnectionConfig(
    val url: String,
    val token: String
)

/**
 * Codifica y decodifica un código compacto (STC1:...) para configurar
 * la URL (/exec) y API_TOKEN en otros dispositivos familiares en 1 toque.
 * Utiliza java.util.Base64 (API 26+ y JVM puro) para total testabilidad.
 */
object ConnectionCodeHelper {
    private const val PREFIX = "STC1:"

    fun encode(url: String, token: String): String {
        val u = url.trim()
        val t = token.trim()
        require(u.startsWith("https://") && t.isNotBlank()) {
            "URL (/exec) o API_TOKEN inválidos."
        }
        val payload = "$u\n$t"
        val b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(payload.toByteArray(Charsets.UTF_8))
        return "$PREFIX$b64"
    }

    fun decode(rawCode: String): QuickConnectionConfig? {
        val clean = rawCode.trim()
        if (!clean.startsWith(PREFIX, ignoreCase = true)) return null
        val encoded = clean.substring(PREFIX.length).trim()
        if (encoded.isBlank()) return null
        return try {
            val decoded = String(Base64.getUrlDecoder().decode(encoded), Charsets.UTF_8)
            val lines = decoded.split("\n")
            if (lines.size < 2) return null
            val url = lines[0].trim()
            val token = lines[1].trim()
            if (!url.startsWith("https://") || token.isBlank()) null
            else QuickConnectionConfig(url = url, token = token)
        } catch (_: Exception) {
            null
        }
    }
}
