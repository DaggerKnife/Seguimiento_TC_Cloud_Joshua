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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import cl.joshua.seguimientotc.data.Compra
import cl.joshua.seguimientotc.data.CreateCompraPayload
import cl.joshua.seguimientotc.data.Cuota
import cl.joshua.seguimientotc.data.DiccionarioItem
import cl.joshua.seguimientotc.data.GlobalFilter
import cl.joshua.seguimientotc.data.UpdateCompraPayload
import cl.joshua.seguimientotc.domain.FinanceCalculator
import java.time.LocalDate
import java.util.Locale
import kotlin.math.floor

@Composable
fun ComprasScreen(
    compras: List<Compra>,
    allCuotas: List<Cuota>,
    diccionarios: List<DiccionarioItem>,
    filter: GlobalFilter,
    defaultFilter: GlobalFilter,
    effectiveReadOnly: Boolean,
    hideAmounts: Boolean,
    isBusy: Boolean,
    onFilterChange: (GlobalFilter) -> Unit,
    onCreateCompra: (CreateCompraPayload) -> Unit,
    onCreateSplitCompra: (List<CreateCompraPayload>) -> Unit,
    onUpdateCompra: (String, UpdateCompraPayload) -> Unit,
    onDeleteCompra: (String) -> Unit,
    onImportarMasivo: () -> Unit
) {
    var showNewDialog by remember { mutableStateOf(false) }
    var showBulkImportDialog by remember { mutableStateOf(false) }
    var editingCompra by remember { mutableStateOf<Compra?>(null) }
    var deletingCompra by remember { mutableStateOf<Compra?>(null) }

    val filtered = remember(compras) {
        compras.sortedByDescending { it.fecha }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPage)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            CompactFilterBar(
                allCuotas = allCuotas,
                filter = filter,
                defaultFilter = defaultFilter,
                onFilterChange = onFilterChange
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${filtered.size} compras en el filtro", fontSize = 12.sp, color = TextMuted, fontWeight = FontWeight.SemiBold)
                if (effectiveReadOnly) {
                    StatusPill("SOLO CONSULTA", StatePagadoBg, BrandSky, StatePagadoBorder)
                } else if (!isBusy) {
                    Surface(
                        onClick = { showBulkImportDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        color = StateAbonadoBg,
                        border = BorderStroke(1.dp, StateAbonadoBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.UploadFile,
                                contentDescription = "Importar Masivo",
                                tint = StateAbonadoFg,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Importar Masivo",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = StateAbonadoFg
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered.take(200), key = { it.idCompra }) { compra ->
                    CompraCardItem(
                        compra = compra,
                        canEdit = !effectiveReadOnly && !isBusy,
                        hideAmounts = hideAmounts,
                        onEdit = { editingCompra = compra },
                        onDelete = { deletingCompra = compra }
                    )
                }
            }
        }

        if (!effectiveReadOnly && !isBusy) {
            FloatingActionButton(
                onClick = { showNewDialog = true },
                containerColor = BrandSky,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 20.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Nueva Compra")
            }
        }
    }

    if (showBulkImportDialog) {
        AlertDialog(
            onDismissRequest = { showBulkImportDialog = false },
            containerColor = CardSurface,
            title = { Text("Importación Masiva (Excel)", fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = {
                Text(
                    "Pega tus compras masivas desde Excel en la pestaña 'Importador_Masivo' de tu Google Sheets y luego presiona el botón de abajo.\n\nSi la pestaña no existe todavía, se creará automáticamente con las columnas requeridas.",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBulkImportDialog = false
                        onImportarMasivo()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StateAbonadoFg)
                ) { Text("Preparar / Importar", color = Color.White, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showBulkImportDialog = false }) { Text("Cancelar", color = TextSecondary) }
            }
        )
    }

    if (showNewDialog) {
        NewCompraDialog(
            diccionarios = diccionarios,
            onDismiss = { showNewDialog = false },
            onSubmitSingle = {
                showNewDialog = false
                onCreateCompra(it)
            },
            onSubmitSplit = {
                showNewDialog = false
                onCreateSplitCompra(it)
            }
        )
    }

    editingCompra?.let { c ->
        EditCompraDialog(
            compra = c,
            diccionarios = diccionarios,
            onDismiss = { editingCompra = null },
            onSave = { payload ->
                editingCompra = null
                onUpdateCompra(c.idCompra, payload)
            }
        )
    }

    deletingCompra?.let { c ->
        val relatedCount = allCuotas.count { FinanceCalculator.normalizeId(it.idCompra) == FinanceCalculator.normalizeId(c.idCompra) }
        AlertDialog(
            onDismissRequest = { deletingCompra = null },
            containerColor = CardSurface,
            title = { Text("Eliminar Compra", fontWeight = FontWeight.Bold, color = StateAtrasadoFg) },
            text = {
                Text(
                    "Se eliminará '${c.nombre}' (${FinanceCalculator.formatClp(c.montoTotal)}) junto con sus $relatedCount cuota(s) asociadas en Google Sheets.\n\nEsta acción no se puede deshacer.",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deletingCompra = null
                        onDeleteCompra(c.idCompra)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StateAtrasadoFg)
                ) { Text("Eliminar todo", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { deletingCompra = null }) { Text("Cancelar", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun CompraCardItem(
    compra: Compra,
    canEdit: Boolean,
    hideAmounts: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = compra.nombre,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${compra.fecha} • ${compra.banco} • ${compra.comprador}",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = FinanceCalculator.formatClpDisplay(compra.montoTotal, hideAmounts),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary
                    )
                    Text(
                        text = "${compra.cuotasTotales}x ${FinanceCalculator.formatClpDisplay(compra.montoCuota, hideAmounts)}",
                        fontSize = 11.sp,
                        color = BrandSky,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(compra.categoria.ifBlank { "General" }, SurfaceMuted, TextSecondary, CardBorder)
                    if (compra.subCategoria.isNotBlank()) {
                        StatusPill(compra.subCategoria, StatePagadoBg, BrandSky, StatePagadoBorder)
                    }
                    if (compra.mesesGracia > 0) {
                        StatusPill("${compra.mesesGracia}m gracia", StatePendienteBg, StatePendienteFg, StatePendienteBorder)
                    }
                }
                if (canEdit) {
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Editar", tint = BrandSky, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Eliminar", tint = StateAtrasadoFg, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewCompraDialog(
    diccionarios: List<DiccionarioItem>,
    onDismiss: () -> Unit,
    onSubmitSingle: (CreateCompraPayload) -> Unit,
    onSubmitSplit: (List<CreateCompraPayload>) -> Unit
) {
    val bancos = remember(diccionarios) { diccionarios.filter { it.tipo.equals("Banco", true) && it.habilitado.equals("Si", true) }.sortedBy { it.valor } }
    val personas = remember(diccionarios) { diccionarios.filter { it.tipo.equals("Persona", true) && it.habilitado.equals("Si", true) }.sortedBy { it.valor } }
    val categorias = remember(diccionarios) { diccionarios.filter { it.tipo.equals("Categoria", true) && it.habilitado.equals("Si", true) }.sortedBy { it.valor } }
    val subCategorias = remember(diccionarios) { diccionarios.filter { it.tipo.equals("Sub Categoria Hogar", true) && it.habilitado.equals("Si", true) }.sortedBy { it.valor } }

    var nombre by remember { mutableStateOf("") }
    var montoTxt by remember { mutableStateOf("") }
    var cuotasTxt by remember { mutableStateOf("1") }
    var graciaTxt by remember { mutableStateOf("0") }
    var fecha by remember { mutableStateOf(LocalDate.now().toString()) }

    var selectedBanco by remember { mutableStateOf(bancos.firstOrNull()) }
    var selectedPersona by remember { mutableStateOf(personas.firstOrNull()) }
    var selectedCategoria by remember { mutableStateOf(categorias.firstOrNull()) }
    var selectedSubCat by remember { mutableStateOf<DiccionarioItem?>(null) }

    var pagoDividido by remember { mutableStateOf(false) }
    var splitCount by remember { mutableStateOf(2) }
    val splitPersonas = remember { mutableStateListOf<DiccionarioItem?>().apply { repeat(6) { add(personas.getOrNull(it % personas.size.coerceAtLeast(1))) } } }
    val splitMontos = remember { mutableStateListOf("", "", "", "", "", "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val showSubCat = remember(selectedCategoria) {
        val txt = selectedCategoria?.valor?.lowercase(Locale.ROOT).orEmpty()
        txt.contains("hogar") || txt.contains("cuenta")
    }

    val montoVal = montoTxt.replace(".", "").replace(",", ".").toDoubleOrNull() ?: 0.0
    val cuotasVal = if (pagoDividido) 1 else (cuotasTxt.toIntOrNull() ?: 1).coerceIn(1, 72)
    val graciaVal = (graciaTxt.toIntOrNull() ?: 0).coerceAtLeast(0)

    fun recalcSplit(total: Double, cnt: Int) {
        val portion = floor(total / cnt.coerceAtLeast(2))
        for (i in 0 until cnt) {
            val v = if (i == cnt - 1) (total - portion * (cnt - 1)) else portion
            splitMontos[i] = if (total > 0) v.toLong().toString() else ""
        }
    }

    val previews = remember(fecha, montoVal, cuotasVal, graciaVal, pagoDividido) {
        if (pagoDividido) emptyList()
        else FinanceCalculator.previewInstallments(fecha, montoVal, cuotasVal, graciaVal)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = { Text("Registrar Nueva Compra", fontWeight = FontWeight.Bold, color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre / Comercio") },
                    singleLine = true,
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = montoTxt,
                        onValueChange = {
                            montoTxt = it
                            if (pagoDividido) {
                                val t = it.replace(".", "").replace(",", ".").toDoubleOrNull() ?: 0.0
                                recalcSplit(t, splitCount)
                            }
                        },
                        label = { Text("Monto Total") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = appTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = if (pagoDividido) "1" else cuotasTxt,
                        onValueChange = { cuotasTxt = it },
                        enabled = !pagoDividido,
                        label = { Text("Cuotas") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = appTextFieldColors(),
                        modifier = Modifier.width(88.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fecha,
                        onValueChange = { fecha = it },
                        label = { Text("Fecha (YYYY-MM-DD)") },
                        singleLine = true,
                        colors = appTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = graciaTxt,
                        onValueChange = { graciaTxt = it },
                        label = { Text("Gracia") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = appTextFieldColors(),
                        modifier = Modifier.width(88.dp)
                    )
                }

                DictSelectorDropdown("Banco / Tarjeta", bancos, selectedBanco) { selectedBanco = it }
                DictSelectorDropdown("Categoría", categorias, selectedCategoria) {
                    selectedCategoria = it
                    selectedSubCat = null
                }
                if (showSubCat && subCategorias.isNotEmpty()) {
                    DictSelectorDropdown("Sub Categoría Hogar", subCategorias, selectedSubCat) { selectedSubCat = it }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = pagoDividido,
                        onCheckedChange = { checked ->
                            pagoDividido = checked
                            if (checked) {
                                cuotasTxt = "1"
                                recalcSplit(montoVal, splitCount)
                            }
                        }
                    )
                    Text("Pago Dividido (2–6 personas, 1 cuota)", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                }

                if (!pagoDividido) {
                    DictSelectorDropdown("Persona / Comprador", personas, selectedPersona) { selectedPersona = it }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceMuted,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Dividir entre:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    (2..6).forEach { n ->
                                        Surface(
                                            onClick = {
                                                splitCount = n
                                                recalcSplit(montoVal, n)
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (splitCount == n) BrandSky else CardSurface,
                                            border = BorderStroke(1.dp, if (splitCount == n) BrandSky else CardBorder)
                                        ) {
                                            Text(
                                                text = "$n",
                                                color = if (splitCount == n) Color.White else TextPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            for (i in 0 until splitCount) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        DictSelectorDropdown("Persona ${i + 1}", personas, splitPersonas[i]) { splitPersonas[i] = it }
                                    }
                                    OutlinedTextField(
                                        value = splitMontos[i],
                                        onValueChange = { splitMontos[i] = it },
                                        label = { Text("Monto") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        colors = appTextFieldColors(),
                                        modifier = Modifier.width(108.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Live installment preview
                if (previews.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatePagadoBg,
                        border = BorderStroke(1.dp, StatePagadoBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Previsualización de Cuotas (${previews.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BrandSkyDark)
                            previews.take(6).forEach { p ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Cuota ${p.numeroCuota} • ${p.fechaVencimiento}", fontSize = 11.sp, color = TextPrimary)
                                    Text(FinanceCalculator.formatClp(p.monto), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BrandSkyDark)
                                }
                            }
                            if (previews.size > 6) {
                                Text("... y ${previews.size - 6} cuotas más hasta ${previews.last().fechaVencimiento}", fontSize = 10.sp, color = TextSecondary)
                            }
                        }
                    }
                }

                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg!!, fontSize = 12.sp, color = StateAtrasadoFg, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (nombre.isBlank() || montoVal <= 0.0) {
                        errorMsg = "Ingresa un nombre y un monto válido."
                        return@Button
                    }
                    if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(fecha.trim())) {
                        errorMsg = "Usa fecha formato YYYY-MM-DD."
                        return@Button
                    }
                    val bancoId = selectedBanco?.id ?: ""
                    val catId = selectedCategoria?.id ?: ""
                    val subId = if (showSubCat) selectedSubCat?.id ?: "" else ""

                    if (pagoDividido) {
                        val parts = (0 until splitCount).map { splitMontos[it].replace(".", "").replace(",", ".").toDoubleOrNull() ?: 0.0 }
                        if (!FinanceCalculator.validateSplitTotal(montoVal, parts)) {
                            errorMsg = "La suma de los montos divididos debe igualar el monto total (±$1)."
                            return@Button
                        }
                        val payloads = (0 until splitCount).map { idx ->
                            CreateCompraPayload(
                                nombre = nombre.trim(),
                                monto = parts[idx],
                                cuotas = 1,
                                gracia = graciaVal,
                                bancoId = bancoId,
                                compradorId = splitPersonas[idx]?.id ?: "",
                                categoriaId = catId,
                                subcategoriaId = subId,
                                fecha = fecha.trim()
                            )
                        }
                        onSubmitSplit(payloads)
                    } else {
                        onSubmitSingle(
                            CreateCompraPayload(
                                nombre = nombre.trim(),
                                monto = montoVal,
                                cuotas = cuotasVal,
                                gracia = graciaVal,
                                bancoId = bancoId,
                                compradorId = selectedPersona?.id ?: "",
                                categoriaId = catId,
                                subcategoriaId = subId,
                                fecha = fecha.trim()
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandSky)
            ) { Text("Guardar", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@Composable
private fun EditCompraDialog(
    compra: Compra,
    diccionarios: List<DiccionarioItem>,
    onDismiss: () -> Unit,
    onSave: (UpdateCompraPayload) -> Unit
) {
    val bancos = remember(diccionarios) { diccionarios.filter { it.tipo.equals("Banco", true) }.sortedBy { it.valor } }
    val personas = remember(diccionarios) { diccionarios.filter { it.tipo.equals("Persona", true) }.sortedBy { it.valor } }
    val categorias = remember(diccionarios) { diccionarios.filter { it.tipo.equals("Categoria", true) }.sortedBy { it.valor } }
    val subCategorias = remember(diccionarios) { diccionarios.filter { it.tipo.equals("Sub Categoria Hogar", true) }.sortedBy { it.valor } }

    var nombre by remember { mutableStateOf(compra.nombre) }
    var fecha by remember { mutableStateOf(compra.fecha) }
    var montoTxt by remember { mutableStateOf(compra.montoTotal.toLong().toString()) }
    var graciaTxt by remember { mutableStateOf(compra.mesesGracia.toString()) }

    var selBanco by remember { mutableStateOf(bancos.firstOrNull { it.valor.equals(compra.banco, true) }) }
    var selPersona by remember { mutableStateOf(personas.firstOrNull { it.valor.equals(compra.comprador, true) }) }
    var selCat by remember { mutableStateOf(categorias.firstOrNull { it.valor.equals(compra.categoria, true) }) }
    var selSub by remember { mutableStateOf(subCategorias.firstOrNull { it.valor.equals(compra.subCategoria, true) }) }

    val showSub = remember(selCat) {
        val txt = selCat?.valor?.lowercase(Locale.ROOT).orEmpty()
        txt.contains("hogar") || txt.contains("cuenta")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = { Text("Editar Compra", fontWeight = FontWeight.Bold, color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = nombre, onValueChange = { nombre = it }, label = { Text("Nombre") }, singleLine = true, colors = appTextFieldColors(), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = fecha, onValueChange = { fecha = it }, label = { Text("Fecha") }, singleLine = true, colors = appTextFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = graciaTxt, onValueChange = { graciaTxt = it }, label = { Text("Gracia") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, colors = appTextFieldColors(), modifier = Modifier.width(88.dp))
                }
                OutlinedTextField(value = montoTxt, onValueChange = { montoTxt = it }, label = { Text("Monto Total") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, colors = appTextFieldColors(), modifier = Modifier.fillMaxWidth())
                DictSelectorDropdown("Banco", bancos, selBanco) { selBanco = it }
                DictSelectorDropdown("Comprador", personas, selPersona) { selPersona = it }
                DictSelectorDropdown("Categoría", categorias, selCat) { selCat = it }
                if (showSub && subCategorias.isNotEmpty()) {
                    DictSelectorDropdown("Sub Categoría", subCategorias, selSub) { selSub = it }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val m = montoTxt.replace(".", "").replace(",", ".").toDoubleOrNull() ?: compra.montoTotal
                    val g = graciaTxt.toIntOrNull() ?: compra.mesesGracia
                    onSave(
                        UpdateCompraPayload(
                            nombre = nombre.trim(),
                            fecha = fecha.trim(),
                            monto = m,
                            gracia = g,
                            bancoId = selBanco?.id ?: FinanceCalculator.resolveDictionaryId(diccionarios, "Banco", compra.banco),
                            compradorId = selPersona?.id ?: FinanceCalculator.resolveDictionaryId(diccionarios, "Persona", compra.comprador),
                            categoriaId = selCat?.id ?: FinanceCalculator.resolveDictionaryId(diccionarios, "Categoria", compra.categoria),
                            subcategoriaId = if (showSub) selSub?.id ?: "" else ""
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandSky)
            ) { Text("Guardar", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@Composable
private fun DictSelectorDropdown(
    label: String,
    items: List<DiccionarioItem>,
    selected: DiccionarioItem?,
    onSelect: (DiccionarioItem) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, BorderStrong),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "$label: ${selected?.valor ?: "(Seleccionar)"}",
                color = TextPrimary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.valor, fontSize = 13.sp) },
                    onClick = {
                        expanded = false
                        onSelect(item)
                    }
                )
            }
        }
    }
}
