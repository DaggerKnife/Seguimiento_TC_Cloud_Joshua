package cl.joshua.seguimientotc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.LaunchedEffect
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
import cl.joshua.seguimientotc.data.DiccionarioItem
import cl.joshua.seguimientotc.data.ManagedUser
import cl.joshua.seguimientotc.data.UpsertUserPayload

@Composable
fun UsersManagementSubView(
    usuarios: List<ManagedUser>,
    diccionarios: List<DiccionarioItem>,
    currentUserRut: String,
    canEdit: Boolean,
    isBusy: Boolean,
    onRefreshUsers: () -> Unit,
    onUpsertUser: (UpsertUserPayload) -> Unit,
    onDeleteUser: (String) -> Unit
) {
    var creatingNew by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<ManagedUser?>(null) }
    var deletingUser by remember { mutableStateOf<ManagedUser?>(null) }

    val availablePersonas = remember(diccionarios) {
        diccionarios
            .filter { it.tipo.equals("Persona", ignoreCase = true) }
            .map { it.valor.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }

    LaunchedEffect(Unit) {
        if (usuarios.isEmpty()) {
            onRefreshUsers()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${usuarios.size} usuario(s) registrados",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRefreshUsers, enabled = !isBusy, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Recargar", tint = BrandSky, modifier = Modifier.size(20.dp))
                }
                if (canEdit) {
                    Button(
                        onClick = { creatingNew = true },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = BrandSky),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Nuevo Usuario", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (usuarios.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isBusy) "Cargando usuarios desde Google Sheets..." else "Sin usuarios cargados todavía.",
                    fontSize = 13.sp,
                    color = TextMuted
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(usuarios, key = { it.rut }) { user ->
                    val isSelf = normalizeRutSimple(user.rut) == normalizeRutSimple(currentUserRut)
                    UserCardItem(
                        user = user,
                        isSelf = isSelf,
                        canEdit = canEdit && !isBusy,
                        onEdit = { editingUser = user },
                        onDelete = { deletingUser = user }
                    )
                }
            }
        }
    }

    if (creatingNew) {
        UserFormDialog(
            title = "Nuevo Usuario",
            initialUser = null,
            availablePersonas = availablePersonas,
            isSelf = false,
            onDismiss = { creatingNew = false },
            onSave = { payload ->
                creatingNew = false
                onUpsertUser(payload)
            }
        )
    }

    editingUser?.let { u ->
        val isSelf = normalizeRutSimple(u.rut) == normalizeRutSimple(currentUserRut)
        UserFormDialog(
            title = "Editar Usuario",
            initialUser = u,
            availablePersonas = availablePersonas,
            isSelf = isSelf,
            onDismiss = { editingUser = null },
            onSave = { payload ->
                editingUser = null
                onUpsertUser(payload)
            }
        )
    }

    deletingUser?.let { u ->
        AlertDialog(
            onDismissRequest = { deletingUser = null },
            containerColor = CardSurface,
            title = { Text("Eliminar Usuario", fontWeight = FontWeight.Bold, color = StateAtrasadoFg) },
            text = {
                Text(
                    "¿Seguro que deseas eliminar a '${u.nombre}' (${u.rut}) de la hoja Usuarios?\n\nEsta persona perderá inmediatamente el acceso a la app.",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deletingUser = null
                        onDeleteUser(u.rut)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StateAtrasadoFg)
                ) { Text("Eliminar", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { deletingUser = null }) { Text("Cancelar", color = TextSecondary) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserCardItem(
    user: ManagedUser,
    isSelf: Boolean,
    canEdit: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, if (user.isAdmin) StateAbonadoBorder else CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(user.nombre, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        if (isSelf) {
                            StatusPill("TÚ", StatePagadoBg, BrandSky, StatePagadoBorder)
                        }
                    }
                    Text("RUT / Usuario: ${user.rut}", fontSize = 12.sp, color = TextSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        text = user.rol,
                        bg = if (user.isAdmin) StateAbonadoBg else StateDefaultBg,
                        fg = if (user.isAdmin) StateAbonadoFg else TextSecondary,
                        borderColor = if (user.isAdmin) StateAbonadoBorder else CardBorder
                    )
                    if (!user.isEnabled) {
                        StatusPill("INACTIVO", StateAtrasadoBg, StateAtrasadoFg, StateAtrasadoBorder)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Personas visibles:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextMuted)
                val labels = if (user.isAdmin || user.personasPermitidas.any { it == "*" || it.equals("TODOS", ignoreCase = true) }) {
                    listOf("Todas las personas (*)")
                } else {
                    user.personasPermitidas.ifEmpty { listOf("Sin personas asignadas") }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    labels.forEach { persona ->
                        StatusPill(
                            text = persona,
                            bg = StatePagadoBg,
                            fg = BrandSky,
                            borderColor = StatePagadoBorder
                        )
                    }
                }
            }

            if (user.notas.isNotBlank()) {
                Text(user.notas, fontSize = 11.sp, color = TextMuted)
            }

            if (canEdit) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = BrandSky, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Editar", fontSize = 12.sp, color = BrandSky)
                    }
                    if (!isSelf) {
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Eliminar", tint = StateAtrasadoFg, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserFormDialog(
    title: String,
    initialUser: ManagedUser?,
    availablePersonas: List<String>,
    isSelf: Boolean,
    onDismiss: () -> Unit,
    onSave: (UpsertUserPayload) -> Unit
) {
    val isEdit = initialUser != null
    var rut by remember { mutableStateOf(initialUser?.rut.orEmpty()) }
    var nombre by remember { mutableStateOf(initialUser?.nombre.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var rol by remember { mutableStateOf(initialUser?.rol ?: "CONSULTA") }
    var habilitado by remember { mutableStateOf(initialUser?.isEnabled ?: true) }
    var notas by remember { mutableStateOf(initialUser?.notas.orEmpty()) }

    val initialAll = initialUser?.isAdmin == true ||
        initialUser?.personasPermitidas?.any { it == "*" || it.equals("TODOS", ignoreCase = true) } == true
    var allowAllPersonas by remember { mutableStateOf(initialAll) }
    var selectedPersonas by remember {
        mutableStateOf(
            initialUser?.personasPermitidas
                ?.filterNot { it == "*" || it.equals("TODOS", ignoreCase = true) }
                ?.toSet()
                ?: emptySet()
        )
    }
    var extraPersonasText by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    val allCandidatePersonas = remember(availablePersonas, selectedPersonas) {
        (availablePersonas + selectedPersonas).distinct().sorted()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = { Text(title, fontWeight = FontWeight.Bold, color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = rut,
                    onValueChange = { rut = it; formError = null },
                    label = { Text("RUT o Usuario") },
                    placeholder = { Text("Ej: 11.111.111-1 o admin", fontSize = 12.sp) },
                    singleLine = true,
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it; formError = null },
                    label = { Text("Nombre visible") },
                    placeholder = { Text("Ej: Abuelita, Tía Lore, Joshua", fontSize = 12.sp) },
                    singleLine = true,
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; formError = null },
                    label = { Text(if (isEdit) "Nueva contraseña (opcional)" else "Contraseña") },
                    placeholder = { Text(if (isEdit) "Dejar vacío para mantener la actual" else "Clave de acceso", fontSize = 11.sp) },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPass = !showPass }) {
                            Icon(
                                imageVector = if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = TextSecondary
                            )
                        }
                    },
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Rol de acceso", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("CONSULTA" to "Consulta (Solo Lectura)", "ADMIN" to "Administrador").forEach { (rCode, rLabel) ->
                        val sel = rol == rCode
                        FilterChip(
                            selected = sel,
                            enabled = !(isSelf && rCode != "ADMIN"),
                            onClick = {
                                rol = rCode
                                if (rCode == "ADMIN") allowAllPersonas = true
                            },
                            label = { Text(rLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                            colors = appChipColors(),
                            border = appChipBorder(sel)
                        )
                    }
                }

                Text("Personas que puede ver", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = allowAllPersonas || rol == "ADMIN",
                        enabled = rol != "ADMIN",
                        onCheckedChange = { allowAllPersonas = it }
                    )
                    Text("Todas las personas (*)", fontSize = 12.sp, color = TextPrimary)
                }

                if (!allowAllPersonas && rol != "ADMIN") {
                    if (allCandidatePersonas.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allCandidatePersonas.forEach { persona ->
                                val sel = persona in selectedPersonas
                                FilterChip(
                                    selected = sel,
                                    onClick = {
                                        selectedPersonas = if (sel) selectedPersonas - persona else selectedPersonas + persona
                                        formError = null
                                    },
                                    label = { Text(persona, fontSize = 11.sp) },
                                    colors = appChipColors(),
                                    border = appChipBorder(sel)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = extraPersonasText,
                        onValueChange = { extraPersonasText = it },
                        label = { Text("Otras personas (separadas por coma, opcional)") },
                        placeholder = { Text("Ej: Casa Abuelita, Boda Joshua", fontSize = 11.sp) },
                        singleLine = true,
                        colors = appTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Usuario habilitado", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Switch(
                        checked = habilitado,
                        enabled = !isSelf,
                        onCheckedChange = { habilitado = it }
                    )
                }

                OutlinedTextField(
                    value = notas,
                    onValueChange = { notas = it },
                    label = { Text("Notas (opcional)") },
                    singleLine = true,
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (!formError.isNullOrBlank()) {
                    Text(formError!!, fontSize = 12.sp, color = StateAtrasadoFg, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val extras = extraPersonasText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    val finalPersonas = when {
                        rol == "ADMIN" || allowAllPersonas -> listOf("*")
                        else -> (selectedPersonas + extras).distinct()
                    }
                    when {
                        rut.isBlank() -> formError = "Ingresa el RUT o nombre de usuario."
                        nombre.isBlank() -> formError = "Ingresa el nombre visible."
                        !isEdit && password.isBlank() -> formError = "Ingresa una contraseña para el nuevo usuario."
                        rol != "ADMIN" && finalPersonas.isEmpty() -> formError = "Selecciona al menos una persona permitida."
                        else -> {
                            onSave(
                                UpsertUserPayload(
                                    originalRut = initialUser?.rut.orEmpty(),
                                    rut = rut.trim(),
                                    nombre = nombre.trim(),
                                    password = password,
                                    rol = rol,
                                    personasPermitidas = finalPersonas,
                                    habilitado = if (habilitado) "Si" else "No",
                                    notas = notas.trim()
                                )
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandSky)
            ) { Text("Guardar", color = Color.White, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

private fun normalizeRutSimple(raw: String): String =
    raw.trim().replace(".", "").replace("-", "").replace(" ", "").uppercase()
