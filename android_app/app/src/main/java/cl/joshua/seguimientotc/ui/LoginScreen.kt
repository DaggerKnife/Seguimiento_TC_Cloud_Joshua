package cl.joshua.seguimientotc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.joshua.seguimientotc.util.ConnectionCodeHelper

@Composable
fun LoginScreen(
    initialUrl: String,
    initialToken: String,
    appVersionName: String,
    isBusy: Boolean,
    errorMessage: String?,
    infoMessage: String?,
    onSaveConnection: (String, String) -> Unit,
    onTestConnection: (String, String) -> Unit,
    onLogin: (url: String, token: String, rut: String, pass: String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var token by remember(initialToken) { mutableStateOf(initialToken) }
    var quickCode by remember { mutableStateOf("") }
    var localCodeError by remember { mutableStateOf<String?>(null) }

    val isConfigured = url.trim().startsWith("https://") && token.trim().isNotBlank()
    var showConnectionEditor by remember(isConfigured) { mutableStateOf(!isConfigured) }
    var showManualFields by remember { mutableStateOf(false) }

    var rut by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(BrandNavy, BrandIndigo, BrandSky))
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(Color(0x33FFFFFF)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CreditCard,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Seguimiento TC",
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Text(
                text = "Acceso seguro por RUT y permisos • v$appVersionName",
                fontSize = 12.sp,
                color = Color(0xFFE0F2FE),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = CardSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Iniciar Sesión",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        StatusPill(
                            text = if (isConfigured) "CONECTADO" else "SIN CONEXIÓN",
                            bg = if (isConfigured) StateAbonadoBg else StatePendienteBg,
                            fg = if (isConfigured) StateAbonadoFg else StatePendienteFg,
                            borderColor = if (isConfigured) StateAbonadoBorder else StatePendienteBorder
                        )
                    }

                    if (!showConnectionEditor) {
                        OutlinedTextField(
                            value = rut,
                            onValueChange = { rut = it },
                            label = { Text("RUT o Usuario") },
                            placeholder = { Text("Ej: 19.219.952-2 o admin", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = BrandSky) },
                            singleLine = true,
                            enabled = !isBusy,
                            colors = appTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Contraseña") },
                            leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, tint = BrandSky) },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        tint = TextSecondary
                                    )
                                }
                            },
                            singleLine = true,
                            enabled = !isBusy,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            colors = appTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StateAtrasadoBg,
                                border = BorderStroke(1.dp, StateAtrasadoBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorMessage,
                                    fontSize = 12.sp,
                                    color = StateAtrasadoFg,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (!infoMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StateAbonadoBg,
                                border = BorderStroke(1.dp, StateAbonadoBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = infoMessage,
                                    fontSize = 12.sp,
                                    color = StateAbonadoFg,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Button(
                            onClick = { onLogin(url.trim(), token.trim(), rut.trim(), password) },
                            enabled = !isBusy && rut.isNotBlank() && password.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandSky),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Validando...", color = Color.White, fontWeight = FontWeight.SemiBold)
                            } else {
                                Text("Ingresar", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }

                        HorizontalDivider(color = CardBorder)

                        TextButton(
                            onClick = { showConnectionEditor = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp), tint = TextSecondary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cambiar conexión Google Sheets", fontSize = 12.sp, color = TextSecondary)
                        }
                    } else {
                        Text(
                            text = "Pega el Código de Conexión Rápida (STC1:...) compartido por el administrador o configura URL y Token manualmente.",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )

                        OutlinedTextField(
                            value = quickCode,
                            onValueChange = { quickCode = it; localCodeError = null },
                            label = { Text("Código de conexión rápida (STC1:...)") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        val clipText = clipboard.getText()?.text.orEmpty().trim()
                                        if (clipText.isNotBlank()) {
                                            quickCode = clipText
                                            localCodeError = null
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Pegar", tint = BrandSky)
                                }
                            },
                            colors = appTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (!localCodeError.isNullOrBlank()) {
                            Text(localCodeError!!, fontSize = 11.sp, color = StateAtrasadoFg, fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = {
                                val parsed = ConnectionCodeHelper.decode(quickCode)
                                if (parsed == null) {
                                    localCodeError = "Código inválido. Debe comenzar con STC1:."
                                } else {
                                    url = parsed.url
                                    token = parsed.token
                                    onSaveConnection(parsed.url, parsed.token)
                                    onTestConnection(parsed.url, parsed.token)
                                    showConnectionEditor = false
                                }
                            },
                            enabled = !isBusy && quickCode.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandSky),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Aplicar código rápido", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }

                        TextButton(
                            onClick = { showManualFields = !showManualFields },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (showManualFields) "Ocultar configuración manual" else "Configurar URL (/exec) y API_TOKEN manualmente",
                                fontSize = 12.sp,
                                color = BrandSky
                            )
                        }

                        if (showManualFields) {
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
                                colors = appTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        onSaveConnection(url.trim(), token.trim())
                                        onTestConnection(url.trim(), token.trim())
                                    },
                                    enabled = !isBusy && url.trim().startsWith("https://") && token.isNotBlank(),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Probar", fontSize = 12.sp)
                                }
                                Button(
                                    onClick = {
                                        onSaveConnection(url.trim(), token.trim())
                                        showConnectionEditor = false
                                    },
                                    enabled = !isBusy && url.trim().startsWith("https://") && token.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandSky),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Guardar", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        if (isConfigured) {
                            TextButton(
                                onClick = { showConnectionEditor = false },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Volver al Login", fontSize = 12.sp, color = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
