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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.joshua.seguimientotc.data.ApiMeta
import cl.joshua.seguimientotc.data.Cuota
import cl.joshua.seguimientotc.data.DiccionarioItem
import cl.joshua.seguimientotc.data.ManagedUser
import cl.joshua.seguimientotc.data.UpsertUserPayload
import cl.joshua.seguimientotc.data.UserProfile
import cl.joshua.seguimientotc.domain.FinanceCalculator
import cl.joshua.seguimientotc.util.ConnectionCodeHelper

private enum class MoreSubTab(val label: String) {
    CALENDARIO("Calendario"),
    USUARIOS("Usuarios"),
    MANTENEDORES("Mantenedores"),
    CONEXION("Cuenta y Config")
}

@Composable
fun MoreScreen(
    filteredCuotas: List<Cuota>,
    diccionarios: List<DiccionarioItem>,
    usuarios: List<ManagedUser>,
    currentUser: UserProfile,
    meta: ApiMeta?,
    apiUrl: String,
    apiToken: String,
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
    onLogout: () -> Unit,
    onChangePassword: (currentPassword: String, newPassword: String, onDone: (String?) -> Unit) -> Unit,
    onSaveConfig: (String, String) -> Unit,
    onTestConnection: (String, String) -> Unit,
    onSyncNow: () -> Unit,
    onCopiedQuickCode: (String) -> Unit,
    onToggleLocalReadOnly: (Boolean) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onToggleHideAmounts: (Boolean) -> Unit,
    onToggleScreenSecure: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    onUpdateDict: (String, String, String, String, String) -> Unit,
    onRefreshUsers: () -> Unit,
    onUpsertUser: (UpsertUserPayload) -> Unit,
    onDeleteUser: (String) -> Unit
) {
    val visibleTabs = remember(currentUser.isAdmin) {
        if (currentUser.isAdmin) {
            listOf(MoreSubTab.CALENDARIO, MoreSubTab.USUARIOS, MoreSubTab.MANTENEDORES, MoreSubTab.CONEXION)
        } else {
            listOf(MoreSubTab.CALENDARIO, MoreSubTab.CONEXION)
        }
    }
    var activeSub by remember(currentUser.isAdmin) { mutableStateOf(MoreSubTab.CALENDARIO) }
    if (activeSub !in visibleTabs) {
        activeSub = MoreSubTab.CALENDARIO
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPage)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            visibleTabs.forEach { tab ->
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
            MoreSubTab.USUARIOS -> UsersManagementSubView(
                usuarios = usuarios,
                diccionarios = diccionarios,
                currentUserRut = currentUser.rut,
                canEdit = !effectiveReadOnly && !isBusy,
                isBusy = isBusy,
                onRefreshUsers = onRefreshUsers,
                onUpsertUser = onUpsertUser,
                onDeleteUser = onDeleteUser
            )
            MoreSubTab.MANTENEDORES -> MantenedoresSubView(
                diccionarios = diccionarios,
                canEdit = !effectiveReadOnly && !isBusy,
                onUpdateDict = onUpdateDict
            )
            MoreSubTab.CONEXION -> ConnectionConfigSubView(
                currentUser = currentUser,
                meta = meta,
                initialUrl = apiUrl,
                initialToken = apiToken,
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
                onLogout = onLogout,
                onChangePassword = onChangePassword,
                onSaveConfig = onSaveConfig,
                onTestConnection = onTestConnection,
                onSyncNow = onSyncNow,
                onCopiedQuickCode = onCopiedQuickCode,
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
    currentUser: UserProfile,
    meta: ApiMeta?,
    initialUrl: String,
    initialToken: String,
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
    onLogout: () -> Unit,
    onChangePassword: (currentPassword: String, newPassword: String, onDone: (String?) -> Unit) -> Unit,
    onSaveConfig: (String, String) -> Unit,
    onTestConnection: (String, String) -> Unit,
    onSyncNow: () -> Unit,
    onCopiedQuickCode: (String) -> Unit,
    onToggleLocalReadOnly: (Boolean) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onToggleHideAmounts: (Boolean) -> Unit,
    onToggleScreenSecure: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var token by remember(initialToken) { mutableStateOf(initialToken) }
    var showToken by remember { mutableStateOf(false) }
    var showChangePwdDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Sesión activa
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, if (currentUser.isAdmin) StateAbonadoBorder else CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(currentUser.nombre, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
                            Text("RUT / Usuario: ${currentUser.rut}", fontSize = 12.sp, color = TextSecondary)
                        }
                        StatusPill(
                            text = if (currentUser.isAdmin) "ADMIN" else "SOLO CONSULTA",
                            bg = if (currentUser.isAdmin) StateAbonadoBg else StatePagadoBg,
                            fg = if (currentUser.isAdmin) StateAbonadoFg else BrandSky,
                            borderColor = if (currentUser.isAdmin) StateAbonadoBorder else StatePagadoBorder
                        )
                    }
                    Text(
                        text = "Personas visibles: ${currentUser.personasSummary()}",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    OutlinedButton(
                        onClick = { showChangePwdDialog = true },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StatePagadoBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = BrandSky, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cambiar mi Contraseña", color = BrandSky, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onLogout,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StateAtrasadoBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = StateAtrasadoFg, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cerrar Sesión / Cambiar Usuario", color = StateAtrasadoFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Conexión Google Sheets (solo ADMIN puede ver/editar URL, Token y copiar código rápido)
        if (currentUser.isAdmin) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Conexión Google Sheets (Api.gs)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            label = { Text("URL Web App (/exec)") },
                            placeholder = { Text("https://script.google.com/macros/s/.../exec", fontSize = 11.sp) },
                            singleLine = true,
                            colors = appTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = token,
                            onValueChange = { token = it },
                            label = { Text("API_TOKEN") },
                            placeholder = { Text("STC-...", fontSize = 12.sp) },
                            singleLine = true,
                            visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                TextButton(onClick = { showToken = !showToken }) {
                                    Text(if (showToken) "Ocultar" else "Ver", fontSize = 11.sp, color = BrandSky)
                                }
                            },
                            colors = appTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    onSaveConfig(url.trim(), token.trim())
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
                                    onSaveConfig(url.trim(), token.trim())
                                    onSyncNow()
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = BrandSky),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Guardar y Sync", fontSize = 12.sp, color = Color.White)
                            }
                        }

                        if (url.trim().startsWith("https://") && token.trim().isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    val code = ConnectionCodeHelper.encode(url.trim(), token.trim())
                                    clipboard.setText(AnnotatedString(code))
                                    onCopiedQuickCode("Código STC1 copiado. Pégalo en el teléfono del nuevo usuario.")
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = BrandSky, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copiar Código de Conexión Rápida (STC1)", fontSize = 12.sp, color = BrandSky, fontWeight = FontWeight.SemiBold)
                            }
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
                        if (currentUser.isAdmin) {
                            Text(
                                "Registros: ${meta.totalCompras} compras • ${meta.totalCuotas} cuotas • ${meta.totalUsuarios} usuarios",
                                fontSize = 12.sp,
                                color = TextMuted
                            )
                        }
                    }
                }
            }
        }

        // Seguridad y Protección
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Seguridad y Privacidad", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)

                    if (currentUser.isAdmin) {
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
                                onCheckedChange = onToggleLocalReadOnly
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bloqueo con Huella / PIN", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text(
                                if (biometricAvailable) "Solicita huella, rostro o PIN al abrir y al volver tras 15s."
                                else "Dispositivo sin biometría/PIN configurado.",
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                        }
                        Switch(
                            checked = biometricEnabled,
                            enabled = biometricAvailable,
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
                            Text("Bloquea capturas de pantalla y oculta montos en aplicaciones recientes.", fontSize = 11.sp, color = TextMuted)
                        }
                        Switch(
                            checked = screenSecureEnabled,
                            onCheckedChange = onToggleScreenSecure
                        )
                    }
                }
            }
        }

        // Versión y Actualizaciones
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

    if (showChangePwdDialog) {
        ChangeOwnPasswordDialog(
            isBusy = isBusy,
            onDismiss = { showChangePwdDialog = false },
            onSubmit = { cur, next, onError ->
                onChangePassword(cur, next) { err ->
                    if (err == null) {
                        showChangePwdDialog = false
                    } else {
                        onError(err)
                    }
                }
            }
        )
    }
}

@Composable
private fun ChangeOwnPasswordDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (currentPass: String, newPass: String, onError: (String) -> Unit) -> Unit
) {
    var currentPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = CardSurface,
        title = { Text("Cambiar mi Contraseña", fontWeight = FontWeight.Bold, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Actualiza tu clave temporal por una personal. Se guardará cifrada (SHA-256) en Google Sheets.",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = currentPass,
                    onValueChange = { currentPass = it; errorMsg = null },
                    label = { Text("Contraseña actual") },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPass,
                    onValueChange = { newPass = it; errorMsg = null },
                    label = { Text("Nueva contraseña (mín. 4)") },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPass,
                    onValueChange = { confirmPass = it; errorMsg = null },
                    label = { Text("Confirmar nueva contraseña") },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mostrar contraseñas", fontSize = 12.sp, color = TextSecondary)
                    Switch(checked = showPass, onCheckedChange = { showPass = it })
                }
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg!!, fontSize = 12.sp, color = StateAtrasadoFg, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    when {
                        currentPass.isEmpty() -> errorMsg = "Ingresa tu contraseña actual."
                        newPass.trim().length < 4 -> errorMsg = "Mínimo 4 caracteres para la nueva clave."
                        newPass != confirmPass -> errorMsg = "Las contraseñas nuevas no coinciden."
                        newPass == currentPass -> errorMsg = "La nueva contraseña debe ser distinta a la actual."
                        else -> onSubmit(currentPass, newPass) { err -> errorMsg = err }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandSky)
            ) { Text(if (isBusy) "Guardando..." else "Guardar Clave", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancelar", color = TextSecondary) }
        }
    )
}
