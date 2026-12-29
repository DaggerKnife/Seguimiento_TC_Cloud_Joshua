package cl.joshua.seguimientotc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.joshua.seguimientotc.data.Cuota
import cl.joshua.seguimientotc.data.DiccionarioItem
import cl.joshua.seguimientotc.data.GlobalFilter
import cl.joshua.seguimientotc.data.UpdateCuotaPayload
import cl.joshua.seguimientotc.domain.FinanceCalculator

@Composable
fun CuotasScreen(
    allCuotas: List<Cuota>,
    filteredCuotas: List<Cuota>,
    diccionarios: List<DiccionarioItem>,
    filter: GlobalFilter,
    defaultFilter: GlobalFilter,
    effectiveReadOnly: Boolean,
    hideAmounts: Boolean,
    isBusy: Boolean,
    onFilterChange: (GlobalFilter) -> Unit,
    onChangeStatus: (String, String) -> Unit,
    onUpdateCuota: (String, UpdateCuotaPayload) -> Unit,
    onDeleteCuota: (String) -> Unit
) {
    var quickStatus by remember { mutableStateOf("TODOS") }
    var editingCuota by remember { mutableStateOf<Cuota?>(null) }
    var deletingCuota by remember { mutableStateOf<Cuota?>(null) }

    val availableStates = remember(diccionarios) {
        val fromDict = diccionarios
            .filter { it.tipo.equals("Estado", ignoreCase = true) && it.habilitado.equals("Si", ignoreCase = true) }
            .map { it.valor.trim().uppercase() }
            .distinct()
        if (fromDict.isNotEmpty()) fromDict
        else listOf("PENDIENTE", "PAGADO", "ABONADO", "ATRASADO", "FUTURA", "CANCELADO")
    }

    val displayed = remember(filteredCuotas, quickStatus) {
        val base = if (quickStatus == "TODOS") filteredCuotas
        else filteredCuotas.filter { it.estado.equals(quickStatus, ignoreCase = true) }
        base.sortedByDescending { it.fechaVencimiento }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPage)
    ) {
        CompactFilterBar(
            allCuotas = allCuotas,
            filter = filter,
            defaultFilter = defaultFilter,
            onFilterChange = onFilterChange
        )

        // Quick Status Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val pills = listOf("TODOS") + availableStates
            pills.forEach { st ->
                val sel = quickStatus == st
                val stColor = if (st == "TODOS") BrandSky else statusStyleFor(st).fg
                FilterChip(
                    selected = sel,
                    onClick = { quickStatus = st },
                    label = { Text(st, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                    colors = appChipColors(selectedBg = stColor),
                    border = appChipBorder(sel, stColor)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${displayed.size} cuotas encontradas",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextMuted
            )
            Text(
                text = "Suma: ${FinanceCalculator.formatClpDisplay(displayed.filterNot { FinanceCalculator.isLockedStatus(it.estado) }.sumOf { it.monto }, hideAmounts)}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(displayed.take(250), key = { it.idCuota }) { cuota ->
                CuotaCardItem(
                    cuota = cuota,
                    availableStates = availableStates,
                    canEdit = !effectiveReadOnly && !isBusy,
                    hideAmounts = hideAmounts,
                    onQuickStatus = { newSt -> onChangeStatus(cuota.idCuota, newSt) },
                    onEditClick = { editingCuota = cuota },
                    onDeleteClick = { deletingCuota = cuota }
                )
            }
            if (displayed.size > 250) {
                item {
                    Text(
                        text = "Mostrando las primeras 250 cuotas. Usa los filtros para acotar tu búsqueda.",
                        fontSize = 11.sp,
                        color = TextMuted,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }
    }

    editingCuota?.let { q ->
        EditCuotaDialog(
            cuota = q,
            availableStates = availableStates,
            onDismiss = { editingCuota = null },
            onSave = { payload ->
                editingCuota = null
                onUpdateCuota(q.idCuota, payload)
            }
        )
    }

    deletingCuota?.let { q ->
        AlertDialog(
            onDismissRequest = { deletingCuota = null },
            containerColor = CardSurface,
            title = { Text("Eliminar Cuota", fontWeight = FontWeight.Bold, color = StateAtrasadoFg) },
            text = {
                Text(
                    "¿Seguro que deseas eliminar la cuota ${q.numeroCuota}/${q.cuotasTotales} de '${q.nombreTransaccion}' (${FinanceCalculator.formatClp(q.monto)}, vence ${q.fechaVencimiento})?\n\nEsta acción se aplicará directamente en Google Sheets.",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deletingCuota = null
                        onDeleteCuota(q.idCuota)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StateAtrasadoFg)
                ) { Text("Eliminar", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { deletingCuota = null }) { Text("Cancelar", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun CuotaCardItem(
    cuota: Cuota,
    availableStates: List<String>,
    canEdit: Boolean,
    hideAmounts: Boolean,
    onQuickStatus: (String) -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val st = statusStyleFor(cuota.estado)
    val locked = FinanceCalculator.isLockedStatus(cuota.estado)
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = cuota.nombreTransaccion,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${cuota.banco} • ${cuota.comprador} • ${cuota.categoria}",
                        fontSize = 11.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = FinanceCalculator.formatClpDisplay(cuota.monto, hideAmounts),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = st.fg
                    )
                    Text(
                        text = "Cuota ${cuota.numeroCuota}/${cuota.cuotasTotales}",
                        fontSize = 10.sp,
                        color = TextMuted
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Vence: ${cuota.fechaVencimiento}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary
                    )
                    if (cuota.fechaPago.isNotBlank()) {
                        Text(
                            text = "Pagado: ${cuota.fechaPago}",
                            fontSize = 10.sp,
                            color = StateAbonadoFg
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box {
                        Surface(
                            onClick = { if (canEdit && !locked) menuExpanded = true },
                            shape = RoundedCornerShape(10.dp),
                            color = st.bg,
                            border = BorderStroke(1.dp, st.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (locked) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = st.fg, modifier = Modifier.size(12.dp))
                                }
                                Text(
                                    text = cuota.estado,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = st.fg
                                )
                                if (canEdit && !locked) {
                                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = st.fg, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            val opts = if (cuota.estado in availableStates) availableStates else listOf(cuota.estado) + availableStates
                            opts.forEach { stateOpt ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stateOpt,
                                            fontWeight = if (stateOpt == cuota.estado) FontWeight.Bold else FontWeight.Normal,
                                            color = statusStyleFor(stateOpt).fg
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        if (stateOpt != cuota.estado) onQuickStatus(stateOpt)
                                    }
                                )
                            }
                        }
                    }

                    if (canEdit) {
                        IconButton(onClick = onEditClick, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Editar", tint = BrandSky, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDeleteClick, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Eliminar", tint = StateAtrasadoFg, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditCuotaDialog(
    cuota: Cuota,
    availableStates: List<String>,
    onDismiss: () -> Unit,
    onSave: (UpdateCuotaPayload) -> Unit
) {
    var fecha by remember { mutableStateOf(cuota.fechaVencimiento) }
    var montoTxt by remember { mutableStateOf(cuota.monto.toLong().toString()) }
    var estado by remember { mutableStateOf(cuota.estado) }
    var stateDropOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = { Text("Editar Cuota", fontWeight = FontWeight.Bold, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(cuota.nombreTransaccion, fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = fecha,
                    onValueChange = { fecha = it },
                    label = { Text("Fecha Vencimiento (YYYY-MM-DD)") },
                    singleLine = true,
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = montoTxt,
                    onValueChange = { montoTxt = it },
                    label = { Text("Monto ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Box {
                    OutlinedButton(
                        onClick = { stateDropOpen = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Estado: $estado", color = statusStyleFor(estado).fg, fontWeight = FontWeight.Bold)
                    }
                    DropdownMenu(expanded = stateDropOpen, onDismissRequest = { stateDropOpen = false }) {
                        val opts = if (estado in availableStates) availableStates else listOf(estado) + availableStates
                        opts.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st, color = statusStyleFor(st).fg) },
                                onClick = {
                                    estado = st
                                    stateDropOpen = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val m = montoTxt.replace(".", "").replace(",", ".").toDoubleOrNull() ?: cuota.monto
                    onSave(UpdateCuotaPayload(fechaVencimiento = fecha.trim(), monto = m, estado = estado))
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandSky)
            ) { Text("Guardar", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}
