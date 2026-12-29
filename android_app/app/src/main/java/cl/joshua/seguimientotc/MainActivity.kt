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
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreHoriz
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import cl.joshua.seguimientotc.data.AppSnapshot
import cl.joshua.seguimientotc.data.GlobalFilter
import cl.joshua.seguimientotc.data.LocalCacheDb
import cl.joshua.seguimientotc.data.SheetsApiClient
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
import cl.joshua.seguimientotc.ui.MoreScreen
import cl.joshua.seguimientotc.ui.StateAbonadoBg
import cl.joshua.seguimientotc.ui.StateAbonadoBorder
import cl.joshua.seguimientotc.ui.StateAbonadoFg
import cl.joshua.seguimientotc.ui.StateAtrasadoFg
import cl.joshua.seguimientotc.ui.StateDefaultBg
import cl.joshua.seguimientotc.ui.StatePagadoBg
import cl.joshua.seguimientotc.ui.TextMuted
import cl.joshua.seguimientotc.ui.TextPrimary
import cl.joshua.seguimientotc.ui.TextSecondary
import cl.joshua.seguimientotc.ui.UpdateAvailableDialog
import cl.joshua.seguimientotc.ui.appTextFieldColors
import cl.joshua.seguimientotc.util.AdminAuthHelper
import cl.joshua.seguimientotc.util.BiometricHelper
import cl.joshua.seguimientotc.util.PrefsHelper
import cl.joshua.seguimientotc.util.ReleaseManifest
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
    private val isAdminLoggedInState = mutableStateOf(false)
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

        // Ensure crisp dark icons on light status/navigation bars (Android 14/15/16 One UI)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }

        // Proteger pantalla en Apps Recientes / capturas según preferencia (activo por defecto)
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
                    SeguimientoTcApp(
                        activity = this,
                        cacheDb = cacheDb,
                        isAdminLoggedIn = isAdminLoggedInState.value,
                        onAdminLoginStateChange = { isAdminLoggedInState.value = it },
                        onApplyScreenSecure = { applyScreenSecurityFlag(it) }
                    )
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Guarda anti-loop: no registrar timestamp mientras el prompt biométrico/PIN del sistema está activo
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
                // Re-bloquear y cerrar sesión administrativa automáticamente
                isAdminLoggedInState.value = false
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
private fun SeguimientoTcApp(
    activity: FragmentActivity,
    cacheDb: LocalCacheDb,
    isAdminLoggedIn: Boolean,
    onAdminLoginStateChange: (Boolean) -> Unit,
    onApplyScreenSecure: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(MainTab.RESUMEN) }
    var snapshot by remember { mutableStateOf(AppSnapshot()) }
    var filter by remember { mutableStateOf(GlobalFilter()) }
    var hasAppliedInitialFilter by remember { mutableStateOf(false) }
    var isSyncing by remember { mutableStateOf(false) }

    var showAdminLoginDialog by remember { mutableStateOf(false) }

    var apiUrl by remember { mutableStateOf(PrefsHelper.getApiUrl(activity)) }
    var apiToken by remember { mutableStateOf(PrefsHelper.getApiToken(activity)) }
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
    val effectiveReadOnly = !isAdminLoggedIn || localReadOnly || serverReadOnly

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

    fun applyDefaultFilterIfNeeded(data: AppSnapshot) {
        if (!hasAppliedInitialFilter && data.cuotas.isNotEmpty()) {
            filter = FinanceCalculator.buildDefaultFilter(data.cuotas, data.diccionarios)
            hasAppliedInitialFilter = true
        }
    }

    fun syncFromServer(showSuccessToast: Boolean = true) {
        val urlNow = PrefsHelper.getApiUrl(activity)
        val tokNow = PrefsHelper.getApiToken(activity)
        if (!urlNow.startsWith("https://") || tokNow.isBlank()) {
            showMessage("Configura la URL (/exec) y el API_TOKEN primero.")
            activeTab = MainTab.MAS
            return
        }
        scope.launch {
            isSyncing = true
            try {
                val fresh = withContext(Dispatchers.IO) {
                    val data = SheetsApiClient.fetchAppData(urlNow, tokNow)
                    cacheDb.replaceSnapshot(data)
                    data
                }
                snapshot = fresh
                applyDefaultFilterIfNeeded(fresh)
                if (showSuccessToast) {
                    showMessage("Sincronizado: ${fresh.compras.size} compras, ${fresh.cuotas.size} cuotas")
                }
            } catch (e: Exception) {
                showMessage("Error al sincronizar: ${e.message}")
            } finally {
                isSyncing = false
            }
        }
    }

    fun runMutation(block: () -> String) {
        if (!isAdminLoggedIn) {
            showMessage("Debes iniciar sesión como Administrador para realizar cambios.")
            showAdminLoginDialog = true
            return
        }
        scope.launch {
            isSyncing = true
            try {
                val msg = withContext(Dispatchers.IO) { block() }
                showMessage(msg)
                syncFromServer(showSuccessToast = false)
            } catch (e: Exception) {
                showMessage("Error: ${e.message}")
                isSyncing = false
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

    // Load local SQLite cache immediately on launch, apply current-year default filter, then sync & check updates
    LaunchedEffect(Unit) {
        val cached = withContext(Dispatchers.IO) { cacheDb.loadSnapshot() }
        snapshot = cached
        applyDefaultFilterIfNeeded(cached)
        if (PrefsHelper.isConfigured(activity)) {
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextPrimary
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
                            onClick = {
                                if (isAdminLoggedIn) {
                                    onAdminLoginStateChange(false)
                                    showMessage("Sesión admin cerrada (Modo Solo Consulta)")
                                } else {
                                    showAdminLoginDialog = true
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isAdminLoggedIn) StateAbonadoBg else StateDefaultBg,
                            border = BorderStroke(1.dp, if (isAdminLoggedIn) StateAbonadoBorder else CardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isAdminLoggedIn) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (isAdminLoggedIn) StateAbonadoFg else TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isAdminLoggedIn) "Admin" else "Acceder",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAdminLoggedIn) StateAbonadoFg else TextSecondary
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
                    isAdminLoggedIn = isAdminLoggedIn,
                    effectiveReadOnly = effectiveReadOnly,
                    hideAmounts = hideAmounts,
                    onFilterChange = { filter = it },
                    onOpenConfig = { activeTab = MainTab.MAS },
                    onSelectCuotaTab = { activeTab = MainTab.CUOTAS }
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
                        runMutation { SheetsApiClient.updateCuotaStatus(apiUrl, apiToken, cuotaId, newSt) }
                    },
                    onUpdateCuota = { cuotaId, payload ->
                        runMutation { SheetsApiClient.updateCuota(apiUrl, apiToken, cuotaId, payload) }
                    },
                    onDeleteCuota = { cuotaId ->
                        runMutation { SheetsApiClient.deleteCuota(apiUrl, apiToken, cuotaId) }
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
                        runMutation { SheetsApiClient.registrarCompra(apiUrl, apiToken, req) }
                    },
                    onCreateSplitCompra = { items ->
                        runMutation { SheetsApiClient.registrarCompraMultiple(apiUrl, apiToken, items) }
                    },
                    onUpdateCompra = { compraId, req ->
                        runMutation { SheetsApiClient.updateCompra(apiUrl, apiToken, compraId, req) }
                    },
                    onDeleteCompra = { compraId ->
                        runMutation { SheetsApiClient.deleteCompra(apiUrl, apiToken, compraId) }
                    }
                )

                MainTab.MAS -> MoreScreen(
                    filteredCuotas = filteredCuotas,
                    diccionarios = snapshot.diccionarios,
                    meta = snapshot.meta,
                    apiUrl = apiUrl,
                    apiToken = apiToken,
                    isAdminLoggedIn = isAdminLoggedIn,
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
                    onRequestAdminLogin = { showAdminLoginDialog = true },
                    onAdminLogout = {
                        onAdminLoginStateChange(false)
                        showMessage("Sesión admin cerrada (Modo Solo Consulta)")
                    },
                    onSaveConfig = { newUrl, newTok ->
                        apiUrl = newUrl
                        apiToken = newTok
                        PrefsHelper.setApiUrl(activity, newUrl)
                        PrefsHelper.setApiToken(activity, newTok)
                    },
                    onTestConnection = { testUrl, testTok ->
                        scope.launch {
                            isSyncing = true
                            try {
                                val pingMeta = withContext(Dispatchers.IO) {
                                    SheetsApiClient.ping(testUrl, testTok)
                                }
                                snapshot = snapshot.copy(meta = pingMeta)
                                showMessage("OK: '${pingMeta.sheetName}' (${pingMeta.env}) • ${pingMeta.totalCompras} compras, ${pingMeta.totalCuotas} cuotas")
                            } catch (e: Exception) {
                                showMessage("Error de conexión: ${e.message}")
                            } finally {
                                isSyncing = false
                            }
                        }
                    },
                    onSyncNow = { syncFromServer(showSuccessToast = true) },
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
                            SheetsApiClient.updateDiccionario(apiUrl, apiToken, id, tipo, valor, hab, icono)
                            "Mantenedor actualizado"
                        }
                    }
                )
            }
        }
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

    if (showAdminLoginDialog) {
        AdminLoginDialog(
            canUseBiometric = biometricEnabled && biometricAvailable,
            onDismiss = { showAdminLoginDialog = false },
            onCredentialsSuccess = {
                onAdminLoginStateChange(true)
                showAdminLoginDialog = false
                showMessage("Acceso administrativo concedido")
            },
            onBiometricClick = {
                BiometricHelper.authenticate(
                    activity = activity,
                    onSuccess = {
                        onAdminLoginStateChange(true)
                        showAdminLoginDialog = false
                        showMessage("Acceso administrativo concedido por huella")
                    },
                    onError = { err -> showMessage(err) }
                )
            }
        )
    }
}

@Composable
private fun AdminLoginDialog(
    canUseBiometric: Boolean,
    onDismiss: () -> Unit,
    onCredentialsSuccess: () -> Unit,
    onBiometricClick: () -> Unit
) {
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = { Text("Acceso Administrativo", fontWeight = FontWeight.Bold, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Ingresa las mismas credenciales de la app web para habilitar creación, edición y eliminación.",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it; errorMsg = null },
                    label = { Text("Usuario") },
                    singleLine = true,
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it; errorMsg = null },
                    label = { Text("Contraseña") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg!!, fontSize = 12.sp, color = StateAtrasadoFg, fontWeight = FontWeight.SemiBold)
                }
                if (canUseBiometric) {
                    OutlinedButton(
                        onClick = onBiometricClick,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = BrandSky, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Desbloquear con Huella / PIN", fontSize = 12.sp, color = BrandSky)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (AdminAuthHelper.validateCredentials(user, pass)) {
                        onCredentialsSuccess()
                    } else {
                        errorMsg = "Credenciales incorrectas"
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandSky)
            ) { Text("Ingresar", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}
