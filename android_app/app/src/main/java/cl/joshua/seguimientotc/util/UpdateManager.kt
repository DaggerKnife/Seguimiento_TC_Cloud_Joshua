package cl.joshua.seguimientotc.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.math.max

data class ReleaseManifest(
    val version: String,
    val versionCode: Int,
    val apkUrl: String,
    val apkSha256: String,
    val notes: String,
    val mandatory: Boolean,
    val releasedAt: String
)

sealed class UpdateCheckResult {
    data class UpToDate(
        val currentVersion: String,
        val currentCode: Int,
        val latestVersion: String
    ) : UpdateCheckResult()

    data class UpdateAvailable(
        val currentVersion: String,
        val currentCode: Int,
        val manifest: ReleaseManifest
    ) : UpdateCheckResult()

    data class NoReleaseYet(
        val currentVersion: String,
        val currentCode: Int
    ) : UpdateCheckResult()

    data class Error(val message: String) : UpdateCheckResult()
}

object UpdateManager {
    const val GITHUB_OWNER = "DaggerKnife"
    const val GITHUB_REPO = "Seguimiento_TC_Cloud_Joshua"
    const val VERSION_MANIFEST_URL =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest/download/version.json"
    const val RELEASES_PAGE_URL =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 25_000
    private const val DOWNLOAD_READ_TIMEOUT_MS = 90_000
    private const val MAX_REDIRECTS = 6

    /**
     * Compara dos versiones semver (ej. "v1.2.0" vs "1.1.9").
     * Retorna >0 si a > b, <0 si a < b, 0 si son iguales.
     */
    fun compareSemver(a: String, b: String): Int {
        val partsA = normalizeVersionParts(a)
        val partsB = normalizeVersionParts(b)
        val len = max(partsA.size, partsB.size)
        for (i in 0 until len) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    private fun normalizeVersionParts(raw: String): List<Int> {
        val clean = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        if (clean.isBlank()) return listOf(0)
        return clean.split(".").map { it.trim().toIntOrNull() ?: 0 }
    }

    fun isNewerRelease(currentVersion: String, currentCode: Int, manifest: ReleaseManifest): Boolean {
        if (manifest.versionCode > currentCode) return true
        return compareSemver(manifest.version, currentVersion) > 0
    }

    /**
     * Parsea version.json (objeto JSON plano) sin depender de stubs Android en unit tests.
     */
    fun parseManifest(jsonText: String): ReleaseManifest {
        val map = parseFlatJsonObject(jsonText)
        val version = (map["version"] ?: "").trim()
        val versionCode = (map["versionCode"] ?: "0").trim().toIntOrNull() ?: 0
        val apkUrl = (map["apkUrl"] ?: "").trim()
        val apkSha256 = (map["apkSha256"] ?: "").trim().lowercase()
        val notes = (map["notes"] ?: "Nueva versión disponible de Seguimiento TC.").trim()
        val mandatory = (map["mandatory"] ?: "false").trim().equals("true", ignoreCase = true)
        val releasedAt = (map["releasedAt"] ?: "").trim()

        if (version.isBlank() || apkUrl.isBlank()) {
            throw IllegalArgumentException("Manifiesto version.json incompleto")
        }
        return ReleaseManifest(
            version = version,
            versionCode = versionCode,
            apkUrl = apkUrl,
            apkSha256 = apkSha256,
            notes = notes,
            mandatory = mandatory,
            releasedAt = releasedAt
        )
    }

    internal fun parseFlatJsonObject(raw: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        val s = raw.trim()
        var i = 0
        val n = s.length

        fun skipWs() {
            while (i < n && s[i].isWhitespace()) i++
        }

        fun readString(): String {
            if (i >= n || s[i] != '"') return ""
            i++ // skip opening quote
            val sb = StringBuilder()
            while (i < n) {
                val c = s[i++]
                if (c == '\\' && i < n) {
                    when (val esc = s[i++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (i + 4 <= n) {
                                val hex = s.substring(i, i + 4)
                                hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                                i += 4
                            }
                        }
                        else -> sb.append(esc)
                    }
                } else if (c == '"') {
                    break
                } else {
                    sb.append(c)
                }
            }
            return sb.toString()
        }

        fun readPrimitive(): String {
            val start = i
            while (i < n && s[i] != ',' && s[i] != '}' && !s[i].isWhitespace()) i++
            return s.substring(start, i)
        }

        skipWs()
        if (i < n && s[i] == '{') i++
        while (i < n) {
            skipWs()
            if (i >= n || s[i] == '}') break
            if (s[i] == ',') {
                i++
                continue
            }
            if (s[i] != '"') break
            val key = readString()
            skipWs()
            if (i < n && s[i] == ':') i++
            skipWs()
            val value = if (i < n && s[i] == '"') readString() else readPrimitive()
            out[key] = value
        }
        return out
    }

    fun checkForUpdate(currentVersion: String, currentCode: Int): UpdateCheckResult {
        return try {
            val conn = openGetFollowingRedirects(VERSION_MANIFEST_URL, READ_TIMEOUT_MS)
            try {
                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    return UpdateCheckResult.NoReleaseYet(currentVersion, currentCode)
                }
                if (code !in 200..299) {
                    return UpdateCheckResult.Error("GitHub respondió HTTP $code")
                }
                val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use {
                    it.readText()
                }
                val manifest = parseManifest(body)
                if (isNewerRelease(currentVersion, currentCode, manifest)) {
                    UpdateCheckResult.UpdateAvailable(currentVersion, currentCode, manifest)
                } else {
                    UpdateCheckResult.UpToDate(currentVersion, currentCode, manifest.version)
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "No se pudo consultar actualizaciones")
        }
    }

    fun downloadAndVerifyApk(
        context: Context,
        manifest: ReleaseManifest,
        onProgress: (Int) -> Unit
    ): File {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Limpiar APKs antiguos de caché antes de descargar
        updatesDir.listFiles()?.forEach { old ->
            if (old.isFile && old.name.endsWith(".apk")) {
                old.delete()
            }
        }

        val safeVer = manifest.version.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val destFile = File(updatesDir, "SeguimientoTC-$safeVer.apk")

        val conn = openGetFollowingRedirects(manifest.apkUrl, DOWNLOAD_READ_TIMEOUT_MS)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Error al descargar APK (HTTP $code)")
            }
            val totalBytes = conn.contentLengthLong
            var downloaded = 0L
            var lastReportedPct = -1

            conn.inputStream.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                onProgress(pct)
                            }
                        } else if (lastReportedPct != -1) {
                            lastReportedPct = -1
                            onProgress(-1)
                        }
                    }
                    output.flush()
                }
            }
        } finally {
            conn.disconnect()
        }

        if (manifest.apkSha256.isNotBlank()) {
            val actualHash = sha256File(destFile)
            if (!actualHash.equals(manifest.apkSha256, ignoreCase = true)) {
                destFile.delete()
                throw SecurityException("Validación SHA-256 falló. Descarga descartada por seguridad.")
            }
        }
        onProgress(100)
        return destFile
    }

    fun sha256File(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = fis.read(buf)
                if (read == -1) break
                md.update(buf, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun launchApkInstaller(context: Context, apkFile: File) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openInBrowser(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun openGetFollowingRedirects(startUrl: String, readTimeoutMs: Int): HttpURLConnection {
        var currentUrl = startUrl
        for (hop in 0..MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = readTimeoutMs
                setRequestProperty("Accept", "*/*")
                setRequestProperty("User-Agent", "SeguimientoTC-Android")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) {
                    throw IllegalStateException("Redirección sin cabecera Location")
                }
                currentUrl = URL(URL(currentUrl), loc).toString()
                continue
            }
            return conn
        }
        throw IllegalStateException("Demasiadas redirecciones al consultar GitHub")
    }
}
