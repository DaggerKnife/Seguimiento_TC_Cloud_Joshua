package cl.joshua.seguimientotc.util

import java.security.MessageDigest

object AdminAuthHelper {
    // SHA-256 de las credenciales administrativas definidas en la app web (Index2.html)
    private const val EXPECTED_USER_HASH = "2c9cdec8ea9328afb1bd7f4594c0c7b30d00bae3e473428a07562fcc74defa57"
    private const val EXPECTED_PASS_HASH = "2b89fbeea7e4f486f884c3398ac2b2eb4d46b41cff11f6d5cada34db23992081"

    fun validateCredentials(user: String, pass: String): Boolean {
        return sha256(user.trim()) == EXPECTED_USER_HASH && sha256(pass) == EXPECTED_PASS_HASH
    }

    internal fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
