package cl.joshua.seguimientotc

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditOff
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import cl.joshua.seguimientotc.data.AppSnapshot
import cl.joshua.seguimientotc.data.GlobalFilter
import cl.joshua.seguimientotc.data.LocalCacheDb
import cl.joshua.seguimientotc.data.ManagedUser
import cl.joshua.seguimientotc.data.SheetsApiClient
import cl.joshua.seguimientotc.data.SheetsApiException
import cl.joshua.seguimientotc.data.UserProfile
import cl.joshua.seguimientotc.domain.FinanceCalculator
import cl.joshua.seguimientotc.ui.AppLightColors
import cl.joshua.seguimientotc.ui.BgPage
import cl.joshua.seguimientotc.ui.BiometricLockScreen
import cl.joshua.seguimientotc.ui.BrandSky
import cl.joshua.seguimientotc.ui.CardBorder
import cl.joshua.seguimientotc.ui.CardSurface
import cl.joshua.seguimientotc.ui.ComprasScreen
import cl.joshua.seguimientotc.ui.CuotasScreen
import cl.joshua.seguimientotc.ui.DashboardScreen
import cl.joshua.seguimientotc.ui.LoginScreen
import cl.joshua.seguimientotc.ui.MoreScreen
import cl.joshua.seguimientotc.ui.ShareSummaryDialog
import cl.joshua.seguimientotc.ui.StateAbonadoBg
import cl.joshua.seguimientotc.ui.StateAbonadoBorder
import cl.joshua.seguimientotc.ui.StateAbonadoFg
import cl.joshua.seguimientotc.ui.StateAtrasadoFg
import cl.joshua.seguimientotc.ui.StatePagadoBg
import cl.joshua.seguimientotc.ui.StatePagadoBorder
import cl.joshua.seguimientotc.ui.TextMuted
import cl.joshua.seguimientotc.ui.TextPrimary
import cl.joshua.seguimientotc.ui.TextSecondary
import cl.joshua.seguimientotc.ui.UpdateAvailableDialog
import cl.joshua.seguimientotc.util.BiometricHelper
import cl.joshua.seguimientotc.util.GeneratedSummaryImage
import cl.joshua.seguimientotc.util.PrefsHelper
import cl.joshua.seguimientotc.util.ReleaseManifest
import cl.joshua.seguimientotc.util.SummaryImageGenerator
import cl.joshua.seguimientotc.util.UpdateCheckResult
import cl.joshua.seguimientotc.util.UpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class MainTab(val label: String, val icon: ImageVector) {
    RESUMEN("Resumen", Icons.Rounded.Dashboard),
    CUOTAS("Cuotas", Icons.AutoMirrored.Rounded.ReceiptLong),
    COMPRAS("Compras", Icons.Rounded.CreditCard),
    MAS("Más", Icons.Rounded.MoreHoriz)
}

class MainActivity : FragmentActivity() {

    private lateinit var cacheDb: LocalCacheDb
    private var lastBackgroundMillis: Long = 0L
    private var isAuthenticating: Boolean = false
    private val isUnlockedState = mutableStateOf(true)
    private val biometricErrorState = mutableStateOf<String?>(null)

    fun applyScreenSecurityFlag(enabled: Boolean) {
        if (enabled) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }

        applyScreenSecurityFlag(PrefsHelper.isScreenSecureEnabled(this))
        cacheDb = LocalCacheDb(applicationContext)

        if (PrefsHelper.isBiometricEnabled(this) && BiometricHelper.canAuthenticate(this)) {
            isUnlockedState.value = false
        }

        setContent {
            MaterialTheme(colorScheme = AppLightColors) {
                val unlocked by isUnlockedState
                val bioError by biometricErrorState

                LaunchedEffect(unlocked) {
                    if (!unlocked) {
                        promptBiometric()
                    }
                }

                if (!unlocked) {
                    BiometricLockScreen(
                        errorMessage = bioError,
                        onUnlockClick = { promptBiometric() }
                    )
                } else {
                    RootAppContainer(
                        activity = this,
                        cacheDb = cacheDb,
                        onApplyScreenSecure = { applyScreenSecurityFlag(it) }
                    )
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isAuthenticating && isUnlockedState.value) {
            lastBackgroundMillis = System.currentTimeMillis()
        }
    }

    override fun onStart() {
        super.onStart()
        val bioEnabled = PrefsHelper.isBiometricEnabled(this) && BiometricHelper.canAuthenticate(this)
        if (bioEnabled && !isAuthenticating && isUnlockedState.value && lastBackgroundMillis > 0L) {
            val elapsed = System.currentTimeMillis() - lastBackgroundMillis
            if (elapsed > 15_000L) {
                isUnlockedState.value = false
            }
        }
    }

    private fun promptBiometric() {
        if (isAuthenticating) return
        isAuthenticating = true
        biometricErrorState.value = null
        BiometricHelper.authenticate(
            activity = this,
            onSuccess = {
                isAuthenticating = false
                lastBackgroundMillis = 0L
                isUnlockedState.value = true
                biometricErrorState.value = null
            },
            onError = { err ->
                isAuthenticating = false
                biometricErrorState.value = err
            }
        )
    }
}

@Composable
private fun RootAppContainer(
    activity: FragmentActivity,
    cacheDb: LocalCacheDb,
    onApplyScreenSecure: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    var apiUrl by remember { mutableStateOf(PrefsHelper.getApiUrl(activity)) }
    var apiToken by remember { mutableStateOf(PrefsHelper.getApiToken(activity)) }
    var sessionToken by remember { mutableStateOf(PrefsHelper.getSessionToken(activity)) }
    var currentUser by remember { mutableStateOf(PrefsHelper.getSavedUser(activity)) }

    var isLoginBusy by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }
    var loginInfo by remember { mutableStateOf<String?>(null) }

    fun handleLogout(reasonMessage: String? = null) {
        scope.launch {
            withContext(Dispatchers.IO) { cacheDb.clearAll() }
            PrefsHelper.clearSession(activity)
            sessionToken = ""
            currentUser = null
            loginError = reasonMessage
            loginInfo = if (reasonMessage == null) "Sesión cerrada correctamente." else null
        }
    }

    if (currentUser == null || sessionToken.isBlank()) {
        LoginScreen(
            initialUrl = apiUrl,
            initialToken = apiToken,
            appVersionName = BuildConfig.VERSION_NAME,
            isBusy = isLoginBusy,
            errorMessage = loginError,
            infoMessage = loginInfo,
            onSaveConnection = { newUrl, newTok ->
                apiUrl = newUrl
                apiToken = newTok
                PrefsHelper.setApiUrl(activity, newUrl)
                PrefsHelper.setApiToken(activity, newTok)
            },
            onTestConnection = { testUrl, testTok ->
                scope.launch {
                    isLoginBusy = true
                    loginError = null
                    loginInfo = null
                    try {
                        val meta = withContext(Dispatchers.IO) {
                            SheetsApiClient.ping(testUrl, testTok)
                        }
                        loginInfo = "Conectado a '${meta.sheetName}' (${meta.env}). Ahora ingresa tu RUT y contraseña."
                    } catch (e: Exception) {
                        loginError = e.message ?: "Error al probar conexión"
                    } finally {
                        isLoginBusy = false
                    }
                }
            },
            onLogin = { loginUrl, loginTok, rut, pass ->
                scope.launch {
                    isLoginBusy = true
                    loginError = null
                    loginInfo = null
                    try {
                        val result = withContext(Dispatchers.IO) {
                            // Limpiar caché de usuario anterior antes de iniciar nueva sesión
                            cacheDb.clearAll()
                            SheetsApiClient.login(loginUrl, loginTok, rut, pass)
                        }
                        apiUrl = loginUrl
                        apiToken = loginTok
                        PrefsHelper.setApiUrl(activity, loginUrl)
                        PrefsHelper.setApiToken(activity, loginTok)
                        PrefsHelper.saveSession(activity, result.sessionToken, result.user)
                        sessionToken = result.sessionToken
                        currentUser = result.user
                    } catch (e: Exception) {
                        loginError = e.message ?: "No se pudo iniciar sesión"
                    } finally {
                        isLoginBusy = false
                    }
                }
            }
        )
    } else {
        SeguimientoTcApp(
            activity = activity,
            cacheDb = cacheDb,
            apiUrl = apiUrl,
            apiToken = apiToken,
            sessionToken = sessionToken,
            currentUser = currentUser!!,
            onUpdateUserProfile = { updated ->
                currentUser = updated
                PrefsHelper.updateSavedUserProfile(activity, updated)
            },
            onSaveConnection = { newUrl, newTok ->
                apiUrl = newUrl
                apiToken = newTok
                PrefsHelper.setApiUrl(activity, newUrl)
                PrefsHelper.setApiToken(activity, newTok)
            },
            onLogout = { msg -> handleLogout(msg) },
            onApplyScreenSecure = onApplyScreenSecure
        )
    }
}

@Composable
private fun SeguimientoTcApp(
    activity: FragmentActivity,
    cacheDb: LocalCacheDb,
    apiUrl: String,
    apiToken: String,
    sessionToken: String,
    currentUser: UserProfile,
    onUpdateUserProfile: (UserProfile) -> Unit,
    onSaveConnection: (String, String) -> Unit,
    onLogout: (String?) -> Unit,
    onApplyScreenSecure: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(MainTab.RESUMEN) }
    var snapshot by remember { mutableStateOf(AppSnapshot()) }
    var managedUsers by remember { mutableStateOf<List<ManagedUser>>(emptyList()) }
    var filter by remember { mutableStateOf(GlobalFilter()) }
    var hasAppliedInitialFilter by remember { mutableStateOf(false) }
    var isSyncing by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var bulkImportResultMessage by remember { mutableStateOf<String?>(null) }
    var shareSummaryPreview by remember { mutableStateOf<GeneratedSummaryImage?>(null) }

    var localReadOnly by remember { mutableStateOf(PrefsHelper.isLocalReadOnly(activity)) }
    var biometricEnabled by remember { mutableStateOf(PrefsHelper.isBiometricEnabled(activity)) }
    var hideAmounts by remember { mutableStateOf(PrefsHelper.isHideAmounts(activity)) }
    var screenSecureEnabled by remember { mutableStateOf(PrefsHelper.isScreenSecureEnabled(activity)) }
    val biometricAvailable = remember { BiometricHelper.canAuthenticate(activity) }

    // Estado de versionamiento y actualizaciones vía GitHub Releases
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var availableRelease by remember { mutableStateOf<ReleaseManifest?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf("Última versión verificada automáticamente vía GitHub Releases.") }
    var isDownloadingApk by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(-1) }
    var downloadError by remember { mutableStateOf<String?>(null) }

    val isConfigured = apiUrl.startsWith("https://") && apiToken.isNotBlank()
    val serverReadOnly = snapshot.meta?.readOnly ?: true
    val effectiveReadOnly = !currentUser.isAdmin || localReadOnly || serverReadOnly

    val defaultFilter = remember(snapshot.cuotas, snapshot.diccionarios) {
        FinanceCalculator.buildDefaultFilter(snapshot.cuotas, snapshot.diccionarios)
    }

    val filteredCuotas = remember(snapshot.cuotas, snapshot.compras, filter) {
        FinanceCalculator.filterCuotas(snapshot.cuotas, snapshot.compras, filter)
    }

    val filteredCompras = remember(snapshot.compras, filteredCuotas, filter) {
        FinanceCalculator.filterCompras(snapshot.compras, filteredCuotas, filter)
    }

    fun showMessage(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    fun handleApiError(e: Exception, prefix: String = "Error") {
        if (e is SheetsApiException && e.isSessionInvalid) {
            onLogout(e.message ?: "Tu sesión expiró. Inicia sesión nuevamente.")
        } else {
            showMessage("$prefix: ${e.message}")
        }
    }

    fun applyDefaultFilterIfNeeded(data: AppSnapshot) {
        if (!hasAppliedInitialFilter && data.cuotas.isNotEmpty()) {
            filter = FinanceCalculator.buildDefaultFilter(data.cuotas, data.diccionarios)
            hasAppliedInitialFilter = true
        }
    }

    fun syncFromServer(showSuccessToast: Boolean = true) {
        if (!apiUrl.startsWith("https://") || apiToken.isBlank()) {
            showMessage("Configura la URL (/exec) y el API_TOKEN primero.")
            return
        }
        scope.launch {
            isSyncing = true
            try {
                val fresh = withContext(Dispatchers.IO) {
                    val data = SheetsApiClient.fetchAppData(apiUrl, apiToken, sessionToken)
                    cacheDb.replaceSnapshot(data)
                    data
                }
                snapshot = fresh
                fresh.user?.let { onUpdateUserProfile(it) }
                applyDefaultFilterIfNeeded(fresh)
                if (showSuccessToast) {
                    showMessage("Sincronizado: ${fresh.compras.size} compras, ${fresh.cuotas.size} cuotas")
                }
            } catch (e: Exception) {
                handleApiError(e, "Error al sincronizar")
            } finally {
                isSyncing = false
            }
        }
    }

    fun refreshUsersList() {
        if (!currentUser.isAdmin) return
        scope.launch {
            isSyncing = true
            try {
                val list = withContext(Dispatchers.IO) {
                    SheetsApiClient.fetchUsuarios(apiUrl, apiToken, sessionToken)
                }
                managedUsers = list
            } catch (e: Exception) {
                handleApiError(e, "Error al cargar usuarios")
            } finally {
                isSyncing = false
            }
        }
    }

    fun runMutation(block: () -> String) {
        if (!currentUser.isAdmin) {
            showMessage("Tu cuenta es de Solo Consulta. Solo un Administrador puede realizar cambios.")
            return
        }
        scope.launch {
            isSyncing = true
            try {
                val msg = withContext(Dispatchers.IO) { block() }
                showMessage(msg)
                syncFromServer(showSuccessToast = false)
            } catch (e: Exception) {
                isSyncing = false
                handleApiError(e)
            }
        }
    }

    fun checkUpdates(manual: Boolean) {
        if (isCheckingUpdate) return
        if (manual && availableRelease != null) {
            showUpdateDialog = true
            return
        }
        scope.launch {
            isCheckingUpdate = true
            try {
                val res = withContext(Dispatchers.IO) {
                    UpdateManager.checkForUpdate(
                        currentVersion = BuildConfig.VERSION_NAME,
                        currentCode = BuildConfig.VERSION_CODE
                    )
                }
                when (res) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        availableRelease = res.manifest
                        updateStatusText = "Disponible v${res.manifest.version} (build ${res.manifest.versionCode})."
                        showUpdateDialog = true
                    }
                    is UpdateCheckResult.UpToDate -> {
                        availableRelease = null
                        updateStatusText = "Estás usando la última versión (v${res.latestVersion})."
                        if (manual) showMessage("Seguimiento TC v${res.currentVersion} está al día.")
                    }
                    is UpdateCheckResult.NoReleaseYet -> {
                        availableRelease = null
                        updateStatusText = "Aún no hay releases publicados en GitHub para comparar."
                        if (manual) showMessage("Sin releases publicados en GitHub todavía.")
                    }
                    is UpdateCheckResult.Error -> {
                        updateStatusText = "No se pudo verificar versión: ${res.message}"
                        if (manual) showMessage("Error al buscar actualizaciones: ${res.message}")
                    }
                }
            } finally {
                isCheckingUpdate = false
            }
        }
    }

    LaunchedEffect(sessionToken) {
        val cached = withContext(Dispatchers.IO) { cacheDb.loadSnapshot() }
        snapshot = cached
        applyDefaultFilterIfNeeded(cached)
        if (isConfigured) {
            syncFromServer(showSuccessToast = false)
        }
        checkUpdates(manual = false)
    }

    Scaffold(
        containerColor = BgPage,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CardSurface)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatePagadoBg,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.CreditCard,
                                    contentDescription = null,
                                    tint = BrandSky,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Seguimiento TC",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeTab.label,
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (currentUser.isAdmin) {
                            IconButton(
                                onClick = {
                                    val nextReadOnly = !localReadOnly
                                    localReadOnly = nextReadOnly
                                    PrefsHelper.setLocalReadOnly(activity, nextReadOnly)
                                    val msg = when {
                                        nextReadOnly -> "Edición pausada (Modo Solo Lectura temporal)"
                                        serverReadOnly -> "Edición local activada (servidor aún en Solo Lectura)"
                                        else -> "Modo Edición activado"
                                    }
                                    showMessage(msg)
                                }
                            ) {
                                Icon(
                                    imageVector = if (localReadOnly) Icons.Rounded.EditOff else Icons.Rounded.Edit,
                                    contentDescription = if (localReadOnly) "Activar edición" else "Pausar edición",
                                    tint = if (localReadOnly) TextMuted else StateAbonadoFg,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                val next = !hideAmounts
                                hideAmounts = next
                                PrefsHelper.setHideAmounts(activity, next)
                            }
                        ) {
                            Icon(
                                imageVector = if (hideAmounts) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (hideAmounts) "Mostrar montos" else "Ocultar montos",
                                tint = if (hideAmounts) BrandSky else TextSecondary,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Surface(
                            onClick = { showProfileDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            color = if (currentUser.isAdmin) StateAbonadoBg else StatePagadoBg,
                            border = BorderStroke(1.dp, if (currentUser.isAdmin) StateAbonadoBorder else StatePagadoBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (currentUser.isAdmin) Icons.Rounded.AdminPanelSettings else Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = if (currentUser.isAdmin) StateAbonadoFg else BrandSky,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (currentUser.isAdmin) "Admin" else currentUser.nombre.take(12),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (currentUser.isAdmin) StateAbonadoFg else BrandSky,
                                    maxLines = 1
                                )
                            }
                        }

                        IconButton(
                            onClick = { syncFromServer(showSuccessToast = true) },
                            enabled = !isSyncing
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = BrandSky
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = "Sincronizar",
                                    tint = BrandSky
                                )
                            }
                        }
                    }
                }
                if (isSyncing) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = BrandSky,
                        trackColor = StatePagadoBg
                    )
                } else {
                    HorizontalDivider(color = CardBorder)
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CardSurface)
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(color = CardBorder)
                NavigationBar(
                    containerColor = CardSurface,
                    tonalElevation = 0.dp,
                    windowInsets = WindowInsets(0, 0, 0, 0)
                ) {
                    MainTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { activeTab = tab },
                            icon = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .padding(bottom = 4.dp)
                                                .size(width = 24.dp, height = 3.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(BrandSky)
                                        )
                                    }
                                    Icon(tab.icon, contentDescription = tab.label)
                                }
                            },
                            label = { Text(tab.label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BrandSky,
                                selectedTextColor = BrandSky,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted,
                                indicatorColor = Color.Transparent
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                MainTab.RESUMEN -> DashboardScreen(
                    allCuotas = snapshot.cuotas,
                    filteredCuotas = filteredCuotas,
                    filter = filter,
                    defaultFilter = defaultFilter,
                    meta = snapshot.meta,
                    lastSyncMillis = snapshot.lastSyncMillis,
                    isConfigured = isConfigured,
                    isAdminLoggedIn = currentUser.isAdmin,
                    effectiveReadOnly = effectiveReadOnly,
                    hideAmounts = hideAmounts,
                    onFilterChange = { filter = it },
                    onOpenConfig = { activeTab = MainTab.MAS },
                    onSelectCuotaTab = { activeTab = MainTab.CUOTAS },
                    onShareSummary = {
                        scope.launch {
                            try {
                                val generated = withContext(Dispatchers.Default) {
                                    SummaryImageGenerator.generate(filteredCuotas, filter, currentUser)
                                }
                                shareSummaryPreview = generated
                            } catch (e: Exception) {
                                showMessage("Error al generar resumen: ${e.message}")
                            }
                        }
                    }
                )

                MainTab.CUOTAS -> CuotasScreen(
                    allCuotas = snapshot.cuotas,
                    filteredCuotas = filteredCuotas,
                    diccionarios = snapshot.diccionarios,
                    filter = filter,
                    defaultFilter = defaultFilter,
                    effectiveReadOnly = effectiveReadOnly,
                    hideAmounts = hideAmounts,
                    isBusy = isSyncing,
                    onFilterChange = { filter = it },
                    onChangeStatus = { cuotaId, newSt ->
                        runMutation { SheetsApiClient.updateCuotaStatus(apiUrl, apiToken, sessionToken, cuotaId, newSt) }
                    },
                    onUpdateCuota = { cuotaId, payload ->
                        runMutation { SheetsApiClient.updateCuota(apiUrl, apiToken, sessionToken, cuotaId, payload) }
                    },
                    onDeleteCuota = { cuotaId ->
                        runMutation { SheetsApiClient.deleteCuota(apiUrl, apiToken, sessionToken, cuotaId) }
                    }
                )

                MainTab.COMPRAS -> ComprasScreen(
                    compras = filteredCompras,
                    allCuotas = snapshot.cuotas,
                    diccionarios = snapshot.diccionarios,
                    filter = filter,
                    defaultFilter = defaultFilter,
                    effectiveReadOnly = effectiveReadOnly,
                    hideAmounts = hideAmounts,
                    isBusy = isSyncing,
                    onFilterChange = { filter = it },
                    onCreateCompra = { req ->
                        runMutation { SheetsApiClient.registrarCompra(apiUrl, apiToken, sessionToken, req) }
                    },
                    onCreateSplitCompra = { items ->
                        runMutation { SheetsApiClient.registrarCompraMultiple(apiUrl, apiToken, sessionToken, items) }
                    },
                    onUpdateCompra = { compraId, req ->
                        runMutation { SheetsApiClient.updateCompra(apiUrl, apiToken, sessionToken, compraId, req) }
                    },
                    onDeleteCompra = { compraId ->
                        runMutation { SheetsApiClient.deleteCompra(apiUrl, apiToken, sessionToken, compraId) }
                    },
                    onImportarMasivo = {
                        if (!currentUser.isAdmin) {
                            showMessage("Solo un Administrador puede ejecutar la importación masiva.")
                        } else {
                            scope.launch {
                                isSyncing = true
                                try {
                                    val res = withContext(Dispatchers.IO) {
                                        SheetsApiClient.importarComprasMasivas(apiUrl, apiToken, sessionToken)
                                    }
                                    bulkImportResultMessage = res.message
                                    if (res.status.equals("ok", ignoreCase = true)) {
                                        syncFromServer(showSuccessToast = false)
                                    } else {
                                        isSyncing = false
                                    }
                                } catch (e: Exception) {
                                    isSyncing = false
                                    handleApiError(e, "Error al importar")
                                }
                            }
                        }
                    }
                )

                MainTab.MAS -> MoreScreen(
                    filteredCuotas = filteredCuotas,
                    diccionarios = snapshot.diccionarios,
                    usuarios = managedUsers,
                    currentUser = currentUser,
                    meta = snapshot.meta,
                    apiUrl = apiUrl,
                    apiToken = apiToken,
                    localReadOnly = localReadOnly,
                    effectiveReadOnly = effectiveReadOnly,
                    biometricEnabled = biometricEnabled,
                    biometricAvailable = biometricAvailable,
                    hideAmounts = hideAmounts,
                    screenSecureEnabled = screenSecureEnabled,
                    appVersionName = BuildConfig.VERSION_NAME,
                    appVersionCode = BuildConfig.VERSION_CODE,
                    updateStatusText = updateStatusText,
                    hasUpdateAvailable = availableRelease != null,
                    isCheckingUpdate = isCheckingUpdate,
                    isBusy = isSyncing,
                    onLogout = { onLogout(null) },
                    onChangePassword = { curPass, newPass, onDone ->
                        scope.launch {
                            isSyncing = true
                            try {
                                val msg = withContext(Dispatchers.IO) {
                                    SheetsApiClient.changeOwnPassword(
                                        apiUrl,
                                        apiToken,
                                        sessionToken,
                                        curPass,
                                        newPass
                                    )
                                }
                                showMessage(msg)
                                onDone(null)
                            } catch (e: Exception) {
                                if (e is SheetsApiException && e.isSessionInvalid) {
                                    onDone(null)
                                    onLogout(e.message)
                                } else {
                                    onDone(e.message ?: "No se pudo cambiar la contraseña")
                                }
                            } finally {
                                isSyncing = false
                            }
                        }
                    },
                    onSaveConfig = onSaveConnection,
                    onTestConnection = { testUrl, testTok ->
                        scope.launch {
                            isSyncing = true
                            try {
                                val pingMeta = withContext(Dispatchers.IO) {
                                    SheetsApiClient.ping(testUrl, testTok)
                                }
                                snapshot = snapshot.copy(meta = pingMeta)
                                showMessage("OK: '${pingMeta.sheetName}' (${pingMeta.env}) • ${pingMeta.totalCompras} compras, ${pingMeta.totalUsuarios} usuarios")
                            } catch (e: Exception) {
                                showMessage("Error de conexión: ${e.message}")
                            } finally {
                                isSyncing = false
                            }
                        }
                    },
                    onSyncNow = { syncFromServer(showSuccessToast = true) },
                    onCopiedQuickCode = { msg -> showMessage(msg) },
                    onToggleLocalReadOnly = { enabled ->
                        localReadOnly = enabled
                        PrefsHelper.setLocalReadOnly(activity, enabled)
                    },
                    onToggleBiometric = { enabled ->
                        biometricEnabled = enabled
                        PrefsHelper.setBiometricEnabled(activity, enabled)
                    },
                    onToggleHideAmounts = { hidden ->
                        hideAmounts = hidden
                        PrefsHelper.setHideAmounts(activity, hidden)
                    },
                    onToggleScreenSecure = { enabled ->
                        screenSecureEnabled = enabled
                        PrefsHelper.setScreenSecureEnabled(activity, enabled)
                        onApplyScreenSecure(enabled)
                    },
                    onCheckUpdate = { checkUpdates(manual = true) },
                    onUpdateDict = { id, tipo, valor, hab, icono ->
                        runMutation {
                            SheetsApiClient.updateDiccionario(apiUrl, apiToken, sessionToken, id, tipo, valor, hab, icono)
                            "Mantenedor actualizado"
                        }
                    },
                    onRefreshUsers = { refreshUsersList() },
                    onUpsertUser = { req ->
                        scope.launch {
                            isSyncing = true
                            try {
                                val updated = withContext(Dispatchers.IO) {
                                    SheetsApiClient.upsertUsuario(apiUrl, apiToken, sessionToken, req)
                                }
                                managedUsers = updated
                                showMessage("Usuario '${req.nombre}' guardado en Google Sheets")
                            } catch (e: Exception) {
                                handleApiError(e, "Error al guardar usuario")
                            } finally {
                                isSyncing = false
                            }
                        }
                    },
                    onDeleteUser = { targetRut ->
                        scope.launch {
                            isSyncing = true
                            try {
                                val updated = withContext(Dispatchers.IO) {
                                    SheetsApiClient.deleteUsuario(apiUrl, apiToken, sessionToken, targetRut)
                                }
                                managedUsers = updated
                                showMessage("Usuario eliminado correctamente")
                            } catch (e: Exception) {
                                handleApiError(e, "Error al eliminar usuario")
                            } finally {
                                isSyncing = false
                            }
                        }
                    }
                )
            }
        }
    }

    shareSummaryPreview?.let { summaryImg ->
        ShareSummaryDialog(
            summary = summaryImg,
            onShareWhatsApp = {
                scope.launch {
                    try {
                        val uri = withContext(Dispatchers.IO) {
                            SummaryImageGenerator.saveToCacheUri(activity, summaryImg.bitmap, summaryImg.fileName)
                        }
                        SummaryImageGenerator.shareImage(activity, uri, summaryImg.caption, preferWhatsApp = true)
                    } catch (e: Exception) {
                        showMessage("Error al compartir: ${e.message}")
                    }
                }
            },
            onShareOtherApp = {
                scope.launch {
                    try {
                        val uri = withContext(Dispatchers.IO) {
                            SummaryImageGenerator.saveToCacheUri(activity, summaryImg.bitmap, summaryImg.fileName)
                        }
                        SummaryImageGenerator.shareImage(activity, uri, summaryImg.caption, preferWhatsApp = false)
                    } catch (e: Exception) {
                        showMessage("Error al compartir: ${e.message}")
                    }
                }
            },
            onDismiss = { shareSummaryPreview = null }
        )
    }

    bulkImportResultMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { bulkImportResultMessage = null },
            containerColor = CardSurface,
            title = { Text("Importación Masiva", fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = { Text(msg, fontSize = 13.sp, color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = { bulkImportResultMessage = null },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandSky)
                ) { Text("Entendido", color = Color.White, fontWeight = FontWeight.SemiBold) }
            }
        )
    }

    if (showProfileDialog) {
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            containerColor = CardSurface,
            title = { Text(currentUser.nombre, fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("RUT / Usuario: ${currentUser.rut}", fontSize = 13.sp, color = TextPrimary)
                    Text(
                        text = "Rol: ${if (currentUser.isAdmin) "Administrador (edición habilitada)" else "Consulta (solo lectura)"}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (currentUser.isAdmin) StateAbonadoFg else BrandSky
                    )
                    Text("Personas visibles: ${currentUser.personasSummary()}", fontSize = 12.sp, color = TextSecondary)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showProfileDialog = false
                        onLogout(null)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StateAtrasadoFg)
                ) { Text("Cerrar Sesión", color = Color.White, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) { Text("Cerrar", color = TextSecondary) }
            }
        )
    }

    if (showUpdateDialog) {
        availableRelease?.let { manifest ->
            UpdateAvailableDialog(
                currentVersion = BuildConfig.VERSION_NAME,
                manifest = manifest,
                isDownloading = isDownloadingApk,
                downloadProgress = downloadProgress,
                errorMessage = downloadError,
                onDownloadAndInstall = {
                    scope.launch {
                        isDownloadingApk = true
                        downloadProgress = 0
                        downloadError = null
                        try {
                            val apkFile = withContext(Dispatchers.IO) {
                                UpdateManager.downloadAndVerifyApk(
                                    context = activity,
                                    manifest = manifest,
                                    onProgress = { pct -> downloadProgress = pct }
                                )
                            }
                            UpdateManager.launchApkInstaller(activity, apkFile)
                            if (!manifest.mandatory) showUpdateDialog = false
                        } catch (e: Exception) {
                            downloadError = e.message ?: "Error al descargar la actualización"
                        } finally {
                            isDownloadingApk = false
                        }
                    }
                },
                onOpenInBrowser = {
                    UpdateManager.openInBrowser(activity, manifest.apkUrl.ifBlank { UpdateManager.RELEASES_PAGE_URL })
                },
                onDismiss = {
                    showUpdateDialog = false
                    downloadError = null
                }
            )
        }
    }
}
