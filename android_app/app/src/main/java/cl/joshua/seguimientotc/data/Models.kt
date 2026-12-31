package cl.joshua.seguimientotc.data

data class DiccionarioItem(
    val id: String,
    val tipo: String,
    val valor: String,
    val habilitado: String = "Si",
    val icono: String = ""
)

data class Compra(
    val idCompra: String,
    val fecha: String,
    val ubicacion: String,
    val nombre: String,
    val montoTotal: Double,
    val cuotasTotales: Int,
    val montoCuota: Double,
    val tipo: String,
    val banco: String,
    val comprador: String,
    val mesesGracia: Int,
    val categoria: String,
    val fechaRegistro: String,
    val subCategoria: String
)

data class Cuota(
    val idCuota: String,
    val idCompra: String,
    val numeroCuota: Int,
    val monto: Double,
    val fechaVencimiento: String,
    val estado: String,
    val fechaPago: String,
    val nombreTransaccion: String,
    val comprador: String,
    val banco: String,
    val categoria: String,
    val subCategoria: String,
    val cuotasTotales: Int
)

data class ApiMeta(
    val apiVersion: String = "",
    val env: String = "",
    val readOnly: Boolean = true,
    val sheetName: String = "",
    val sheetIdSuffix: String = "",
    val serverTime: String = "",
    val totalCompras: Int = 0,
    val totalCuotas: Int = 0,
    val totalDiccionarios: Int = 0,
    val totalUsuarios: Int = 0
)

data class UserProfile(
    val rut: String,
    val nombre: String,
    val rol: String,
    val personasPermitidas: List<String> = emptyList(),
    val habilitado: Boolean = true,
    val notas: String = ""
) {
    val isAdmin: Boolean
        get() = rol.equals("ADMIN", ignoreCase = true)

    fun personasSummary(): String {
        if (isAdmin || personasPermitidas.any { it == "*" || it.equals("TODOS", ignoreCase = true) }) {
            return "Todas las personas"
        }
        return personasPermitidas.joinToString(", ").ifBlank { "Sin personas asignadas" }
    }
}

data class ManagedUser(
    val rut: String,
    val nombre: String,
    val rol: String,
    val personasPermitidas: List<String> = emptyList(),
    val habilitado: String = "Si",
    val notas: String = "",
    val hasPassword: Boolean = true
) {
    val isAdmin: Boolean
        get() = rol.equals("ADMIN", ignoreCase = true)
    val isEnabled: Boolean
        get() = habilitado.equals("Si", ignoreCase = true) || habilitado.equals("Sí", ignoreCase = true)
}

data class LoginResult(
    val sessionToken: String,
    val user: UserProfile,
    val meta: ApiMeta? = null
)

data class UpsertUserPayload(
    val originalRut: String = "",
    val rut: String,
    val nombre: String,
    val password: String,
    val rol: String,
    val personasPermitidas: List<String>,
    val habilitado: String,
    val notas: String
)

data class AppSnapshot(
    val compras: List<Compra> = emptyList(),
    val cuotas: List<Cuota> = emptyList(),
    val diccionarios: List<DiccionarioItem> = emptyList(),
    val meta: ApiMeta? = null,
    val user: UserProfile? = null,
    val lastSyncMillis: Long = 0L
)

data class GlobalFilter(
    val anios: Set<String> = emptySet(),
    val periodos: Set<String> = emptySet(),
    val estados: Set<String> = emptySet(),
    val bancos: Set<String> = emptySet(),
    val personas: Set<String> = emptySet(),
    val categorias: Set<String> = emptySet(),
    val subCategorias: Set<String> = emptySet(),
    val fechaCompraDesde: String = "",
    val fechaCompraHasta: String = "",
    val fechaVencDesde: String = "",
    val fechaVencHasta: String = "",
    val query: String = ""
) {
    fun activeCount(): Int {
        var count = 0
        if (anios.isNotEmpty()) count++
        if (periodos.isNotEmpty()) count++
        if (estados.isNotEmpty()) count++
        if (bancos.isNotEmpty()) count++
        if (personas.isNotEmpty()) count++
        if (categorias.isNotEmpty()) count++
        if (subCategorias.isNotEmpty()) count++
        if (fechaCompraDesde.isNotBlank() || fechaCompraHasta.isNotBlank()) count++
        if (fechaVencDesde.isNotBlank() || fechaVencHasta.isNotBlank()) count++
        if (query.isNotBlank()) count++
        return count
    }
}

data class KpiSummary(
    val totalPeriodo: Double = 0.0,
    val pagado: Double = 0.0,
    val pendiente: Double = 0.0,
    val atrasado: Double = 0.0,
    val futuras: Double = 0.0,
    val transacciones: Int = 0
)

data class BreakdownItem(
    val label: String,
    val amount: Double,
    val percentage: Float
)

data class InstallmentPreview(
    val numeroCuota: Int,
    val fechaVencimiento: String,
    val monto: Double
)

data class CalendarCell(
    val total: Double = 0.0,
    val paid: Double = 0.0,
    val pending: Double = 0.0,
    val late: Double = 0.0
)

data class CreateCompraPayload(
    val nombre: String,
    val monto: Double,
    val cuotas: Int,
    val gracia: Int,
    val bancoId: String,
    val compradorId: String,
    val categoriaId: String,
    val subcategoriaId: String,
    val fecha: String,
    val ubicacion: String = "App Android",
    val tipo: String = "Crédito"
)

data class UpdateCompraPayload(
    val nombre: String,
    val fecha: String,
    val monto: Double,
    val gracia: Int,
    val bancoId: String,
    val compradorId: String,
    val categoriaId: String,
    val subcategoriaId: String
)

data class UpdateCuotaPayload(
    val fechaVencimiento: String,
    val monto: Double,
    val estado: String
)

data class BulkImportResult(
    val status: String,
    val procesados: Int,
    val message: String
)
