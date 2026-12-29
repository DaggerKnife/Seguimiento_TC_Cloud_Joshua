package cl.joshua.seguimientotc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.joshua.seguimientotc.data.ApiMeta
import cl.joshua.seguimientotc.data.Cuota
import cl.joshua.seguimientotc.data.DiccionarioItem
import cl.joshua.seguimientotc.domain.FinanceCalculator

private enum class MoreSubTab(val label: String) {
    CALENDARIO("Calendario"),
    MANTENEDORES("Mantenedores"),
    CONEXION("Conexión y Config")
}

@Composable
fun MoreScreen(
    filteredCuotas: List<Cuota>,
    diccionarios: List<DiccionarioItem>,
    meta: ApiMeta?,
    apiUrl: String,
    apiToken: String,
    isAdminLoggedIn: Boolean,
    localReadOnly: Boolean,
    effectiveReadOnly: Boolean,
    biometricEnabled: Boolean,
    biometricAvailable: Boolean,
    hideAmounts: Boolean,
    screenSecureEnabled: Boolean,
    appVersionName: String,
    appVersionCode: Int,
    updateStatusText: String,
    hasUpdateAvailable: Boolean,
    isCheckingUpdate: Boolean,
    isBusy: Boolean,
    onRequestAdminLogin: () -> Unit,
    onAdminLogout: () -> Unit,
    onSaveConfig: (String, String) -> Unit,
    onTestConnection: (String, String) -> Unit,
    onSyncNow: () -> Unit,
    onToggleLocalReadOnly: (Boolean) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onToggleHideAmounts: (Boolean) -> Unit,
    onToggleScreenSecure: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    onUpdateDict: (String, String, String, String, String) -> Unit
) {
    val isConfigured = apiUrl.startsWith("https://") && apiToken.isNotBlank()
    var activeSub by remember {
        mutableStateOf(if (!isConfigured) MoreSubTab.CONEXION else MoreSubTab.CALENDARIO)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPage)
    ) {
        // Sub-tab switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MoreSubTab.entries.forEach { tab ->
                val sel = activeSub == tab
                FilterChip(
                    selected = sel,
                    onClick = { activeSub = tab },
                    label = { Text(tab.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    colors = appChipColors(),
                    border = appChipBorder(sel)
                )
            }
        }

        when (activeSub) {
            MoreSubTab.CALENDARIO -> CalendarSubView(filteredCuotas, hideAmounts = hideAmounts)
            MoreSubTab.MANTENEDORES -> MantenedoresSubView(
                diccionarios = diccionarios,
                canEdit = !effectiveReadOnly && !isBusy,
                onUpdateDict = onUpdateDict
            )
            MoreSubTab.CONEXION -> ConnectionConfigSubView(
                meta = meta,
                initialUrl = apiUrl,
                initialToken = apiToken,
                isConfigured = isConfigured,
                isAdminLoggedIn = isAdminLoggedIn,
                localReadOnly = localReadOnly,
                biometricEnabled = biometricEnabled,
                biometricAvailable = biometricAvailable,
                hideAmounts = hideAmounts,
                screenSecureEnabled = screenSecureEnabled,
                appVersionName = appVersionName,
                appVersionCode = appVersionCode,
                updateStatusText = updateStatusText,
                hasUpdateAvailable = hasUpdateAvailable,
                isCheckingUpdate = isCheckingUpdate,
                isBusy = isBusy,
                onRequestAdminLogin = onRequestAdminLogin,
                onAdminLogout = onAdminLogout,
                onSaveConfig = onSaveConfig,
                onTestConnection = onTestConnection,
                onSyncNow = onSyncNow,
                onToggleLocalReadOnly = onToggleLocalReadOnly,
                onToggleBiometric = onToggleBiometric,
                onToggleHideAmounts = onToggleHideAmounts,
                onToggleScreenSecure = onToggleScreenSecure,
                onCheckUpdate = onCheckUpdate
            )
        }
    }
}

@Composable
private fun CalendarSubView(filteredCuotas: List<Cuota>, hideAmounts: Boolean) {
    val (months, byPersona) = remember(filteredCuotas) {
        FinanceCalculator.buildCalendarByPersona(filteredCuotas, maxMonths = 12)
    }

    if (byPersona.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Sin datos para el calendario", color = TextMuted, fontSize = 14.sp)
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(byPersona.entries.toList(), key = { it.key }) { (persona, monthMap) ->
            val totalPersona = monthMap.values.sumOf { it.total }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(persona, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                        Text(FinanceCalculator.formatClpDisplay(totalPersona, hideAmounts), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = BrandSky)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        months.forEach { m ->
                            val cell = monthMap[m]
                            if (cell != null && cell.total > 0.0) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SurfaceMuted,
                                    border = BorderStroke(1.dp, CardBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(FinanceCalculator.formatMonthLabel(m), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                        Text(FinanceCalculator.formatClpDisplay(cell.total, hideAmounts), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                                        if (cell.paid > 0) Text("Pag: ${FinanceCalculator.formatClpDisplay(cell.paid, hideAmounts)}", fontSize = 10.sp, color = StateAbonadoFg)
                                        if (cell.pending > 0) Text("Pen: ${FinanceCalculator.formatClpDisplay(cell.pending, hideAmounts)}", fontSize = 10.sp, color = StatePendienteFg)
                                        if (cell.late > 0) Text("Atr: ${FinanceCalculator.formatClpDisplay(cell.late, hideAmounts)}", fontSize = 10.sp, color = StateAtrasadoFg)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MantenedoresSubView(
    diccionarios: List<DiccionarioItem>,
    canEdit: Boolean,
    onUpdateDict: (String, String, String, String, String) -> Unit
) {
    val tipos = listOf("Banco", "Persona", "Categoria", "Sub Categoria Hogar", "Estado")
    var selectedTipo by remember { mutableStateOf("Banco") }
    var editingItem by remember { mutableStateOf<DiccionarioItem?>(null) }
    var creatingNew by remember { mutableStateOf(false) }

    val items = remember(diccionarios, selectedTipo) {
        diccionarios.filter { it.tipo.equals(selectedTipo, ignoreCase = true) }.sortedBy { it.valor }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tipos.forEach { t ->
                val sel = selectedTipo == t
                FilterChip(
                    selected = sel,
                    onClick = { selectedTipo = t },
                    label = { Text(t, fontSize = 11.sp) },
                    colors = appChipColors(),
                    border = appChipBorder(sel)
                )
            }
        }

        if (canEdit) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = { creatingNew = true },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandSky),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Agregar $selectedTipo", fontSize = 12.sp, color = Color.White)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.valor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text("Estado: ${item.habilitado}", fontSize = 11.sp, color = TextMuted)
                        }
                        if (canEdit) {
                            Row {
                                IconButton(onClick = { editingItem = item }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Editar", tint = BrandSky, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onUpdateDict(item.id, item.tipo, "DELETE", item.habilitado, item.icono) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Eliminar", tint = StateAtrasadoFg, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (creatingNew) {
        DictEditDialog(
            title = "Nuevo $selectedTipo",
            initialValor = "",
            initialIcono = "",
            onDismiss = { creatingNew = false },
            onSave = { valor, icono ->
                creatingNew = false
                onUpdateDict("", selectedTipo, valor, "Si", icono)
            }
        )
    }

    editingItem?.let { item ->
        DictEditDialog(
            title = "Editar ${item.tipo}",
            initialValor = item.valor,
            initialIcono = item.icono,
            onDismiss = { editingItem = null },
            onSave = { valor, icono ->
                editingItem = null
                onUpdateDict(item.id, item.tipo, valor, item.habilitado, icono)
            }
        )
    }
}

@Composable
private fun DictEditDialog(
    title: String,
    initialValor: String,
    initialIcono: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var valor by remember { mutableStateOf(initialValor) }
    var icono by remember { mutableStateOf(initialIcono) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = { Text(title, fontWeight = FontWeight.Bold, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = valor,
                    onValueChange = { valor = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = icono,
                    onValueChange = { icono = it },
                    label = { Text("URL Logo / Emoji (opcional)") },
                    singleLine = true,
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (valor.isNotBlank()) onSave(valor.trim(), icono.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = BrandSky)
            ) { Text("Guardar", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@Composable
private fun ConnectionConfigSubView(
    meta: ApiMeta?,
    initialUrl: String,
    initialToken: String,
    isConfigured: Boolean,
    isAdminLoggedIn: Boolean,
    localReadOnly: Boolean,
    biometricEnabled: Boolean,
    biometricAvailable: Boolean,
    hideAmounts: Boolean,
    screenSecureEnabled: Boolean,
    appVersionName: String,
    appVersionCode: Int,
    updateStatusText: String,
    hasUpdateAvailable: Boolean,
    isCheckingUpdate: Boolean,
    isBusy: Boolean,
    onRequestAdminLogin: () -> Unit,
    onAdminLogout: () -> Unit,
    onSaveConfig: (String, String) -> Unit,
    onTestConnection: (String, String) -> Unit,
    onSyncNow: () -> Unit,
    onToggleLocalReadOnly: (Boolean) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onToggleHideAmounts: (Boolean) -> Unit,
    onToggleScreenSecure: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit
) {
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var token by remember(initialToken) { mutableStateOf(initialToken) }
    var showToken by remember { mutableStateOf(false) }
    val canEditConnection = !isConfigured || isAdminLoggedIn

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, if (isAdminLoggedIn) StateAbonadoBorder else CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Acceso Administrativo", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                        StatusPill(
                            text = if (isAdminLoggedIn) "SESIÓN ACTIVA" else "SOLO CONSULTA",
                            bg = if (isAdminLoggedIn) StateAbonadoBg else StateDefaultBg,
                            fg = if (isAdminLoggedIn) StateAbonadoFg else TextSecondary,
                            borderColor = if (isAdminLoggedIn) StateAbonadoBorder else CardBorder
                        )
                    }
                    Text(
                        text = if (isAdminLoggedIn) {
                            "Tienes permisos para registrar compras, editar cuotas, gestionar mantenedores y cambiar ajustes."
                        } else {
                            "La app inicia en modo Solo Consulta para evitar que otros usuarios modifiquen tus datos. Inicia sesión como administrador para habilitar cambios."
                        },
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    if (isAdminLoggedIn) {
                        OutlinedButton(
                            onClick = onAdminLogout,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, StateAtrasadoBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cerrar Sesión Admin (volver a Solo Consulta)", color = StateAtrasadoFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Button(
                            onClick = onRequestAdminLogin,
                            colors = ButtonDefaults.buttonColors(containerColor = BrandSky),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Iniciar Sesión Administrativo", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Conexión Google Sheets (Api.gs)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                    Text(
                        if (canEditConnection) "Conecta primero tu copia Staging para probar sin riesgo. Luego podrás cambiar URL y Token a Producción."
                        else "La conexión ya está configurada. Inicia sesión como administrador para modificar URL o Token.",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        enabled = canEditConnection,
                        label = { Text("URL Web App (/exec)") },
                        placeholder = { Text("https://script.google.com/macros/s/.../exec", fontSize = 11.sp) },
                        singleLine = true,
                        colors = appTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        enabled = canEditConnection,
                        label = { Text("API_TOKEN") },
                        placeholder = { Text("STC-...", fontSize = 12.sp) },
                        singleLine = true,
                        visualTransformation = if (showToken && canEditConnection) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            if (canEditConnection) {
                                TextButton(onClick = { showToken = !showToken }) {
                                    Text(if (showToken) "Ocultar" else "Ver", fontSize = 11.sp, color = BrandSky)
                                }
                            }
                        },
                        colors = appTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                if (canEditConnection) onSaveConfig(url.trim(), token.trim())
                                onTestConnection(url.trim(), token.trim())
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Probar", fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                if (canEditConnection) onSaveConfig(url.trim(), token.trim())
                                onSyncNow()
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = BrandSky),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (canEditConnection) "Guardar y Sync" else "Sincronizar", fontSize = 12.sp, color = Color.White)
                        }
                    }
                }
            }
        }

        if (meta != null && meta.sheetName.isNotBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Diagnóstico de Planilla Enlazada", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                        Text("Planilla: ${meta.sheetName} (...${meta.sheetIdSuffix})", fontSize = 12.sp, color = TextSecondary)
                        Text("Entorno: ${meta.env} • API v${meta.apiVersion}", fontSize = 12.sp, color = TextSecondary)
                        Text(
                            "Servidor Solo Lectura: ${if (meta.readOnly) "SÍ (protegido)" else "NO (escritura habilitada)"}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (meta.readOnly) BrandSky else StateAbonadoFg
                        )
                        Text(
                            "Registros: ${meta.totalCompras} compras • ${meta.totalCuotas} cuotas • ${meta.totalDiccionarios} diccionarios",
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Seguridad y Protección", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Modo Solo Lectura (App)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text("Oculta botones de crear, editar y eliminar en esta app para evitar cambios accidentales.", fontSize = 11.sp, color = TextMuted)
                        }
                        Switch(
                            checked = localReadOnly,
                            enabled = isAdminLoggedIn,
                            onCheckedChange = onToggleLocalReadOnly
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bloqueo con Huella / PIN", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text(
                                if (biometricAvailable) "Solicita huella, rostro o PIN al abrir y al volver tras 15s (cierra sesión Admin)."
                                else "Dispositivo sin biometría/PIN configurado.",
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                        }
                        Switch(
                            checked = biometricEnabled,
                            enabled = biometricAvailable && isAdminLoggedIn,
                            onCheckedChange = onToggleBiometric
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ocultar Montos ($ ••••••)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text("Enmascara todos los valores de dinero. También puedes alternarlo con el ícono de ojo arriba.", fontSize = 11.sp, color = TextMuted)
                        }
                        Switch(
                            checked = hideAmounts,
                            onCheckedChange = onToggleHideAmounts
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Proteger Pantalla (Apps Recientes)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text("Bloquea capturas de pantalla y oculta los montos en la vista de aplicaciones recientes.", fontSize = 11.sp, color = TextMuted)
                        }
                        Switch(
                            checked = screenSecureEnabled,
                            enabled = isAdminLoggedIn,
                            onCheckedChange = onToggleScreenSecure
                        )
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, if (hasUpdateAvailable) BrandSky else CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Versión y Actualizaciones", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                        StatusPill(
                            text = if (hasUpdateAvailable) "NUEVA VERSIÓN" else "v$appVersionName",
                            bg = if (hasUpdateAvailable) StatePendienteBg else StatePagadoBg,
                            fg = if (hasUpdateAvailable) StatePendienteFg else BrandSky,
                            borderColor = if (hasUpdateAvailable) StatePendienteBorder else StatePagadoBorder
                        )
                    }
                    Text(
                        text = "Instalada: Seguimiento TC v$appVersionName (build $appVersionCode)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(
                        text = updateStatusText,
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                    Button(
                        onClick = onCheckUpdate,
                        enabled = !isCheckingUpdate,
                        colors = ButtonDefaults.buttonColors(containerColor = BrandSky),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                isCheckingUpdate -> "Consultando GitHub Releases..."
                                hasUpdateAvailable -> "Ver e Instalar Actualización"
                                else -> "Buscar Actualizaciones en GitHub"
                            },
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
