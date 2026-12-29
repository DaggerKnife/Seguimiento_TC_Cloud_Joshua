package cl.joshua.seguimientotc

import cl.joshua.seguimientotc.data.Compra
import cl.joshua.seguimientotc.data.Cuota
import cl.joshua.seguimientotc.data.DiccionarioItem
import cl.joshua.seguimientotc.data.GlobalFilter
import cl.joshua.seguimientotc.data.UserProfile
import cl.joshua.seguimientotc.domain.FinanceCalculator
import cl.joshua.seguimientotc.util.ConnectionCodeHelper
import cl.joshua.seguimientotc.util.ReleaseManifest
import cl.joshua.seguimientotc.util.UpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceCalculatorTest {

    private fun sampleCuotas(): List<Cuota> = listOf(
        Cuota("q1", "c1", 1, 10000.0, "2026-12-10", "PAGADO", "2026-12-01", "Supermercado", "Joshua", "Falabella", "Hogar", "Mercado", 1),
        Cuota("q2", "c2", 1, 5000.0, "2026-12-12", "ABONADO", "2026-12-05", "Farmacia", "Joshua", "Ripley", "Salud", "", 1),
        Cuota("q3", "c3", 1, 20000.0, "2026-12-15", "PENDIENTE", "", "Ropa", "Camila", "Santander", "Personal", "", 3),
        Cuota("q4", "c4", 1, 8000.0, "2026-11-15", "ATRASADO", "", "Luz", "Joshua", "Banco Estado", "Hogar", "Cuentas", 1),
        Cuota("q5", "c3", 2, 20000.0, "2027-01-15", "FUTURA", "", "Ropa", "Camila", "Santander", "Personal", "", 3),
        Cuota("q6", "c5", 1, 99999.0, "2026-12-20", "CANCELADO", "", "Compra Anulada", "Joshua", "Falabella", "General", "", 1),
        Cuota("q7", "c6", 1, 55555.0, "2026-12-21", "ANULADO", "", "Cuota Anulada", "Joshua", "Falabella", "General", "", 1)
    )

    @Test
    fun computeKpis_excludesCanceladoAndAnuladoAndGroupsPagadoPlusAbonado() {
        val kpi = FinanceCalculator.computeKpis(sampleCuotas())
        assertEquals(63000.0, kpi.totalPeriodo, 0.01)
        assertEquals(15000.0, kpi.pagado, 0.01)
        assertEquals(20000.0, kpi.pendiente, 0.01)
        assertEquals(8000.0, kpi.atrasado, 0.01)
        assertEquals(20000.0, kpi.futuras, 0.01)
        assertEquals(5, kpi.transacciones)
    }

    @Test
    fun buildDefaultFilter_selectsCurrentYearAndExcludesAnuladoAndCancelado() {
        val dicts = listOf(
            DiccionarioItem("e1", "Estado", "PAGADO", "Si", ""),
            DiccionarioItem("e2", "Estado", "ABONADO", "Si", ""),
            DiccionarioItem("e3", "Estado", "PENDIENTE", "Si", ""),
            DiccionarioItem("e4", "Estado", "ATRASADO", "Si", ""),
            DiccionarioItem("e5", "Estado", "FUTURA", "Si", ""),
            DiccionarioItem("e6", "Estado", "ANULADO", "Si", ""),
            DiccionarioItem("e7", "Estado", "CANCELADO", "Si", "")
        )
        val def = FinanceCalculator.buildDefaultFilter(sampleCuotas(), dicts, currentYear = "2026")
        assertEquals(setOf("2026"), def.anios)
        assertFalse("ANULADO" in def.estados)
        assertFalse("CANCELADO" in def.estados)
        assertTrue("PAGADO" in def.estados)
        assertTrue("PENDIENTE" in def.estados)

        val filtered = FinanceCalculator.filterCuotas(sampleCuotas(), emptyList(), def)
        val kpi = FinanceCalculator.computeKpis(filtered)
        // 2026 active only: q1(10000) + q2(5000) + q3(20000) + q4(8000) = 43000 (q5 is 2027, q6/q7 are CANCELADO/ANULADO)
        assertEquals(43000.0, kpi.totalPeriodo, 0.01)
        assertEquals(4, kpi.transacciones)
    }

    @Test
    fun connectionCodeHelper_encodesAndDecodesQuickConfigAndRejectsInvalid() {
        val url = "https://script.google.com/macros/s/AKfycbxTest/exec"
        val token = "STC-1234567890ABCDEF"
        val code = ConnectionCodeHelper.encode(url, token)
        assertTrue(code.startsWith("STC1:"))
        val decoded = ConnectionCodeHelper.decode(code)
        assertNotNull(decoded)
        assertEquals(url, decoded!!.url)
        assertEquals(token, decoded.token)
        assertNull(ConnectionCodeHelper.decode("INVALID-CODE"))
        assertNull(ConnectionCodeHelper.decode("STC1:not-valid-base64!!!"))
    }

    @Test
    fun userProfile_distinguishesAdminAndConsultaPersonaSummaries() {
        val admin = UserProfile("admin", "Administrador", "ADMIN", listOf("*"))
        assertTrue(admin.isAdmin)
        assertEquals("Todas las personas", admin.personasSummary())

        val joshua = UserProfile("19219952-2", "Joshua", "CONSULTA", listOf("Casa", "Joshua", "Boda Joshua"))
        assertFalse(joshua.isAdmin)
        assertEquals("Casa, Joshua, Boda Joshua", joshua.personasSummary())
    }

    @Test
    fun formatClpDisplay_masksAmountsWhenPrivacyModeIsEnabled() {
        assertEquals("$ ••••••", FinanceCalculator.formatClpDisplay(104948304.0, hideAmounts = true))
        val visible = FinanceCalculator.formatClpDisplay(15000.0, hideAmounts = false)
        assertTrue(visible.startsWith("$"))
        assertFalse(visible.contains("•"))
    }

    @Test
    fun updateManager_comparesVersionsAndParsesManifestCorrectly() {
        assertTrue(UpdateManager.compareSemver("1.2.1", "1.2.0") > 0)
        assertTrue(UpdateManager.compareSemver("v2.0.0", "1.9.9") > 0)
        assertEquals(0, UpdateManager.compareSemver("v1.2.0", "1.2.0"))
        assertTrue(UpdateManager.compareSemver("1.1.0", "1.2.0") < 0)

        val json = """
            {
              "version": "1.3.0",
              "versionCode": 4,
              "apkUrl": "https://github.com/DaggerKnife/Seguimiento_TC_Cloud_Joshua/releases/download/v1.3.0/SeguimientoTC.apk",
              "apkSha256": "ABCDEF0123456789",
              "notes": "Mejoras de seguridad y filtros.",
              "mandatory": true,
              "releasedAt": "2026-12-30T12:00:00Z"
            }
        """.trimIndent()
        val manifest = UpdateManager.parseManifest(json)
        assertEquals("1.3.0", manifest.version)
        assertEquals(4, manifest.versionCode)
        assertEquals("abcdef0123456789", manifest.apkSha256)
        assertTrue(manifest.mandatory)
        assertTrue(UpdateManager.isNewerRelease("1.2.0", 3, manifest))
        assertFalse(UpdateManager.isNewerRelease("1.3.0", 4, manifest))
        assertFalse(
            UpdateManager.isNewerRelease(
                "1.3.0",
                4,
                ReleaseManifest("1.2.0", 3, manifest.apkUrl, "", "", false, "")
            )
        )
    }

    @Test
    fun parseMonto_handlesChileanAndNumericFormats() {
        assertEquals(10000.5, FinanceCalculator.parseMonto("$10.000,50"), 0.01)
        assertEquals(25000.0, FinanceCalculator.parseMonto(25000), 0.01)
        assertEquals(1234.5, FinanceCalculator.parseMonto("1234,5"), 0.01)
        assertEquals(0.0, FinanceCalculator.parseMonto(""), 0.01)
    }

    @Test
    fun normalizeId_stripsLegacyDotZeroSuffix() {
        assertEquals("1042", FinanceCalculator.normalizeId("1042.0"))
        assertEquals("667469a4-124b-4df2", FinanceCalculator.normalizeId(" 667469a4-124b-4df2 "))
    }

    @Test
    fun filterCuotas_filtersByPeriodBankPersonaAndPurchaseDateRange() {
        val compras = listOf(
            Compra("c1.0", "2026-11-28", "Online", "Supermercado", 10000.0, 1, 10000.0, "Crédito", "Falabella", "Joshua", 0, "Hogar", "", "Mercado"),
            Compra("c3", "2026-12-01", "Online", "Ropa", 60000.0, 3, 20000.0, "Crédito", "Santander", "Camila", 0, "Personal", "", "")
        )
        val filtered = FinanceCalculator.filterCuotas(
            cuotas = sampleCuotas(),
            compras = compras,
            filter = GlobalFilter(
                periodos = setOf("2026-12"),
                bancos = setOf("Falabella"),
                fechaCompraDesde = "2026-11-01",
                fechaCompraHasta = "2026-11-30"
            )
        )
        assertEquals(1, filtered.size)
        assertEquals("q1", filtered.first().idCuota)
    }

    @Test
    fun previewInstallments_handlesGraceMonthsAndEndOfMonthCap() {
        val previews = FinanceCalculator.previewInstallments(
            fechaIso = "2026-01-31",
            montoTotal = 30000.0,
            cuotas = 3,
            mesesGracia = 1
        )
        assertEquals(3, previews.size)
        assertEquals("2026-02-28", previews[0].fechaVencimiento)
        assertEquals("2026-03-31", previews[1].fechaVencimiento)
        assertEquals("2026-04-30", previews[2].fechaVencimiento)
        assertEquals(10000.0, previews[0].monto, 0.01)
    }

    @Test
    fun validateSplitTotal_respectsOnePesoTolerance() {
        assertTrue(FinanceCalculator.validateSplitTotal(10000.0, listOf(5000.0, 5000.0)))
        assertTrue(FinanceCalculator.validateSplitTotal(10000.0, listOf(3333.0, 3333.0, 3334.0)))
        assertFalse(FinanceCalculator.validateSplitTotal(10000.0, listOf(4000.0, 5000.0)))
        assertFalse(FinanceCalculator.validateSplitTotal(10000.0, listOf(10000.0)))
    }

    @Test
    fun resolveDictionaryId_mapsDisplayNameToUuidAndLocksCancelledStates() {
        val dicts = listOf(
            DiccionarioItem("uuid-b1", "Banco", "Falabella", "Si", ""),
            DiccionarioItem("uuid-p1", "Persona", "Joshua", "Si", "")
        )
        assertEquals("uuid-b1", FinanceCalculator.resolveDictionaryId(dicts, "Banco", "Falabella"))
        assertEquals("uuid-b1", FinanceCalculator.resolveDictionaryId(dicts, "Banco", "uuid-b1"))
        assertTrue(FinanceCalculator.isLockedStatus("CANCELADO"))
        assertTrue(FinanceCalculator.isLockedStatus("anulado"))
        assertFalse(FinanceCalculator.isLockedStatus("PENDIENTE"))
    }

    @Test
    fun buildCalendarByPersona_aggregatesNonCancelledByMonth() {
        val (months, map) = FinanceCalculator.buildCalendarByPersona(sampleCuotas())
        assertEquals(listOf("2026-11", "2026-12", "2027-01"), months)
        assertEquals(15000.0, map["Joshua"]?.get("2026-12")?.paid ?: 0.0, 0.01)
        assertEquals(8000.0, map["Joshua"]?.get("2026-11")?.late ?: 0.0, 0.01)
        assertEquals(20000.0, map["Camila"]?.get("2026-12")?.pending ?: 0.0, 0.01)
    }

    @Test
    fun crossFilters_restrictMonthsAndOptionsToSelectedYearAndFilterCompras() {
        val opts2026 = FinanceCalculator.computeCrossFilterOptions(
            cuotas = sampleCuotas(),
            selectedYears = setOf("2026"),
            selectedPeriods = emptySet()
        )
        assertEquals(listOf("2026-11", "2026-12"), opts2026.periodos)
        assertFalse(opts2026.periodos.any { it.startsWith("2027") })

        val opts2027 = FinanceCalculator.computeCrossFilterOptions(
            cuotas = sampleCuotas(),
            selectedYears = setOf("2027"),
            selectedPeriods = emptySet()
        )
        assertEquals(listOf("2027-01"), opts2027.periodos)
        assertEquals(listOf("Santander"), opts2027.bancos)
        assertEquals(listOf("Camila"), opts2027.personas)

        // Switching year prunes stale periods & banks
        val pruned = FinanceCalculator.pruneFilterSelections(
            cuotas = sampleCuotas(),
            filter = GlobalFilter(anios = setOf("2027"), periodos = setOf("2026-12"), bancos = setOf("Falabella", "Santander"))
        )
        assertTrue(pruned.periodos.isEmpty())
        assertEquals(setOf("Santander"), pruned.bancos)

        // filterCompras returns only compras active in filteredCuotas
        val compras = listOf(
            Compra("c1", "2026-12-01", "Online", "Supermercado", 10000.0, 1, 10000.0, "Crédito", "Falabella", "Joshua", 0, "Hogar", "", ""),
            Compra("c3", "2026-12-01", "Online", "Ropa", 60000.0, 3, 20000.0, "Crédito", "Santander", "Camila", 0, "Personal", "", "")
        )
        val filteredCuotas2027 = FinanceCalculator.filterCuotas(sampleCuotas(), compras, GlobalFilter(anios = setOf("2027")))
        val filteredCompras2027 = FinanceCalculator.filterCompras(compras, filteredCuotas2027, GlobalFilter(anios = setOf("2027")))
        assertEquals(1, filteredCompras2027.size)
        assertEquals("c3", filteredCompras2027.first().idCompra)
    }
}
