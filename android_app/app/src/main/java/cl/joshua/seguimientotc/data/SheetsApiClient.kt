package cl.joshua.seguimientotc.data

import cl.joshua.seguimientotc.domain.FinanceCalculator
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class SheetsApiException(
    message: String,
    val code: String = ""
) : Exception(message) {
    val isSessionInvalid: Boolean
        get() = code.equals("SESSION_INVALID", ignoreCase = true)
}

/**
 * Cliente HTTP nativo para Google Apps Script Web App (Api.gs v2.0).
 * Maneja correctamente el protocolo oficial de Apps Script:
 * POST inicial -> 302 Redirect -> GET a script.googleusercontent.com/macros/echo.
 */
object SheetsApiClient {

    private const val CONNECT_TIMEOUT_MS = 20_000
    private const val READ_TIMEOUT_MS = 50_000

    fun ping(url: String, token: String): ApiMeta {
        val resp = postAction(url, token, "", "ping", JSONObject())
        val data = resp.optJSONObject("data")
            ?: throw SheetsApiException("Respuesta de ping sin metadatos.")
        return parseMeta(data)
    }

    fun login(url: String, token: String, rut: String, password: String): LoginResult {
        val payload = JSONObject().apply {
            put("rut", rut.trim())
            put("password", password)
        }
        val resp = postAction(url, token, "", "login", payload)
        val data = resp.optJSONObject("data")
            ?: throw SheetsApiException("Respuesta de login incompleta.")
        val sessionToken = data.optString("sessionToken", "").trim()
        val userObj = data.optJSONObject("user")
            ?: throw SheetsApiException("No se recibió el perfil del usuario.")
        if (sessionToken.isBlank()) {
            throw SheetsApiException("El servidor no devolvió un token de sesión. Verifica que actualizaste Api.gs a v2.0.")
        }
        val meta = data.optJSONObject("meta")?.let { parseMeta(it) }
        return LoginResult(
            sessionToken = sessionToken,
            user = parseUserProfile(userObj),
            meta = meta
        )
    }

    fun fetchAppData(url: String, token: String, sessionToken: String): AppSnapshot {
        val resp = postAction(url, token, sessionToken, "getAppData", JSONObject())
        val data = resp.optJSONObject("data")
            ?: throw SheetsApiException("La API no devolvió datos.")

        val compras = parseCompras(data.optJSONArray("compras"))
        val cuotas = parseCuotas(data.optJSONArray("cuotas"))
        val dicts = parseDiccionarios(data.optJSONArray("diccionarios"))
        val meta = data.optJSONObject("meta")?.let { parseMeta(it) }
        val user = data.optJSONObject("user")?.let { parseUserProfile(it) }

        return AppSnapshot(
            compras = compras,
            cuotas = cuotas,
            diccionarios = dicts,
            meta = meta,
            user = user,
            lastSyncMillis = System.currentTimeMillis()
        )
    }

    fun fetchUsuarios(url: String, token: String, sessionToken: String): List<ManagedUser> {
        val resp = postAction(url, token, sessionToken, "getUsuarios", JSONObject())
        val data = resp.optJSONObject("data")
        return parseManagedUsers(data?.optJSONArray("usuarios"))
    }

    fun upsertUsuario(
        url: String,
        token: String,
        sessionToken: String,
        req: UpsertUserPayload
    ): List<ManagedUser> {
        val personasArr = JSONArray()
        req.personasPermitidas.forEach { personasArr.put(it) }
        val payload = JSONObject().apply {
            put("originalRut", req.originalRut)
            put("rut", req.rut)
            put("nombre", req.nombre)
            put("password", req.password)
            put("rol", req.rol)
            put("personasPermitidas", personasArr)
            put("habilitado", req.habilitado)
            put("notas", req.notas)
        }
        val resp = postAction(url, token, sessionToken, "upsertUsuario", payload)
        val data = resp.optJSONObject("data")
        return parseManagedUsers(data?.optJSONArray("usuarios"))
    }

    fun deleteUsuario(
        url: String,
        token: String,
        sessionToken: String,
        rut: String
    ): List<ManagedUser> {
        val payload = JSONObject().put("rut", rut)
        val resp = postAction(url, token, sessionToken, "deleteUsuario", payload)
        val data = resp.optJSONObject("data")
        return parseManagedUsers(data?.optJSONArray("usuarios"))
    }

    fun changeOwnPassword(
        url: String,
        token: String,
        sessionToken: String,
        currentPassword: String,
        newPassword: String
    ): String {
        val payload = JSONObject().apply {
            put("currentPassword", currentPassword)
            put("newPassword", newPassword)
        }
        val resp = postAction(url, token, sessionToken, "changeOwnPassword", payload)
        return resp.optString("message", "Contraseña actualizada correctamente.")
    }

    fun registrarCompra(url: String, token: String, sessionToken: String, req: CreateCompraPayload): String {
        val payload = JSONObject().apply {
            put("nombre", req.nombre)
            put("monto", req.monto)
            put("cuotas", req.cuotas)
            put("gracia", req.gracia)
            put("banco", req.bancoId)
            put("comprador", req.compradorId)
            put("categoria", req.categoriaId)
            put("subcategoria", req.subcategoriaId)
            put("fecha", req.fecha)
            put("ubicacion", req.ubicacion)
            put("tipo", req.tipo)
        }
        val resp = postAction(url, token, sessionToken, "registrarCompra", payload)
        return resp.optString("message", "Compra guardada")
    }

    fun registrarCompraMultiple(
        url: String,
        token: String,
        sessionToken: String,
        items: List<CreateCompraPayload>
    ): String {
        val arr = JSONArray()
        for (req in items) {
            arr.put(
                JSONObject().apply {
                    put("nombre", req.nombre)
                    put("monto", req.monto)
                    put("cuotas", 1)
                    put("gracia", req.gracia)
                    put("banco", req.bancoId)
                    put("comprador", req.compradorId)
                    put("categoria", req.categoriaId)
                    put("subcategoria", req.subcategoriaId)
                    put("fecha", req.fecha)
                    put("ubicacion", req.ubicacion)
                    put("tipo", req.tipo)
                }
            )
        }
        val payload = JSONObject().put("compras", arr)
        val resp = postAction(url, token, sessionToken, "registrarCompraMultiple", payload)
        return resp.optString("message", "Compras divididas guardadas")
    }

    fun updateCuotaStatus(
        url: String,
        token: String,
        sessionToken: String,
        cuotaId: String,
        newStatus: String
    ): String {
        val payload = JSONObject().apply {
            put("cuotaId", cuotaId)
            put("newStatus", newStatus)
        }
        val resp = postAction(url, token, sessionToken, "updateCuotaStatus", payload)
        return resp.optString("message", "Estado actualizado")
    }

    fun updateCuota(
        url: String,
        token: String,
        sessionToken: String,
        cuotaId: String,
        req: UpdateCuotaPayload
    ): String {
        val datos = JSONObject().apply {
            put("fechaVencimiento", req.fechaVencimiento)
            put("monto", req.monto)
            put("estado", req.estado)
        }
        val payload = JSONObject().apply {
            put("cuotaId", cuotaId)
            put("datos", datos)
        }
        val resp = postAction(url, token, sessionToken, "updateCuota", payload)
        return resp.optString("message", "Cuota actualizada")
    }

    fun deleteCuota(url: String, token: String, sessionToken: String, cuotaId: String): String {
        val payload = JSONObject().put("cuotaId", cuotaId)
        val resp = postAction(url, token, sessionToken, "deleteCuota", payload)
        return resp.optString("message", "Cuota eliminada")
    }

    fun updateCompra(
        url: String,
        token: String,
        sessionToken: String,
        compraId: String,
        req: UpdateCompraPayload
    ): String {
        val datos = JSONObject().apply {
            put("nombre", req.nombre)
            put("fecha", req.fecha)
            put("monto", req.monto)
            put("gracia", req.gracia)
            put("banco", req.bancoId)
            put("comprador", req.compradorId)
            put("categoria", req.categoriaId)
            put("subcategoria", req.subcategoriaId)
        }
        val payload = JSONObject().apply {
            put("compraId", compraId)
            put("datos", datos)
        }
        val resp = postAction(url, token, sessionToken, "updateCompra", payload)
        return resp.optString("message", "Compra actualizada")
    }

    fun deleteCompra(url: String, token: String, sessionToken: String, compraId: String): String {
        val payload = JSONObject().put("compraId", compraId)
        val resp = postAction(url, token, sessionToken, "deleteCompra", payload)
        return resp.optString("message", "Compra y cuotas eliminadas")
    }

    fun updateDiccionario(
        url: String,
        token: String,
        sessionToken: String,
        id: String,
        tipo: String,
        valor: String,
        habilitado: String,
        icono: String
    ): List<DiccionarioItem> {
        val payload = JSONObject().apply {
            put("id", id)
            put("tipo", tipo)
            put("valor", valor)
            put("habilitado", habilitado)
            put("icono", icono)
        }
        val resp = postAction(url, token, sessionToken, "updateDiccionario", payload)
        val data = resp.optJSONObject("data")
        return parseDiccionarios(data?.optJSONArray("diccionarios"))
    }

    fun importarComprasMasivas(
        url: String,
        token: String,
        sessionToken: String
    ): BulkImportResult {
        val resp = postAction(url, token, sessionToken, "importarComprasMasivas", JSONObject())
        val data = resp.optJSONObject("data")
        return BulkImportResult(
            status = data?.optString("status", "ok") ?: "ok",
            procesados = data?.optInt("procesados", 0) ?: 0,
            message = resp.optString("message", "Importación masiva finalizada.")
        )
    }

    private fun postAction(
        rawUrl: String,
        token: String,
        sessionToken: String,
        action: String,
        payload: JSONObject
    ): JSONObject {
        val cleanUrl = rawUrl.trim()
        val cleanToken = token.trim()
        if (!cleanUrl.startsWith("https://")) {
            throw SheetsApiException("La URL debe comenzar con https:// (URL /exec de Apps Script).")
        }
        if (cleanToken.isEmpty()) {
            throw SheetsApiException("Debes configurar tu API_TOKEN primero.")
        }

        val body = JSONObject().apply {
            put("token", cleanToken)
            if (sessionToken.isNotBlank()) put("sessionToken", sessionToken.trim())
            put("action", action)
            put("payload", payload)
        }.toString()

        val rawResponse = executePostFollowingAppsScriptRedirects(cleanUrl, body)
        val trimmed = rawResponse.trim()
        if (trimmed.startsWith("<")) {
            throw SheetsApiException(
                "Google devolvió una página HTML en lugar de JSON. Verifica que la implementación Web App esté publicada con acceso 'Cualquier persona' y que hayas pegado la URL terminada en /exec."
            )
        }
        val json = try {
            JSONObject(trimmed)
        } catch (e: Exception) {
            throw SheetsApiException("Respuesta JSON inválida del servidor: ${e.message}")
        }
        if (!json.optBoolean("ok", false)) {
            throw SheetsApiException(
                message = json.optString("error", "Error desconocido del servidor."),
                code = json.optString("code", "")
            )
        }
        return json
    }

    private fun executePostFollowingAppsScriptRedirects(targetUrl: String, jsonBody: String): String {
        var conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            instanceFollowRedirects = false
            doOutput = true
            doInput = true
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
        }

        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(jsonBody)
                writer.flush()
            }

            var status = conn.responseCode
            var hops = 0
            while (status in listOf(301, 302, 303, 307, 308) && hops < 6) {
                val location = conn.getHeaderField("Location")
                    ?: throw SheetsApiException("Redirección HTTP $status sin encabezado Location.")
                conn.disconnect()
                conn = (URL(location).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    doInput = true
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Accept", "application/json")
                }
                status = conn.responseCode
                hops++
            }

            val stream = if (status in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            if (status !in 200..299) {
                throw SheetsApiException("Error HTTP $status al contactar Apps Script.")
            }
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun parseMeta(obj: JSONObject): ApiMeta = ApiMeta(
        apiVersion = obj.optString("apiVersion", ""),
        env = obj.optString("env", ""),
        readOnly = obj.optBoolean("readOnly", true),
        sheetName = obj.optString("sheetName", ""),
        sheetIdSuffix = obj.optString("sheetIdSuffix", ""),
        serverTime = obj.optString("serverTime", ""),
        totalCompras = obj.optInt("totalCompras", 0),
        totalCuotas = obj.optInt("totalCuotas", 0),
        totalDiccionarios = obj.optInt("totalDiccionarios", 0),
        totalUsuarios = obj.optInt("totalUsuarios", 0)
    )

    private fun parseStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val out = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "").trim()
            if (s.isNotEmpty()) out.add(s)
        }
        return out
    }

    private fun parseUserProfile(obj: JSONObject): UserProfile = UserProfile(
        rut = obj.optString("rut", ""),
        nombre = obj.optString("nombre", ""),
        rol = obj.optString("rol", "CONSULTA"),
        personasPermitidas = parseStringList(obj.optJSONArray("personasPermitidas")),
        habilitado = obj.optBoolean("habilitado", true),
        notas = obj.optString("notas", "")
    )

    private fun parseManagedUsers(arr: JSONArray?): List<ManagedUser> {
        if (arr == null) return emptyList()
        val out = ArrayList<ManagedUser>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val rut = o.optString("rut", "").trim()
            if (rut.isEmpty()) continue
            out.add(
                ManagedUser(
                    rut = rut,
                    nombre = o.optString("nombre", rut),
                    rol = o.optString("rol", "CONSULTA"),
                    personasPermitidas = parseStringList(o.optJSONArray("personasPermitidas")),
                    habilitado = o.optString("habilitado", "Si"),
                    notas = o.optString("notas", ""),
                    hasPassword = o.optBoolean("hasPassword", true)
                )
            )
        }
        return out
    }

    private fun parseCompras(arr: JSONArray?): List<Compra> {
        if (arr == null) return emptyList()
        val list = ArrayList<Compra>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = FinanceCalculator.normalizeId(o.optString("ID Compra", ""))
            if (id.isEmpty()) continue
            list.add(
                Compra(
                    idCompra = id,
                    fecha = o.optString("Fecha", "").take(10),
                    ubicacion = o.optString("Ubicacion", ""),
                    nombre = o.optString("Nombre", ""),
                    montoTotal = FinanceCalculator.parseMonto(o.opt("Monto Total")),
                    cuotasTotales = o.optInt("Cuotas Totales", 1).coerceAtLeast(1),
                    montoCuota = FinanceCalculator.parseMonto(o.opt("Monto Cuota")),
                    tipo = o.optString("Tipo", "Crédito"),
                    banco = o.optString("Banco", ""),
                    comprador = o.optString("Comprador", ""),
                    mesesGracia = o.optInt("Meses Gracia", 0),
                    categoria = o.optString("Categoria", ""),
                    fechaRegistro = o.optString("Fecha Registro", ""),
                    subCategoria = o.optString("Sub Categoria", "")
                )
            )
        }
        return list
    }

    private fun parseCuotas(arr: JSONArray?): List<Cuota> {
        if (arr == null) return emptyList()
        val list = ArrayList<Cuota>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val idCuota = FinanceCalculator.normalizeId(o.optString("ID Cuota", ""))
            if (idCuota.isEmpty()) continue
            list.add(
                Cuota(
                    idCuota = idCuota,
                    idCompra = FinanceCalculator.normalizeId(o.optString("ID Compra", "")),
                    numeroCuota = o.optInt("Numero Cuota", 1),
                    monto = FinanceCalculator.parseMonto(o.opt("Monto")),
                    fechaVencimiento = o.optString("Fecha Vencimiento", "").take(10),
                    estado = o.optString("Estado", "PENDIENTE").trim().uppercase(),
                    fechaPago = o.optString("Fecha Pago", "").take(10),
                    nombreTransaccion = o.optString("Nombre Transaccion", "Desconocida"),
                    comprador = o.optString("Comprador", "Sin asignar"),
                    banco = o.optString("Banco", "Sin asignar"),
                    categoria = o.optString("Categoria", "General"),
                    subCategoria = o.optString("Sub Categoria", ""),
                    cuotasTotales = o.optInt("Cuotas Totales", 1).coerceAtLeast(1)
                )
            )
        }
        return list
    }

    private fun parseDiccionarios(arr: JSONArray?): List<DiccionarioItem> {
        if (arr == null) return emptyList()
        val list = ArrayList<DiccionarioItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) continue
            list.add(
                DiccionarioItem(
                    id = id,
                    tipo = o.optString("tipo", ""),
                    valor = o.optString("valor", ""),
                    habilitado = o.optString("habilitado", "Si"),
                    icono = o.optString("icono", "")
                )
            )
        }
        return list
    }
}
