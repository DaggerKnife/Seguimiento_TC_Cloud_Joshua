package cl.joshua.seguimientotc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.joshua.seguimientotc.data.ApiMeta
import cl.joshua.seguimientotc.data.BreakdownItem
import cl.joshua.seguimientotc.data.Cuota
import cl.joshua.seguimientotc.data.GlobalFilter
import cl.joshua.seguimientotc.domain.FinanceCalculator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    allCuotas: List<Cuota>,
    filteredCuotas: List<Cuota>,
    filter: GlobalFilter,
    defaultFilter: GlobalFilter,
    meta: ApiMeta?,
    lastSyncMillis: Long,
    isConfigured: Boolean,
    isAdminLoggedIn: Boolean,
    effectiveReadOnly: Boolean,
    hideAmounts: Boolean,
    onFilterChange: (GlobalFilter) -> Unit,
    onOpenConfig: () -> Unit,
    onSelectCuotaTab: () -> Unit,
    onShareSummary: () -> Unit
) {
    val kpis = remember(filteredCuotas) { FinanceCalculator.computeKpis(filteredCuotas) }
    val byBanco = remember(filteredCuotas) { FinanceCalculator.breakdownBy(filteredCuotas) { it.banco } }
    val byPersona = remember(filteredCuotas) { FinanceCalculator.breakdownBy(filteredCuotas) { it.comprador } }
    val byCategoria = remember(filteredCuotas) { FinanceCalculator.breakdownBy(filteredCuotas) { it.categoria } }
    val byEstado = remember(filteredCuotas) {
        FinanceCalculator.breakdownBy(filteredCuotas, excludeCancelled = false) { it.estado }
    }
    val recent = remember(filteredCuotas) {
        filteredCuotas.sortedByDescending { it.fechaVencimiento }.take(12)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPage),
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!isConfigured && allCuotas.isEmpty()) {
            item {
                OnboardingCard(onOpenConfig = onOpenConfig)
            }
        } else {
            item {
                EnvironmentStatusBanner(
                    meta = meta,
                    lastSyncMillis = lastSyncMillis,
                    isAdminLoggedIn = isAdminLoggedIn,
                    effectiveReadOnly = effectiveReadOnly
                )
            }

            item {
                CompactFilterBar(
                    allCuotas = allCuotas,
                    filter = filter,
                    defaultFilter = defaultFilter,
                    onFilterChange = onFilterChange
                )
            }

            // Hero Card: Total Período + Progreso Pagado
            item {
                val paidRatio = if (kpis.totalPeriodo > 0.0) {
                    (kpis.pagado / kpis.totalPeriodo).toFloat().coerceIn(0f, 1f)
                } else 0f
                val paidPct = (paidRatio * 100f).toInt()

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(BrandNavy, BrandIndigo, BrandSky)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TOTAL PERÍODO",
                                color = Color(0xFFBAE6FD),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatusPill(
                                    text = "${kpis.transacciones} cuotas",
                                    bg = Color(0x33FFFFFF),
                                    fg = Color.White,
                                    borderColor = Color(0x55FFFFFF)
                                )
                                if (filteredCuotas.isNotEmpty()) {
                                    Surface(
                                        onClick = onShareSummary,
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(0xFF10B981)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = "Compartir WhatsApp",
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "WhatsApp",
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Text(
                            text = FinanceCalculator.formatClpDisplay(kpis.totalPeriodo, hideAmounts),
                            color = Color.White,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Avance pagado / abonado",
                                color = Color(0xFFE0F2FE),
                                fontSize = 11.sp
                            )
                            Text(
                                text = "$paidPct%",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { paidRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            color = Color(0xFF34D399),
                            trackColor = Color(0x33FFFFFF)
                        )
                    }
                }
            }

            // 4 Semantic KPI Cards (2x2)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiTile(
                            title = "Pagado / Abonado",
                            amount = FinanceCalculator.formatClpDisplay(kpis.pagado, hideAmounts),
                            accentFg = StateAbonadoFg,
                            accentBg = StateAbonadoBg,
                            accentBorder = StateAbonadoBorder,
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            title = "Pendiente",
                            amount = FinanceCalculator.formatClpDisplay(kpis.pendiente, hideAmounts),
                            accentFg = StatePendienteFg,
                            accentBg = StatePendienteBg,
                            accentBorder = StatePendienteBorder,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiTile(
                            title = "Atrasado",
                            amount = FinanceCalculator.formatClpDisplay(kpis.atrasado, hideAmounts),
                            accentFg = StateAtrasadoFg,
                            accentBg = StateAtrasadoBg,
                            accentBorder = StateAtrasadoBorder,
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            title = "Futuras",
                            amount = FinanceCalculator.formatClpDisplay(kpis.futuras, hideAmounts),
                            accentFg = StateFuturaFg,
                            accentBg = StateFuturaBg,
                            accentBorder = StateFuturaBorder,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Breakdown Cards
            if (byBanco.isNotEmpty()) {
                item {
                    BreakdownCard(title = "Gasto por Banco / Tarjeta", items = byBanco, hideAmounts = hideAmounts)
                }
            }
            if (byPersona.isNotEmpty()) {
                item {
                    BreakdownCard(title = "Gasto por Persona", items = byPersona, hideAmounts = hideAmounts)
                }
            }
            if (byCategoria.isNotEmpty()) {
                item {
                    BreakdownCard(title = "Gasto por Categoría", items = byCategoria.take(8), hideAmounts = hideAmounts)
                }
            }
            if (byEstado.isNotEmpty()) {
                item {
                    BreakdownCard(
                        title = "Distribución por Estado",
                        items = byEstado,
                        hideAmounts = hideAmounts,
                        colorResolver = { label, _ -> statusStyleFor(label).fg }
                    )
                }
            }

            // Recent Transactions Section
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Últimas Cuotas (${filteredCuotas.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = TextPrimary
                    )
                    Surface(
                        onClick = onSelectCuotaTab,
                        shape = RoundedCornerShape(10.dp),
                        color = StatePagadoBg
                    ) {
                        Text(
                            text = "Ver todas",
                            color = BrandSky,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            items(recent, key = { it.idCuota }) { cuota ->
                CompactCuotaPreviewRow(cuota, hideAmounts = hideAmounts)
            }
        }
    }
}

@Composable
private fun OnboardingCard(onOpenConfig: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatusPill(
                text = "PRIMER PASO • CONEXIÓN SEGURA",
                bg = StatePagadoBg,
                fg = BrandSky,
                borderColor = StatePagadoBorder
            )
            Text(
                text = "Conecta tu copia de Google Sheets",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = "Pega la URL (/exec) y el API_TOKEN generados con Api.gs en tu Google Sheet Staging para comenzar a consultar y probar sin tocar tus datos reales.",
                fontSize = 13.sp,
                color = TextSecondary
            )
            Button(
                onClick = onOpenConfig,
                colors = ButtonDefaults.buttonColors(containerColor = BrandSky),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Ir a Configuración de Conexión", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun EnvironmentStatusBanner(
    meta: ApiMeta?,
    lastSyncMillis: Long,
    isAdminLoggedIn: Boolean,
    effectiveReadOnly: Boolean
) {
    val env = meta?.env?.uppercase(Locale.ROOT).orEmpty()
    val sheetName = meta?.sheetName.orEmpty().ifBlank { "Caché local" }
    val syncStr = if (lastSyncMillis > 0L) {
        SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(lastSyncMillis))
    } else "Sin sincronizar"

    val (pillText, pillBg, pillFg, pillBorder) = when {
        !isAdminLoggedIn -> Quad("SOLO CONSULTA", StateDefaultBg, TextSecondary, CardBorder)
        env == "STAGING" -> Quad("ADMIN • STAGING", StatePendienteBg, StatePendienteFg, StatePendienteBorder)
        effectiveReadOnly -> Quad("SOLO LECTURA", StatePagadoBg, BrandSky, StatePagadoBorder)
        env == "PRODUCCION" -> Quad("ADMIN • PROD", StateAbonadoBg, StateAbonadoFg, StateAbonadoBorder)
        else -> Quad("LOCAL", StateDefaultBg, StateDefaultFg, StateDefaultBorder)
    }

    val statusHint = when {
        !isAdminLoggedIn -> " • Inicia sesión para editar"
        effectiveReadOnly -> " • Escritura bloqueada"
        else -> " • Edición activa"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sheetName,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Última sync: $syncStr$statusHint",
                    fontSize = 10.sp,
                    color = TextMuted
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(text = pillText, bg = pillBg, fg = pillFg, borderColor = pillBorder)
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@Composable
private fun KpiTile(
    title: String,
    amount: String,
    accentFg: Color,
    accentBg: Color,
    accentBorder: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill(text = title, bg = accentBg, fg = accentFg, borderColor = accentBorder)
            Text(
                text = amount,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = accentFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BreakdownCard(
    title: String,
    items: List<BreakdownItem>,
    hideAmounts: Boolean,
    colorResolver: (String, Int) -> Color = { _, idx -> ChartPalette[idx % ChartPalette.size] }
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            items.forEachIndexed { idx, item ->
                val barColor = colorResolver(item.label, idx)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${FinanceCalculator.formatClpDisplay(item.amount, hideAmounts)} (${item.percentage.toInt()}%)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextSecondary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (item.percentage / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        color = barColor,
                        trackColor = SurfaceMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactCuotaPreviewRow(cuota: Cuota, hideAmounts: Boolean) {
    val st = statusStyleFor(cuota.estado)
    val cuotaTag = "${cuota.numeroCuota}/${cuota.cuotasTotales}"
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = cuota.nombreTransaccion,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${cuota.fechaVencimiento} • ${cuota.banco} • ${cuota.comprador} • Cuota $cuotaTag",
                    fontSize = 11.sp,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = FinanceCalculator.formatClpDisplay(cuota.monto, hideAmounts),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = st.fg
                )
                StatusPill(text = cuota.estado, bg = st.bg, fg = st.fg, borderColor = st.border)
            }
        }
    }
}
