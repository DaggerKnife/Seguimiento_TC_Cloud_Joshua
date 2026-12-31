package cl.joshua.seguimientotc.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import cl.joshua.seguimientotc.data.Cuota
import cl.joshua.seguimientotc.data.GlobalFilter
import cl.joshua.seguimientotc.data.UserProfile
import cl.joshua.seguimientotc.domain.FinanceCalculator
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class GeneratedSummaryImage(
    val bitmap: Bitmap,
    val fileName: String,
    val caption: String
)

object SummaryImageGenerator {

    private data class StatusPalette(val bg: Int, val fg: Int, val border: Int, val bar: Int)

    private val PALETTE_PAGADO = StatusPalette(0xFFE0F2FE.toInt(), 0xFF0284C7.toInt(), 0xFFBAE6FD.toInt(), 0xFF0284C7.toInt())
    private val PALETTE_ABONADO = StatusPalette(0xFFECFDF5.toInt(), 0xFF059669.toInt(), 0xFFA7F3D0.toInt(), 0xFF059669.toInt())
    private val PALETTE_PENDIENTE = StatusPalette(0xFFFFFBEB.toInt(), 0xFFD97706.toInt(), 0xFFFDE68A.toInt(), 0xFFD97706.toInt())
    private val PALETTE_ATRASADO = StatusPalette(0xFFFEF2F2.toInt(), 0xFFDC2626.toInt(), 0xFFFECACA.toInt(), 0xFFDC2626.toInt())
    private val PALETTE_FUTURA = StatusPalette(0xFFFAF5FF.toInt(), 0xFF7E22CE.toInt(), 0xFFE9D5FF.toInt(), 0xFF7E22CE.toInt())
    private val PALETTE_CANCELADO = StatusPalette(0xFFE2E8F0.toInt(), 0xFF111827.toInt(), 0xFFCBD5E1.toInt(), 0xFF475569.toInt())
    private val PALETTE_DEFAULT = StatusPalette(0xFFF1F5F9.toInt(), 0xFF475569.toInt(), 0xFFE2E8F0.toInt(), 0xFF64748B.toInt())

    private val CHART_COLORS = intArrayOf(
        0xFF0284C7.toInt(),
        0xFF059669.toInt(),
        0xFF7C3AED.toInt(),
        0xFFD97706.toInt(),
        0xFFE11D48.toInt(),
        0xFF0891B2.toInt(),
        0xFF4F46E5.toInt(),
        0xFF64748B.toInt()
    )

    private val FULL_MONTHS = arrayOf(
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    )

    private fun statusPalette(estado: String): StatusPalette = when (estado.trim().uppercase(Locale.ROOT)) {
        "PAGADO" -> PALETTE_PAGADO
        "ABONADO", "ABONO" -> PALETTE_ABONADO
        "PENDIENTE" -> PALETTE_PENDIENTE
        "ATRASADO" -> PALETTE_ATRASADO
        "FUTURA" -> PALETTE_FUTURA
        "CANCELADO", "ANULADO" -> PALETTE_CANCELADO
        else -> PALETTE_DEFAULT
    }

    private fun formatFullMonth(yyyyMm: String): String {
        if (yyyyMm.length < 7) return yyyyMm
        val parts = yyyyMm.split("-")
        val mIdx = (parts.getOrNull(1)?.toIntOrNull() ?: 0) - 1
        return if (mIdx in 0..11) "${FULL_MONTHS[mIdx]} ${parts[0]}" else yyyyMm
    }

    private fun itemTypeLabel(q: Cuota): String {
        val cat = q.categoria.trim().ifBlank { "General" }
        val sub = q.subCategoria.trim()
        return if (sub.isNotBlank() && !sub.equals(cat, ignoreCase = true)) "$cat · $sub" else cat
    }

    private fun resolvePersonaTitle(cuotas: List<Cuota>, filter: GlobalFilter, user: UserProfile?): String {
        val sel = filter.personas.toList().sorted()
        if (sel.size == 1) return sel.first()
        if (sel.size > 1) return if (sel.size <= 3) sel.joinToString(", ") else "${sel.take(2).joinToString(", ")} +${sel.size - 2}"
        val distinct = cuotas.map { it.comprador.trim() }.filter { it.isNotBlank() }.distinct()
        if (distinct.size == 1) return distinct.first()
        if (user != null && !user.isAdmin) {
            val s = user.personasSummary()
            if (s.isNotBlank()) return s
        }
        return "Todas las personas"
    }

    private fun resolvePeriodLabel(cuotas: List<Cuota>, filter: GlobalFilter): String {
        val periods = filter.periodos.toList().sorted()
        if (periods.size == 1) return formatFullMonth(periods.first())
        if (periods.size > 1) {
            return if (periods.size <= 2) periods.joinToString(", ") { FinanceCalculator.formatMonthLabel(it) }
            else "${FinanceCalculator.formatMonthLabel(periods.first())} – ${FinanceCalculator.formatMonthLabel(periods.last())}"
        }
        if (filter.fechaVencDesde.isNotBlank() || filter.fechaVencHasta.isNotBlank()) {
            return "${filter.fechaVencDesde.ifBlank { "..." }} a ${filter.fechaVencHasta.ifBlank { "..." }}"
        }
        val years = filter.anios.toList().sorted()
        if (years.size == 1) return "Año ${years.first()}"
        if (years.size > 1) return "Años ${years.joinToString(", ")}"
        val months = cuotas.map { it.fechaVencimiento.take(7) }.filter { it.length == 7 }.distinct().sorted()
        if (months.size == 1) return formatFullMonth(months.first())
        return "Todos los períodos"
    }

    private fun resolveBankLabel(cuotas: List<Cuota>, filter: GlobalFilter): String {
        val banks = filter.bancos.toList().sorted()
        if (banks.size == 1) return banks.first()
        if (banks.size > 1) return if (banks.size <= 2) banks.joinToString(", ") else "${banks.first()} +${banks.size - 1}"
        val distinct = cuotas.map { it.banco.trim() }.filter { it.isNotBlank() }.distinct()
        if (distinct.size == 1) return distinct.first()
        return "Todas las tarjetas"
    }

    private fun sanitizeSlug(raw: String): String {
        val normalized = Normalizer.normalize(raw, Normalizer.Form.NFD).replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return normalized.replace(Regex("[^a-zA-Z0-9_-]+"), "_").trim('_').take(40).ifBlank { "resumen" }
    }

    private fun textPaint(size: Float, color: Int, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT): Paint {
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
            textAlign = align
        }
    }

    private fun fitText(paint: Paint, text: String, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }

    private fun drawRoundedBox(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        radius: Float,
        fillColor: Int,
        borderColor: Int? = null,
        borderWidth: Float = 2f
    ) {
        val rect = RectF(x, y, x + w, y + h)
        val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = fillColor
        }
        canvas.drawRoundRect(rect, radius, radius, fillP)
        if (borderColor != null) {
            val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = borderColor
                strokeWidth = borderWidth
            }
            canvas.drawRoundRect(rect, radius, radius, strokeP)
        }
    }

    private fun drawPill(
        canvas: Canvas,
        x: Float,
        y: Float,
        text: String,
        textSize: Float,
        bg: Int,
        fg: Int,
        border: Int,
        padX: Float = 14f,
        height: Float = 30f,
        radius: Float = 999f
    ): Float {
        val tp = textPaint(textSize, fg, bold = true)
        val tw = tp.measureText(text)
        val w = tw + padX * 2f
        val r = min(radius, height / 2f)
        drawRoundedBox(canvas, x, y, w, height, r, bg, border, 1.8f)
        val fm = tp.fontMetrics
        val baseline = y + height / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, x + padX, baseline, tp)
        return w
    }

    fun generate(
        filteredCuotas: List<Cuota>,
        filter: GlobalFilter,
        currentUser: UserProfile?
    ): GeneratedSummaryImage {
        val activeOnly = filteredCuotas.filter { !FinanceCalculator.isLockedStatus(it.estado) }
        val baseItems = if (activeOnly.isNotEmpty()) activeOnly else filteredCuotas
        val sortedItems = baseItems.sortedWith(
            compareByDescending<Cuota> { it.fechaVencimiento }
                .thenBy { it.nombreTransaccion.lowercase(Locale.ROOT) }
        )

        val total = sortedItems.sumOf { it.monto }
        var pagado = 0.0
        var abonado = 0.0
        var pendiente = 0.0
        var atrasado = 0.0
        var futura = 0.0

        for (q in sortedItems) {
            when (q.estado.trim().uppercase(Locale.ROOT)) {
                "PAGADO" -> pagado += q.monto
                "ABONADO", "ABONO" -> abonado += q.monto
                "PENDIENTE" -> pendiente += q.monto
                "ATRASADO" -> atrasado += q.monto
                "FUTURA" -> futura += q.monto
            }
        }

        val paidCombined = pagado + abonado
        val avancePct = if (total > 0.0) ((paidCombined / total) * 100.0).roundToInt().coerceIn(0, 100) else 0

        val bancoList = sortedItems
            .groupBy { it.banco.trim().ifBlank { "Sin asignar" } }
            .map { (k, list) -> k to list.sumOf { it.monto } }
            .sortedByDescending { it.second }

        val rawTypes = sortedItems
            .groupBy { itemTypeLabel(it) }
            .map { (k, list) -> k to list.sumOf { it.monto } }
            .sortedByDescending { it.second }

        val typeList = if (rawTypes.size <= 8) {
            rawTypes
        } else {
            rawTypes.take(7) + ("Otros" to rawTypes.drop(7).sumOf { it.second })
        }

        val estadoList = sortedItems
            .groupBy { it.estado.trim().uppercase(Locale.ROOT).ifBlank { "OTRO" } }
            .map { (k, list) -> k to list.sumOf { it.monto } }
            .sortedByDescending { it.second }

        val personaTitle = resolvePersonaTitle(sortedItems, filter, currentUser)
        val periodLabel = resolvePeriodLabel(sortedItems, filter)
        val bankLabel = resolveBankLabel(sortedItems, filter)

        val maxRows = 60
        val visibleItems = sortedItems.take(maxRows)
        val hiddenItems = sortedItems.drop(maxRows)
        val hiddenSubtotal = hiddenItems.sumOf { it.monto }

        val W = 1080
        val PAD = 40f
        val INNER_W = W - PAD * 2f
        val HERO_H = 294f
        val KPI_H = 128f

        val leftBankRows = min(bancoList.size, 6)
        val leftNeeded = 64f + leftBankRows * 52f + 28f + 56f + 34f + estadoList.size * 40f + 20f
        val rightNeeded = 64f + max(1, typeList.size) * 48f + 24f
        val CHARTS_H = max(380f, max(leftNeeded, rightNeeded))

        val TABLE_HEADER_H = 98f
        val ROW_H = 82f
        val EXTRA_OVERFLOW_H = if (hiddenItems.isNotEmpty()) 64f else 0f
        val TABLE_H = TABLE_HEADER_H + max(1, visibleItems.size) * ROW_H + EXTRA_OVERFLOW_H + 16f
        val FOOTER_H = 148f

        val H = (PAD + HERO_H + 24f + KPI_H + 24f + CHARTS_H + 24f + TABLE_H + 24f + FOOTER_H + PAD).roundToInt()

        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFFF8FAFC.toInt())

        var y = PAD
        val totalStr = FinanceCalculator.formatClp(total)
        val todayStr = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

        // =====================================================================
        // 1. HERO HEADER
        // =====================================================================
        val heroRect = RectF(PAD, y, W - PAD, y + HERO_H)
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                PAD, y, W - PAD, y + HERO_H,
                intArrayOf(0xFF0F172A.toInt(), 0xFF1E3A5F.toInt(), 0xFF0284C7.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(heroRect, 32f, 32f, heroPaint)

        canvas.drawText(
            "SEGUIMIENTO TC  •  RESUMEN DE CUENTA",
            PAD + 34f,
            y + 44f,
            textPaint(18f, 0xFFBAE6FD.toInt(), bold = true)
        )
        canvas.drawText(
            "Emitido: $todayStr",
            W - PAD - 34f,
            y + 44f,
            textPaint(17f, 0xFFE0F2FE.toInt(), bold = false, align = Paint.Align.RIGHT)
        )

        canvas.drawText(
            "TOTAL PERÍODO",
            W - PAD - 34f,
            y + 82f,
            textPaint(16f, 0xFFBAE6FD.toInt(), bold = true, align = Paint.Align.RIGHT)
        )
        val totalPaint = textPaint(46f, Color.WHITE, bold = true, align = Paint.Align.RIGHT)
        val totalW = totalPaint.measureText(totalStr)
        canvas.drawText(totalStr, W - PAD - 34f, y + 128f, totalPaint)

        val personaPaint = textPaint(44f, Color.WHITE, bold = true)
        val maxPersonaW = max(220f, INNER_W - 68f - totalW - 24f)
        canvas.drawText(fitText(personaPaint, personaTitle, maxPersonaW), PAD + 34f, y + 114f, personaPaint)

        val chips = listOf(
            "Período: $periodLabel",
            "Tarjeta: $bankLabel",
            "${sortedItems.size} movimiento${if (sortedItems.size == 1) "" else "s"}"
        )
        var chipX = PAD + 34f
        val chipY = y + 144f
        val chipMeasure = textPaint(16f, Color.WHITE, bold = true)
        for (ch in chips) {
            val trimmed = fitText(chipMeasure, ch, 340f)
            val cw = drawPill(
                canvas, chipX, chipY, trimmed, 16f,
                0xFF1E4D7B.toInt(), Color.WHITE, 0xFF38BDF8.toInt(),
                padX = 15f, height = 34f
            )
            chipX += cw + 10f
            if (chipX > W - PAD - 120f) break
        }

        val barY = y + 224f
        canvas.drawText(
            "Avance Pagado / Abonado",
            PAD + 34f,
            barY - 8f,
            textPaint(17f, 0xFFE0F2FE.toInt(), bold = false)
        )
        canvas.drawText(
            "$avancePct%  (${FinanceCalculator.formatClp(paidCombined)} de $totalStr)",
            W - PAD - 34f,
            barY - 8f,
            textPaint(17f, Color.WHITE, bold = true, align = Paint.Align.RIGHT)
        )
        val barW = INNER_W - 68f
        drawRoundedBox(canvas, PAD + 34f, barY + 6f, barW, 16f, 8f, 0xFF1E4068.toInt())
        if (avancePct > 0) {
            drawRoundedBox(canvas, PAD + 34f, barY + 6f, max(16f, barW * avancePct / 100f), 16f, 8f, 0xFF34D399.toInt())
        }

        y += HERO_H + 24f

        // =====================================================================
        // 2. KPI CARDS BY STATUS
        // =====================================================================
        val kpiItems = mutableListOf(
            Triple("PAGADO", pagado, PALETTE_PAGADO),
            Triple("ABONADO", abonado, PALETTE_ABONADO),
            Triple("PENDIENTE", pendiente, PALETTE_PENDIENTE),
            Triple("ATRASADO", atrasado, PALETTE_ATRASADO)
        )
        if (futura > 0.0) {
            kpiItems.add(Triple("FUTURAS", futura, PALETTE_FUTURA))
        }

        val kGap = 14f
        val kCardW = (INNER_W - kGap * (kpiItems.size - 1)) / kpiItems.size
        val kAmtSize = if (kpiItems.size >= 5) 24f else 28f

        kpiItems.forEachIndexed { idx, (label, amt, pal) ->
            val cx = PAD + idx * (kCardW + kGap)
            drawRoundedBox(canvas, cx, y, kCardW, KPI_H, 22f, Color.WHITE, 0xFFE2E8F0.toInt(), 2f)
            drawPill(canvas, cx + 16f, y + 18f, label, 14f, pal.bg, pal.fg, pal.border, padX = 11f, height = 26f)
            val amtPaint = textPaint(kAmtSize, pal.fg, bold = true)
            canvas.drawText(fitText(amtPaint, FinanceCalculator.formatClp(amt), kCardW - 32f), cx + 16f, y + 96f, amtPaint)
        }

        y += KPI_H + 24f

        // =====================================================================
        // 3. CHARTS SECTION (2 COLUMNS)
        // =====================================================================
        val colGap = 20f
        val colW = (INNER_W - colGap) / 2f
        val lx0 = PAD
        val rx0 = PAD + colW + colGap

        // Left card: Uso por Tarjeta / Banco + Distribución por Estado
        drawRoundedBox(canvas, lx0, y, colW, CHARTS_H, 24f, Color.WHITE, 0xFFE2E8F0.toInt(), 2f)
        canvas.drawText("Uso por Tarjeta / Banco", lx0 + 24f, y + 40f, textPaint(20f, 0xFF0F172A.toInt(), bold = true))

        var cy = y + 60f
        val leftBarW = colW - 48f
        bancoList.take(6).forEachIndexed { idx, (bName, bAmt) ->
            val pct = if (total > 0.0) (bAmt / total) * 100.0 else 0.0
            val rt = "${FinanceCalculator.formatClp(bAmt)} (${pct.roundToInt()}%)"
            val rPaint = textPaint(16f, 0xFF0F172A.toInt(), bold = true, align = Paint.Align.RIGHT)
            val lPaint = textPaint(16f, 0xFF334155.toInt(), bold = false)
            val rw = rPaint.measureText(rt)
            canvas.drawText(fitText(lPaint, bName, leftBarW - rw - 10f), lx0 + 24f, cy + 16f, lPaint)
            canvas.drawText(rt, lx0 + colW - 24f, cy + 16f, rPaint)
            drawRoundedBox(canvas, lx0 + 24f, cy + 26f, leftBarW, 12f, 6f, 0xFFF1F5F9.toInt())
            if (pct > 0.0) {
                drawRoundedBox(
                    canvas, lx0 + 24f, cy + 26f,
                    max(12f, (leftBarW * pct / 100.0).toFloat()),
                    12f, 6f, CHART_COLORS[idx % CHART_COLORS.size]
                )
            }
            cy += 52f
        }

        val divY = cy + 8f
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE2E8F0.toInt(); strokeWidth = 2f }
        canvas.drawLine(lx0 + 24f, divY, lx0 + colW - 24f, divY, divPaint)

        canvas.drawText("Distribución por Estado", lx0 + 24f, divY + 36f, textPaint(20f, 0xFF0F172A.toInt(), bold = true))

        val sbY = divY + 54f
        drawRoundedBox(canvas, lx0 + 24f, sbY, leftBarW, 16f, 8f, 0xFFF1F5F9.toInt())
        var segX = lx0 + 24f
        for ((stName, stAmt) in estadoList) {
            if (stAmt <= 0.0 || total <= 0.0) continue
            val segW = max(8f, (leftBarW * stAmt / total).toFloat())
            val drawW = min(segW, lx0 + 24f + leftBarW - segX)
            if (drawW > 0f) {
                drawRoundedBox(canvas, segX, sbY, drawW, 16f, 5f, statusPalette(stName).bar)
                segX += drawW + 2f
            }
        }

        var ey = sbY + 32f
        for ((stName, stAmt) in estadoList) {
            val pct = if (total > 0.0) (stAmt / total) * 100.0 else 0.0
            val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = statusPalette(stName).bar }
            canvas.drawCircle(lx0 + 30f, ey + 10f, 6f, dotP)
            val pretty = stName.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
            canvas.drawText(pretty, lx0 + 46f, ey + 16f, textPaint(16f, 0xFF334155.toInt()))
            canvas.drawText(
                "${FinanceCalculator.formatClp(stAmt)} (${pct.roundToInt()}%)",
                lx0 + colW - 24f,
                ey + 16f,
                textPaint(16f, 0xFF0F172A.toInt(), bold = true, align = Paint.Align.RIGHT)
            )
            ey += 40f
        }

        // Right card: Uso por Tipo / Categoría
        drawRoundedBox(canvas, rx0, y, colW, CHARTS_H, 24f, Color.WHITE, 0xFFE2E8F0.toInt(), 2f)
        canvas.drawText("Uso por Tipo / Categoría", rx0 + 24f, y + 40f, textPaint(20f, 0xFF0F172A.toInt(), bold = true))

        var ry = y + 60f
        val rightBarW = colW - 48f
        typeList.forEachIndexed { idx, (tName, tAmt) ->
            val pct = if (total > 0.0) (tAmt / total) * 100.0 else 0.0
            val rt = "${FinanceCalculator.formatClp(tAmt)} (${pct.roundToInt()}%)"
            val rPaint = textPaint(15f, 0xFF0F172A.toInt(), bold = true, align = Paint.Align.RIGHT)
            val lPaint = textPaint(15f, 0xFF334155.toInt(), bold = false)
            val rw = rPaint.measureText(rt)
            canvas.drawText(fitText(lPaint, tName, rightBarW - rw - 10f), rx0 + 24f, ry + 15f, lPaint)
            canvas.drawText(rt, rx0 + colW - 24f, ry + 15f, rPaint)
            drawRoundedBox(canvas, rx0 + 24f, ry + 24f, rightBarW, 10f, 5f, 0xFFF1F5F9.toInt())
            if (pct > 0.0) {
                drawRoundedBox(
                    canvas, rx0 + 24f, ry + 24f,
                    max(10f, (rightBarW * pct / 100.0).toFloat()),
                    10f, 5f, CHART_COLORS[idx % CHART_COLORS.size]
                )
            }
            ry += 48f
        }

        y += CHARTS_H + 24f

        // =====================================================================
        // 4. DETAIL TABLE
        // =====================================================================
        drawRoundedBox(canvas, PAD, y, INNER_W, TABLE_H, 24f, Color.WHITE, 0xFFE2E8F0.toInt(), 2f)
        canvas.drawText("Detalle de Movimientos Filtrados", PAD + 28f, y + 42f, textPaint(22f, 0xFF0F172A.toInt(), bold = true))
        canvas.drawText(
            "${sortedItems.size} cuota${if (sortedItems.size == 1) "" else "s"} incluida${if (sortedItems.size == 1) "" else "s"}",
            W - PAD - 28f,
            y + 42f,
            textPaint(16f, 0xFF64748B.toInt(), align = Paint.Align.RIGHT)
        )

        val thY = y + 62f
        val headBgP = Paint().apply { color = 0xFFF1F5F9.toInt() }
        canvas.drawRect(PAD + 2f, thY, W - PAD - 2f, thY + 36f, headBgP)

        val colDesc = PAD + 28f
        val colCuota = PAD + 550f
        val colEstado = PAD + 662f
        val colMontoR = W - PAD - 28f
        val thPaintL = textPaint(14f, 0xFF475569.toInt(), bold = true)
        val thPaintR = textPaint(14f, 0xFF475569.toInt(), bold = true, align = Paint.Align.RIGHT)

        canvas.drawText("DESCRIPCIÓN / TIPO", colDesc, thY + 23f, thPaintL)
        canvas.drawText("CUOTA", colCuota, thY + 23f, thPaintL)
        canvas.drawText("ESTADO", colEstado, thY + 23f, thPaintL)
        canvas.drawText("MONTO", colMontoR, thY + 23f, thPaintR)

        var rowY = thY + 36f
        val rowLineP = Paint().apply { color = 0xFFE2E8F0.toInt(); strokeWidth = 1f }
        val altRowP = Paint().apply { color = 0xFFFAFBFD.toInt() }

        if (visibleItems.isEmpty()) {
            canvas.drawText(
                "Sin movimientos para los filtros actuales",
                W / 2f,
                rowY + ROW_H / 2f + 6f,
                textPaint(18f, 0xFF94A3B8.toInt(), align = Paint.Align.CENTER)
            )
            rowY += ROW_H
        } else {
            val descPaint = textPaint(19f, 0xFF0F172A.toInt(), bold = true)
            val subPaint = textPaint(15f, 0xFF64748B.toInt())
            val montoPaint = textPaint(21f, 0xFF0F172A.toInt(), bold = true, align = Paint.Align.RIGHT)
            val maxDescW = colCuota - colDesc - 18f

            visibleItems.forEachIndexed { idx, q ->
                if (idx % 2 == 1) {
                    canvas.drawRect(PAD + 2f, rowY, W - PAD - 2f, rowY + ROW_H, altRowP)
                }
                if (idx > 0) {
                    canvas.drawLine(PAD + 24f, rowY, W - PAD - 24f, rowY, rowLineP)
                }

                canvas.drawText(
                    fitText(descPaint, q.nombreTransaccion.ifBlank { "Sin descripción" }, maxDescW),
                    colDesc,
                    rowY + 34f,
                    descPaint
                )
                val subTxt = "${itemTypeLabel(q)}  •  ${q.banco.ifBlank { "Sin banco" }}"
                canvas.drawText(fitText(subPaint, subTxt, maxDescW), colDesc, rowY + 62f, subPaint)

                val cuotaStr = "${q.numeroCuota}/${q.cuotasTotales}"
                val isMulti = q.cuotasTotales > 1
                drawPill(
                    canvas, colCuota, rowY + 25f, cuotaStr, 15f,
                    if (isMulti) 0xFFE0F2FE.toInt() else 0xFFF1F5F9.toInt(),
                    if (isMulti) 0xFF0369A1.toInt() else 0xFF475569.toInt(),
                    if (isMulti) 0xFFBAE6FD.toInt() else 0xFFCBD5E1.toInt(),
                    padX = 12f, height = 30f, radius = 10f
                )

                val stKey = q.estado.trim().uppercase(Locale.ROOT).ifBlank { "PENDIENTE" }
                val stPal = statusPalette(stKey)
                val stMeasure = textPaint(13f, stPal.fg, bold = true)
                drawPill(
                    canvas, colEstado, rowY + 25f, fitText(stMeasure, stKey, 120f), 13f,
                    stPal.bg, stPal.fg, stPal.border,
                    padX = 12f, height = 30f
                )

                canvas.drawText(FinanceCalculator.formatClp(q.monto), colMontoR, rowY + 48f, montoPaint)
                rowY += ROW_H
            }
        }

        if (hiddenItems.isNotEmpty()) {
            canvas.drawLine(PAD + 24f, rowY, W - PAD - 24f, rowY, rowLineP)
            canvas.drawText(
                "... y ${hiddenItems.size} cuota(s) adicional(es) incluidas en el Total General",
                colDesc,
                rowY + 38f,
                textPaint(16f, 0xFF475569.toInt(), bold = true)
            )
            canvas.drawText(
                FinanceCalculator.formatClp(hiddenSubtotal),
                colMontoR,
                rowY + 38f,
                textPaint(18f, 0xFF0F172A.toInt(), bold = true, align = Paint.Align.RIGHT)
            )
        }

        y += TABLE_H + 24f

        // =====================================================================
        // 5. TOTAL GENERAL FOOTER
        // =====================================================================
        val footRect = RectF(PAD, y, W - PAD, y + FOOTER_H)
        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                PAD, y, W - PAD, y + FOOTER_H,
                intArrayOf(0xFF0F172A.toInt(), 0xFF1E293B.toInt(), 0xFF0F172A.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(footRect, 26f, 26f, footPaint)

        val footTotPaint = textPaint(48f, 0xFF38BDF8.toInt(), bold = true, align = Paint.Align.RIGHT)
        val footTotW = footTotPaint.measureText(totalStr)
        canvas.drawText(totalStr, W - PAD - 34f, y + 92f, footTotPaint)

        val maxFootLeftW = max(240f, INNER_W - 68f - footTotW - 24f)
        canvas.drawText("TOTAL GENERAL", PAD + 34f, y + 46f, textPaint(20f, 0xFF94A3B8.toInt(), bold = true))
        val footSubPaint = textPaint(18f, 0xFFE2E8F0.toInt(), bold = true)
        canvas.drawText(
            fitText(footSubPaint, "$personaTitle  •  $periodLabel  •  $bankLabel", maxFootLeftW),
            PAD + 34f,
            y + 78f,
            footSubPaint
        )
        canvas.drawText(
            "Resumen generado automáticamente desde Seguimiento TC",
            PAD + 34f,
            y + 114f,
            textPaint(14f, 0xFF64748B.toInt())
        )

        val fileName = "Resumen_${sanitizeSlug(personaTitle)}_${sanitizeSlug(periodLabel)}.png"
        val caption = "Resumen Seguimiento TC — $personaTitle ($periodLabel) • Total: $totalStr"
        return GeneratedSummaryImage(bitmap = bitmap, fileName = fileName, caption = caption)
    }

    fun saveToCacheUri(context: Context, bitmap: Bitmap, fileName: String): Uri {
        val dir = File(context.cacheDir, "shares")
        if (!dir.exists()) dir.mkdirs()
        // Limpiar archivos temporales antiguos
        dir.listFiles()?.forEach { old ->
            if (System.currentTimeMillis() - old.lastModified() > 24 * 60 * 60 * 1000L) {
                old.delete()
            }
        }
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            fos.flush()
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    fun shareImage(context: Context, uri: Uri, caption: String, preferWhatsApp: Boolean) {
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        if (preferWhatsApp) {
            val pm = context.packageManager
            val waPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
                try {
                    pm.getPackageInfo(pkg, 0)
                    true
                } catch (_: Exception) {
                    false
                }
            }
            if (waPkg != null) {
                val waIntent = Intent(baseIntent).apply { setPackage(waPkg) }
                try {
                    context.startActivity(waIntent)
                    return
                } catch (_: Exception) {
                    // Fallback to generic chooser
                }
            }
        }

        context.startActivity(Intent.createChooser(baseIntent, "Compartir Resumen Seguimiento TC"))
    }
}
