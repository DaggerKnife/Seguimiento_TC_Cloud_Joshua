package cl.joshua.seguimientotc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.joshua.seguimientotc.data.Cuota
import cl.joshua.seguimientotc.data.GlobalFilter
import cl.joshua.seguimientotc.domain.FinanceCalculator

@Composable
fun CompactFilterBar(
    allCuotas: List<Cuota>,
    filter: GlobalFilter,
    defaultFilter: GlobalFilter,
    onFilterChange: (GlobalFilter) -> Unit
) {
    var showModal by remember { mutableStateOf(false) }

    val anios = remember(allCuotas) {
        allCuotas.map { it.fechaVencimiento.take(4) }
            .filter { it.length == 4 }
            .distinct()
            .sortedDescending()
    }

    val periodos = remember(allCuotas, filter.anios) {
        val list = FinanceCalculator.availablePeriodsForYears(allCuotas, filter.anios)
        if (filter.anios.isEmpty()) list.take(12) else list
    }

    val activeCount = filter.activeCount()
    val isModifiedFromDefault = filter != defaultFilter

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = filter.query,
                onValueChange = { onFilterChange(filter.copy(query = it)) },
                placeholder = { Text("Buscar comercio, banco, persona...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextMuted) },
                trailingIcon = {
                    if (filter.query.isNotEmpty()) {
                        IconButton(onClick = { onFilterChange(filter.copy(query = "")) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Limpiar", tint = TextMuted)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = appTextFieldColors(),
                modifier = Modifier.weight(1f)
            )

            Surface(
                onClick = { showModal = true },
                shape = RoundedCornerShape(14.dp),
                color = if (activeCount > 0) BrandSky else CardSurface,
                border = BorderStroke(1.dp, if (activeCount > 0) BrandSky else CardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = "Filtros",
                        tint = if (activeCount > 0) Color.White else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (activeCount > 0) "Filtros ($activeCount)" else "Filtros",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (activeCount > 0) Color.White else TextSecondary
                    )
                }
            }
        }

        // Quick horizontal year + period chips + reset button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isModifiedFromDefault) {
                FilterChip(
                    selected = false,
                    onClick = { onFilterChange(defaultFilter) },
                    label = { Text("Restablecer", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                    colors = appChipColors(),
                    border = BorderStroke(1.dp, StateAtrasadoBorder)
                )
            }
            anios.forEach { yr ->
                val selected = yr in filter.anios
                FilterChip(
                    selected = selected,
                    onClick = {
                        val nextYears = if (selected) filter.anios - yr else filter.anios + yr
                        val nextFilter = FinanceCalculator.pruneFilterSelections(
                            allCuotas,
                            filter.copy(anios = nextYears)
                        )
                        onFilterChange(nextFilter)
                    },
                    label = { Text(yr, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = appChipColors(selectedBg = BrandNavy),
                    border = appChipBorder(selected, BrandNavy)
                )
            }
            periodos.forEach { ym ->
                val selected = ym in filter.periodos
                FilterChip(
                    selected = selected,
                    onClick = {
                        val nextPeriods = if (selected) filter.periodos - ym else filter.periodos + ym
                        val nextFilter = FinanceCalculator.pruneFilterSelections(
                            allCuotas,
                            filter.copy(periodos = nextPeriods)
                        )
                        onFilterChange(nextFilter)
                    },
                    label = { Text(FinanceCalculator.formatMonthLabel(ym), fontSize = 11.sp) },
                    colors = appChipColors(),
                    border = appChipBorder(selected)
                )
            }
        }
    }

    if (showModal) {
        GlobalFiltersDialog(
            allCuotas = allCuotas,
            initialFilter = filter,
            defaultFilter = defaultFilter,
            onDismiss = { showModal = false },
            onApply = {
                onFilterChange(it)
                showModal = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlobalFiltersDialog(
    allCuotas: List<Cuota>,
    initialFilter: GlobalFilter,
    defaultFilter: GlobalFilter,
    onDismiss: () -> Unit,
    onApply: (GlobalFilter) -> Unit
) {
    var draft by remember { mutableStateOf(initialFilter) }

    // Filtros cruzados en cascada: Año -> Períodos (Meses) -> Estado/Banco/Persona/Categoría/SubCat
    val crossOpts = remember(allCuotas, draft.anios, draft.periodos) {
        FinanceCalculator.computeCrossFilterOptions(allCuotas, draft.anios, draft.periodos)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Filtros Globales", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextPrimary)
                Row {
                    TextButton(onClick = { draft = GlobalFilter() }) {
                        Text("Todo", color = TextSecondary, fontSize = 12.sp)
                    }
                    TextButton(onClick = { draft = defaultFilter }) {
                        Text("Por defecto", color = BrandSky, fontSize = 12.sp)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilterChipSection("Año", crossOpts.anios, draft.anios) { newYears ->
                    draft = FinanceCalculator.pruneFilterSelections(
                        allCuotas,
                        draft.copy(anios = newYears)
                    )
                }
                FilterChipSection(
                    title = if (draft.anios.size == 1) "Meses (${draft.anios.first()})" else "Período (Mes)",
                    options = crossOpts.periodos,
                    selected = draft.periodos,
                    labelFormatter = { FinanceCalculator.formatMonthLabel(it) }
                ) { newPeriods ->
                    draft = FinanceCalculator.pruneFilterSelections(
                        allCuotas,
                        draft.copy(periodos = newPeriods)
                    )
                }
                FilterChipSection("Estado", crossOpts.estados, draft.estados) {
                    draft = draft.copy(estados = it)
                }
                FilterChipSection("Banco / Tarjeta", crossOpts.bancos, draft.bancos) {
                    draft = draft.copy(bancos = it)
                }
                FilterChipSection("Persona", crossOpts.personas, draft.personas) {
                    draft = draft.copy(personas = it)
                }
                FilterChipSection("Categoría", crossOpts.categorias, draft.categorias) {
                    draft = draft.copy(categorias = it)
                }
                if (crossOpts.subCategorias.isNotEmpty()) {
                    FilterChipSection("Sub Categoría", crossOpts.subCategorias, draft.subCategorias) {
                        draft = draft.copy(subCategorias = it)
                    }
                }

                Text("Rango Fecha Vencimiento (YYYY-MM-DD)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft.fechaVencDesde,
                        onValueChange = { draft = draft.copy(fechaVencDesde = it) },
                        label = { Text("Desde", fontSize = 11.sp) },
                        placeholder = { Text("2026-01-01", fontSize = 11.sp) },
                        singleLine = true,
                        colors = appTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = draft.fechaVencHasta,
                        onValueChange = { draft = draft.copy(fechaVencHasta = it) },
                        label = { Text("Hasta", fontSize = 11.sp) },
                        placeholder = { Text("2026-12-31", fontSize = 11.sp) },
                        singleLine = true,
                        colors = appTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Rango Fecha Compra (YYYY-MM-DD)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft.fechaCompraDesde,
                        onValueChange = { draft = draft.copy(fechaCompraDesde = it) },
                        label = { Text("Desde", fontSize = 11.sp) },
                        placeholder = { Text("2026-01-01", fontSize = 11.sp) },
                        singleLine = true,
                        colors = appTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = draft.fechaCompraHasta,
                        onValueChange = { draft = draft.copy(fechaCompraHasta = it) },
                        label = { Text("Hasta", fontSize = 11.sp) },
                        placeholder = { Text("2026-12-31", fontSize = 11.sp) },
                        singleLine = true,
                        colors = appTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(draft) },
                colors = ButtonDefaults.buttonColors(containerColor = BrandSky),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Aplicar", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterChipSection(
    title: String,
    options: List<String>,
    selected: Set<String>,
    labelFormatter: (String) -> String = { it },
    onChange: (Set<String>) -> Unit
) {
    if (options.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { opt ->
                val isSel = opt in selected
                FilterChip(
                    selected = isSel,
                    onClick = {
                        onChange(if (isSel) selected - opt else selected + opt)
                    },
                    label = { Text(labelFormatter(opt), fontSize = 11.sp) },
                    colors = appChipColors(),
                    border = appChipBorder(isSel)
                )
            }
        }
    }
}
