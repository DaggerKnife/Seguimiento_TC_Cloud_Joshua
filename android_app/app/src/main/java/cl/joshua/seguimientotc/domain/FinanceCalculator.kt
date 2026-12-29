package cl.joshua.seguimientotc.domain

import cl.joshua.seguimientotc.data.BreakdownItem
import cl.joshua.seguimientotc.data.CalendarCell
import cl.joshua.seguimientotc.data.Compra
import cl.joshua.seguimientotc.data.Cuota
import cl.joshua.seguimientotc.data.DiccionarioItem
import cl.joshua.seguimientotc.data.GlobalFilter
import cl.joshua.seguimientotc.data.InstallmentPreview
import cl.joshua.seguimientotc.data.KpiSummary
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToLong

object FinanceCalculator {

    private val MONTH_NAMES_ES = arrayOf(
        "Ene", "Feb", "Mar", "Abr", "May", "Jun",
        "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
    )

    fun normalizeId(raw: String?): String {
        if (raw == null) return ""
        return raw.trim().replace(Regex("\\.0$"), "").trim()
    }

    /**
     * Port exacto de parseMonto en Index2.html / Code.gs
     */
    fun parseMonto(raw: Any?): Double {
        if (raw == null) return 0.0
        if (raw is Number) return raw.toDouble()
        var str = raw.toString()
            .replace("$", "")
            .replace("€", "")
            .replace(Regex("\\s"), "")
        if (str.isEmpty()) return 0.0
        if (str.contains(".") && str.contains(",")) {
            str = str.replace(".", "").replace(",", ".")
        } else if (str.contains(",")) {
            str = str.replace(",", ".")
        }
        return str.toDoubleOrNull() ?: 0.0
    }

    /**
     * Port exacto de getFilteredCuotas en Index2.html
     */
    fun filterCuotas(
        cuotas: List<Cuota>,
        compras: List<Compra>,
        filter: GlobalFilter
    ): List<Cuota> {
        val hasCompraDateRange = filter.fechaCompraDesde.isNotBlank() || filter.fechaCompraHasta.isNotBlank()
        val compraDateMap: Map<String, String> = if (hasCompraDateRange) {
            compras.associate { normalizeId(it.idCompra) to it.fecha.take(10) }
        } else {
            emptyMap()
        }

        val qLower = filter.query.trim().lowercase(Locale.ROOT)
        val fCompraStart = filter.fechaCompraDesde.trim()
        val fCompraEnd = filter.fechaCompraHasta.trim().ifBlank { fCompraStart }
        val fVencStart = filter.fechaVencDesde.trim()
        val fVencEnd = filter.fechaVencHasta.trim().ifBlank { fVencStart }

        return cuotas.filter { c ->
            if (hasCompraDateRange) {
                val fc = compraDateMap[normalizeId(c.idCompra)].orEmpty()
                if (fc.isEmpty()) return@filter false
                if (fCompraStart.isNotBlank() && fc < fCompraStart) return@filter false
                if (fCompraEnd.isNotBlank() && fc > fCompraEnd) return@filter false
            }

            val v = c.fechaVencimiento.take(10)
            if (fVencStart.isNotBlank() || fVencEnd.isNotBlank()) {
                if (v.isEmpty()) return@filter false
                if (fVencStart.isNotBlank() && v < fVencStart) return@filter false
                if (fVencEnd.isNotBlank() && v > fVencEnd) return@filter false
            }

            val y = v.take(4)
            val m = v.take(7)

            if (filter.anios.isNotEmpty() && y !in filter.anios) return@filter false
            if (filter.periodos.isNotEmpty() && m !in filter.periodos) return@filter false
            if (filter.estados.isNotEmpty() && c.estado.uppercase(Locale.ROOT) !in filter.estados) return@filter false
            if (filter.bancos.isNotEmpty() && c.banco !in filter.bancos) return@filter false
            if (filter.personas.isNotEmpty() && c.comprador !in filter.personas) return@filter false
            if (filter.categorias.isNotEmpty() && c.categoria !in filter.categorias) return@filter false
            if (filter.subCategorias.isNotEmpty() && c.subCategoria !in filter.subCategorias) return@filter false

            if (qLower.isNotEmpty()) {
                val matches = c.nombreTransaccion.lowercase(Locale.ROOT).contains(qLower) ||
                    c.banco.lowercase(Locale.ROOT).contains(qLower) ||
                    c.comprador.lowercase(Locale.ROOT).contains(qLower) ||
                    c.categoria.lowercase(Locale.ROOT).contains(qLower)
                if (!matches) return@filter false
            }

            true
        }
    }

    /**
     * Port exacto de getFilteredCompras() en Index2.html (líneas 877-893):
     * Mantiene únicamente compras cuyas cuotas están activas bajo los filtros globales.
     */
    fun filterCompras(
        compras: List<Compra>,
        filteredCuotas: List<Cuota>,
        filter: GlobalFilter
    ): List<Compra> {
        val activeIds = filteredCuotas.map { normalizeId(it.idCompra) }.toSet()
        val qLower = filter.query.trim().lowercase(Locale.ROOT)
        return compras.filter { c ->
            if (normalizeId(c.idCompra) !in activeIds) return@filter false
            if (filter.bancos.isNotEmpty() && c.banco !in filter.bancos) return@filter false
            if (filter.personas.isNotEmpty() && c.comprador !in filter.personas) return@filter false
            if (qLower.isNotEmpty()) {
                val matches = c.nombre.lowercase(Locale.ROOT).contains(qLower) ||
                    c.banco.lowercase(Locale.ROOT).contains(qLower) ||
                    c.comprador.lowercase(Locale.ROOT).contains(qLower) ||
                    c.categoria.lowercase(Locale.ROOT).contains(qLower)
                if (!matches) return@filter false
            }
            true
        }
    }

    /**
     * Períodos (YYYY-MM) disponibles para los años seleccionados (filtros cruzados).
     * Si hay exactamente 1 año seleccionado, ordena cronológicamente Ene -> Dic.
     */
    fun availablePeriodsForYears(
        cuotas: List<Cuota>,
        selectedYears: Set<String>
    ): List<String> {
        val raw = cuotas
            .map { it.fechaVencimiento.take(7) }
            .filter { ym ->
                ym.length == 7 && (selectedYears.isEmpty() || ym.take(4) in selectedYears)
            }
            .distinct()
        return if (selectedYears.size == 1) raw.sorted() else raw.sortedDescending()
    }

    data class CrossFilterOptions(
        val anios: List<String>,
        val periodos: List<String>,
        val estados: List<String>,
        val bancos: List<String>,
        val personas: List<String>,
        val categorias: List<String>,
        val subCategorias: List<String>
    )

    /**
     * Port exacto de updateDependentDropdowns() en Index2.html (líneas 767-821):
     * Cruza Año -> Mes -> (Estado, Banco, Persona, Categoría, Subcategoría).
     */
    fun computeCrossFilterOptions(
        cuotas: List<Cuota>,
        selectedYears: Set<String>,
        selectedPeriods: Set<String>
    ): CrossFilterOptions {
        val anios = cuotas
            .map { it.fechaVencimiento.take(4) }
            .filter { it.length == 4 }
            .distinct()
            .sortedDescending()

        val periodos = availablePeriodsForYears(cuotas, selectedYears)
        val validPeriods = selectedPeriods.filter { it in periodos }.toSet()

        val sliced = cuotas.filter { c ->
            val v = c.fechaVencimiento.take(10)
            val y = v.take(4)
            val m = v.take(7)
            if (selectedYears.isNotEmpty() && y !in selectedYears) return@filter false
            if (validPeriods.isNotEmpty() && m !in validPeriods) return@filter false
            true
        }

        return CrossFilterOptions(
            anios = anios,
            periodos = periodos,
            estados = sliced.map { it.estado.trim().uppercase(Locale.ROOT) }.filter { it.isNotBlank() }.distinct().sorted(),
            bancos = sliced.map { it.banco }.filter { it.isNotBlank() }.distinct().sorted(),
            personas = sliced.map { it.comprador }.filter { it.isNotBlank() }.distinct().sorted(),
            categorias = sliced.map { it.categoria }.filter { it.isNotBlank() }.distinct().sorted(),
            subCategorias = sliced.map { it.subCategoria }.filter { it.isNotBlank() }.distinct().sorted()
        )
    }

    /**
     * Poda selecciones dependientes que ya no pertenecen al universo de Año/Período actual.
     */
    fun pruneFilterSelections(
        cuotas: List<Cuota>,
        filter: GlobalFilter
    ): GlobalFilter {
        val opts = computeCrossFilterOptions(cuotas, filter.anios, filter.periodos)
        return filter.copy(
            periodos = filter.periodos.filter { it in opts.periodos }.toSet(),
            bancos = filter.bancos.filter { it in opts.bancos }.toSet(),
            personas = filter.personas.filter { it in opts.personas }.toSet(),
            categorias = filter.categorias.filter { it in opts.categorias }.toSet(),
            subCategorias = filter.subCategorias.filter { it in opts.subCategorias }.toSet()
        )
    }

    /**
     * Port exacto de KPIs en Index2.html (líneas 953-967) y notas.md:
     * - CANCELADO y ANULADO nunca se suman en Total Período ni en conteo de Transacciones.
     * - Pagado = PAGADO + ABONADO.
     */
    fun computeKpis(cuotas: List<Cuota>): KpiSummary {
        var total = 0.0
        var pagado = 0.0
        var pendiente = 0.0
        var atrasado = 0.0
        var futuras = 0.0
        var trans = 0

        for (c in cuotas) {
            val state = c.estado.trim().uppercase(Locale.ROOT)
            val m = c.monto
            if (state != "CANCELADO" && state != "ANULADO") {
                total += m
                trans++
            }
            when (state) {
                "PAGADO", "ABONADO" -> pagado += m
                "ATRASADO" -> atrasado += m
                "FUTURA" -> futuras += m
                "PENDIENTE" -> pendiente += m
            }
        }
        return KpiSummary(
            totalPeriodo = total,
            pagado = pagado,
            pendiente = pendiente,
            atrasado = atrasado,
            futuras = futuras,
            transacciones = trans
        )
    }

    /**
     * Port exacto de initData() / clearFilters() en Index2.html:
     * Filtra por defecto el año en curso (o el año más reciente con datos si no existe)
     * y excluye los estados ANULADO y CANCELADO.
     */
    fun buildDefaultFilter(
        cuotas: List<Cuota>,
        diccionarios: List<DiccionarioItem>,
        currentYear: String = LocalDate.now().year.toString()
    ): GlobalFilter {
        val availableYears = cuotas
            .map { it.fechaVencimiento.take(4) }
            .filter { it.length == 4 }
            .distinct()
            .sortedDescending()

        val selectedYear = when {
            availableYears.isEmpty() -> emptySet()
            currentYear in availableYears -> setOf(currentYear)
            else -> setOf(availableYears.first())
        }

        val dictStates = diccionarios
            .filter { it.tipo.equals("Estado", ignoreCase = true) && it.habilitado.equals("Si", ignoreCase = true) }
            .map { it.valor.trim().uppercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
            .distinct()

        val sourceStates = if (dictStates.isNotEmpty()) {
            dictStates
        } else {
            cuotas.map { it.estado.trim().uppercase(Locale.ROOT) }
                .filter { it.isNotBlank() }
                .distinct()
        }

        val activeStates = sourceStates
            .filterNot { it == "ANULADO" || it == "CANCELADO" }
            .toSet()

        return GlobalFilter(
            anios = selectedYear,
            estados = activeStates
        )
    }

    fun breakdownBy(
        cuotas: List<Cuota>,
        excludeCancelled: Boolean = true,
        selector: (Cuota) -> String
    ): List<BreakdownItem> {
        val map = LinkedHashMap<String, Double>()
        for (c in cuotas) {
            if (excludeCancelled && isLockedStatus(c.estado)) continue
            val key = selector(c).ifBlank { "Sin asignar" }
            map[key] = (map[key] ?: 0.0) + c.monto
        }
        val grandTotal = map.values.sum()
        if (grandTotal <= 0.0) return emptyList()
        return map.entries
            .sortedByDescending { it.value }
            .map { (k, v) ->
                BreakdownItem(
                    label = k,
                    amount = v,
                    percentage = ((v / grandTotal) * 100.0).toFloat()
                )
            }
    }

    /**
     * Calendario Mensual por Persona (últimos 12 meses con datos en el filtro),
     * fiel a renderCalendario() en Index2.html.
     */
    fun buildCalendarByPersona(
        cuotas: List<Cuota>,
        maxMonths: Int = 12
    ): Pair<List<String>, Map<String, Map<String, CalendarCell>>> {
        val months = cuotas
            .map { it.fechaVencimiento.take(7) }
            .filter { it.length == 7 }
            .distinct()
            .sortedDescending()
            .take(maxMonths)
            .sorted()

        val result = linkedMapOf<String, MutableMap<String, CalendarCell>>()
        for (c in cuotas) {
            val state = c.estado.trim().uppercase(Locale.ROOT)
            if (state == "CANCELADO" || state == "ANULADO") continue
            val month = c.fechaVencimiento.take(7)
            if (month !in months) continue
            val persona = c.comprador.ifBlank { "Sin Persona" }
            val pMonths = result.getOrPut(persona) { linkedMapOf() }
            val prev = pMonths[month] ?: CalendarCell()
            val updated = when (state) {
                "PAGADO", "ABONADO" -> prev.copy(total = prev.total + c.monto, paid = prev.paid + c.monto)
                "ATRASADO" -> prev.copy(total = prev.total + c.monto, late = prev.late + c.monto)
                else -> prev.copy(total = prev.total + c.monto, pending = prev.pending + c.monto)
            }
            pMonths[month] = updated
        }
        val sortedPersonas = result.toSortedMap(String.CASE_INSENSITIVE_ORDER)
        return months to sortedPersonas
    }

    /**
     * Previsualizador en vivo de cuotas antes de guardar.
     */
    fun previewInstallments(
        fechaIso: String,
        montoTotal: Double,
        cuotas: Int,
        mesesGracia: Int
    ): List<InstallmentPreview> {
        if (cuotas < 1 || montoTotal <= 0.0) return emptyList()
        val base = try {
            LocalDate.parse(fechaIso.take(10))
        } catch (_: Exception) {
            return emptyList()
        }
        val cuotaMonto = montoTotal / cuotas.toDouble()
        val origDay = base.dayOfMonth
        return (1..cuotas).map { i ->
            val targetYm = YearMonth.from(base).plusMonths((mesesGracia + i - 1).toLong())
            val day = min(origDay, targetYm.lengthOfMonth())
            val due = targetYm.atDay(day).toString()
            InstallmentPreview(numeroCuota = i, fechaVencimiento = due, monto = cuotaMonto)
        }
    }

    fun validateSplitTotal(total: Double, parts: List<Double>): Boolean {
        if (total <= 0.0 || parts.size < 2) return false
        if (parts.any { it <= 0.0 }) return false
        return abs(parts.sum() - total) <= 1.0
    }

    fun resolveDictionaryId(
        diccionarios: List<DiccionarioItem>,
        tipo: String,
        valorOrId: String
    ): String {
        if (valorOrId.isBlank()) return ""
        val byId = diccionarios.firstOrNull { it.id.equals(valorOrId, ignoreCase = true) }
        if (byId != null) return byId.id
        val byTipoAndVal = diccionarios.firstOrNull {
            it.tipo.equals(tipo, ignoreCase = true) && it.valor.equals(valorOrId, ignoreCase = true)
        }
        return byTipoAndVal?.id ?: valorOrId
    }

    fun isLockedStatus(estado: String): Boolean {
        val u = estado.trim().uppercase(Locale.ROOT)
        return u == "CANCELADO" || u == "ANULADO"
    }

    fun formatClp(amount: Double): String {
        val nf = NumberFormat.getNumberInstance(Locale("es", "CL"))
        nf.maximumFractionDigits = 0
        return "$${nf.format(amount.roundToLong())}"
    }

    fun formatClpDisplay(amount: Double, hideAmounts: Boolean): String {
        return if (hideAmounts) "$ ••••••" else formatClp(amount)
    }

    fun formatMonthLabel(yyyyMm: String): String {
        if (yyyyMm.length < 7) return yyyyMm
        val parts = yyyyMm.split("-")
        if (parts.size < 2) return yyyyMm
        val mIdx = (parts[1].toIntOrNull() ?: return yyyyMm) - 1
        if (mIdx !in 0..11) return yyyyMm
        return "${MONTH_NAMES_ES[mIdx]} ${parts[0]}"
    }
}
