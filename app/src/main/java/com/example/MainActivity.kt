package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.BleScanSheet
import com.example.ui.screens.ClusterStudioScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LaunchStep
import com.example.ui.screens.OnboardingWizardScreen
import com.example.ui.screens.ProtocolLabScreen
import com.example.ui.screens.RelayScreen
import com.example.ui.screens.TigerbrineSplashScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.ScooterViewModel

object NavRoutes {
    const val ROUTE_COCKPIT = "cockpit"
    const val ROUTE_RELAY = "relay"
    const val ROUTE_STUDIO = "studio"
    const val ROUTE_BLE_LAB = "ble_lab"
}

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topLevelDestinations = listOf(
    TopLevelDestination(
        route = NavRoutes.ROUTE_COCKPIT,
        labelRes = R.string.nav_cockpit,
        selectedIcon = Icons.Rounded.Speed,
        unselectedIcon = Icons.Outlined.Speed,
        testTag = "nav_tab_cockpit"
    ),
    TopLevelDestination(
        route = NavRoutes.ROUTE_RELAY,
        labelRes = R.string.nav_relay,
        selectedIcon = Icons.Rounded.NotificationsActive,
        unselectedIcon = Icons.Outlined.NotificationsActive,
        testTag = "nav_tab_relay"
    ),
    TopLevelDestination(
        route = NavRoutes.ROUTE_STUDIO,
        labelRes = R.string.nav_studio,
        selectedIcon = Icons.Rounded.Palette,
        unselectedIcon = Icons.Outlined.Palette,
        testTag = "nav_tab_studio"
    ),
    TopLevelDestination(
        route = NavRoutes.ROUTE_BLE_LAB,
        labelRes = R.string.nav_ble_lab,
        selectedIcon = Icons.Rounded.Memory,
        unselectedIcon = Icons.Outlined.Memory,
        testTag = "nav_tab_ble_lab"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            XconnectRootApp(
                onSyncSystemBars = { isDark ->
                    val transparent = Color.Transparent.toArgb()
                    enableEdgeToEdge(
                        statusBarStyle = if (isDark) {
                            SystemBarStyle.dark(transparent)
                        } else {
                            SystemBarStyle.light(transparent, transparent)
                        },
                        navigationBarStyle = if (isDark) {
                            SystemBarStyle.dark(transparent)
                        } else {
                            SystemBarStyle.light(transparent, transparent)
                        }
                    )
                }
            )
        }
    }
}

@Composable
fun XconnectRootApp(
    onSyncSystemBars: (Boolean) -> Unit,
    viewModel: ScooterViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val scannedDevices by viewModel.scannedDevices.collectAsStateWithLifecycle()
    val bluetoothError by viewModel.bluetoothError.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()

    var launchStep by remember { mutableStateOf<LaunchStep?>(LaunchStep.SPLASH) }

    // Keep system bars legible for Light & Dark modes (and always dark on Splash)
    val effectiveDarkBars = launchStep == LaunchStep.SPLASH || settings.darkThemeEnabled
    LaunchedEffect(effectiveDarkBars) {
        onSyncSystemBars(effectiveDarkBars)
    }

    // Refresh permissions whenever returning from Android Settings (e.g. Notification Access)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndRelays()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val allPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionsAndRelays()
    }

    fun requestAllRuntimePermissions() {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                add(Manifest.permission.ANSWER_PHONE_CALLS)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.distinct().toTypedArray()
        allPermissionsLauncher.launch(perms)
    }

    MyApplicationTheme(darkTheme = settings.darkThemeEnabled) {
        when (val step = launchStep) {
            LaunchStep.SPLASH -> {
                TigerbrineSplashScreen(
                    onSplashComplete = {
                        if (launchStep == LaunchStep.SPLASH) {
                            launchStep = if (settingsLoaded && settings.onboardingCompleted) {
                                null
                            } else {
                                LaunchStep.THEME_CHOICE
                            }
                        }
                    }
                )
            }

            LaunchStep.THEME_CHOICE,
            LaunchStep.PERMISSIONS,
            LaunchStep.CONNECT_VEHICLE -> {
                OnboardingWizardScreen(
                    currentStep = step,
                    darkThemeEnabled = settings.darkThemeEnabled,
                    permissions = permissions,
                    connectionState = connectionState,
                    scannedDevices = scannedDevices,
                    bluetoothError = bluetoothError,
                    onSelectTheme = { viewModel.setDarkThemeEnabled(it) },
                    onContinueFromTheme = { launchStep = LaunchStep.PERMISSIONS },
                    onRequestAllPermissions = { requestAllRuntimePermissions() },
                    onOpenNotificationAccess = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                            )
                        }
                    },
                    onContinueFromPermissions = {
                        viewModel.refreshPermissionsAndRelays()
                        viewModel.loadBondedDevices()
                        launchStep = LaunchStep.CONNECT_VEHICLE
                    },
                    onStartScan = { viewModel.startBleScan() },
                    onStopScan = { viewModel.stopBleScan() },
                    onConnectDeviceAndFinish = { address, name ->
                        viewModel.connectScooter(address, name)
                        viewModel.completeOnboarding()
                        launchStep = null
                    },
                    onFinishOnboarding = {
                        viewModel.completeOnboarding()
                        launchStep = null
                    }
                )
            }

            null -> {
                XconnectMainScaffold(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun XconnectMainScaffold(
    viewModel: ScooterViewModel
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val connectionStatusDetail by viewModel.connectionStatusDetail.collectAsStateWithLifecycle()
    val connectedDeviceAddress by viewModel.connectedDeviceAddress.collectAsStateWithLifecycle()
    val detectedVehicle by viewModel.detectedVehicle.collectAsStateWithLifecycle()
    val scannedDevices by viewModel.scannedDevices.collectAsStateWithLifecycle()
    val discoveredServices by viewModel.discoveredServices.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val deviceInfo by viewModel.deviceInfo.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val transferProgress by viewModel.transferProgress.collectAsStateWithLifecycle()
    val packetLogs by viewModel.packetLogs.collectAsStateWithLifecycle()
    val bluetoothError by viewModel.bluetoothError.collectAsStateWithLifecycle()
    val gpsSpeed by viewModel.gpsSpeed.collectAsStateWithLifecycle()
    val callState by viewModel.callState.collectAsStateWithLifecycle()
    val recentAlerts by viewModel.recentAlerts.collectAsStateWithLifecycle()
    val navigationState by viewModel.navigationState.collectAsStateWithLifecycle()
    val mediaState by viewModel.mediaState.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val wallpaperByteSize by viewModel.wallpaperByteSize.collectAsStateWithLifecycle()
    val welcomePhotoByteSize by viewModel.welcomePhotoByteSize.collectAsStateWithLifecycle()

    var showBleScanSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionsAndRelays()
        if (showBleScanSheet) {
            viewModel.startBleScan()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.startGpsTracking()
    }

    val phonePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionsAndRelays()
    }

    fun requestBlePermissions() {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        blePermissionLauncher.launch(perms)
    }

    fun requestLocationPermissions() {
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    fun requestPhonePermissions() {
        val perms = buildList {
            add(Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                add(Manifest.permission.ANSWER_PHONE_CALLS)
            }
        }.toTypedArray()
        phonePermissionLauncher.launch(perms)
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: NavRoutes.ROUTE_COCKPIT

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = NavRoutes.ROUTE_COCKPIT
                    ) {
                        composable(NavRoutes.ROUTE_COCKPIT) {
                            DashboardScreen(
                                darkThemeEnabled = settings.darkThemeEnabled,
                                connectionState = connectionState,
                                connectionStatusDetail = connectionStatusDetail,
                                bluetoothError = bluetoothError,
                                connectedDeviceAddress = connectedDeviceAddress,
                                vehicleProfile = detectedVehicle,
                                discoveredServices = discoveredServices,
                                autoConnectEnabled = settings.autoConnectEnabled,
                                welcomeName = settings.welcomeName,
                                telemetry = telemetry,
                                deviceInfo = deviceInfo,
                                syncStatus = syncStatus,
                                gpsSpeed = gpsSpeed,
                                navigationState = navigationState,
                                protocolProfile = settings.protocolProfile,
                                configuredFullRangeKm = settings.configuredFullRangeKm,
                                hasLocationPermission = permissions.hasLocationPermission,
                                onToggleTheme = { viewModel.setDarkThemeEnabled(it) },
                                onSelectVehicleColor = { viewModel.setVehicleColor(it) },
                                onSelectVehicleCategory = { viewModel.setVehicleCategoryOverride(it) },
                                onSelectFullRangeKm = { viewModel.setConfiguredFullRangeKm(it) },
                                onOpenScanSheet = {
                                    viewModel.refreshPermissionsAndRelays()
                                    viewModel.loadBondedDevices()
                                    showBleScanSheet = true
                                    if (permissions.hasBlePermissions && permissions.isBluetoothEnabled) {
                                        viewModel.startBleScan()
                                    }
                                },
                                onDisconnect = { viewModel.disconnectScooter() },
                                onDismissError = { viewModel.clearBluetoothError() },
                                onToggleAutoConnect = { viewModel.setAutoConnect(it) },
                                onSyncAllNow = { viewModel.syncAllNow() },
                                onSyncTimeNow = { viewModel.syncTimeNow() },
                                onRequestLocationAndStartGps = {
                                    if (permissions.hasLocationPermission) {
                                        viewModel.startGpsTracking()
                                    } else {
                                        requestLocationPermissions()
                                    }
                                },
                                onResetPeakSpeed = { viewModel.resetPeakSpeed() },
                                onOpenBleLab = { navigateToTab(NavRoutes.ROUTE_BLE_LAB) }
                            )
                        }

                        composable(NavRoutes.ROUTE_RELAY) {
                            RelayScreen(
                                isNotificationAccessGranted = permissions.isNotificationAccessGranted,
                                hasPhonePermissions = permissions.hasPhonePermissions,
                                callState = callState,
                                quickReplyMessage = settings.quickReplyMessage,
                                autoQuickReply = settings.autoQuickReplyOnReject,
                                navigationState = navigationState,
                                mediaState = mediaState,
                                enabledPackages = settings.enabledRelayPackages,
                                recentAlerts = recentAlerts,
                                onOpenNotificationAccessSettings = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                        )
                                    }
                                },
                                onRequestPhonePermissions = { requestPhonePermissions() },
                                onSaveQuickReply = { msg, auto ->
                                    viewModel.saveQuickReply(msg, auto)
                                },
                                onTriggerCallReject = { viewModel.triggerCallReject() },
                                onOpenSmsComposer = { viewModel.openQuickReplySmsComposer() },
                                onLaunchGoogleMaps = { viewModel.launchGoogleMaps() },
                                onMediaPrev = { viewModel.mediaPrev() },
                                onMediaPlayPause = { viewModel.mediaPlayPause() },
                                onMediaNext = { viewModel.mediaNext() },
                                onRefreshMedia = { viewModel.refreshMediaSession() },
                                onToggleAppPackage = { pkg, enabled ->
                                    viewModel.toggleRelayPackage(pkg, enabled)
                                },
                                onClearAlerts = { viewModel.clearAlertHistory() }
                            )
                        }

                        composable(NavRoutes.ROUTE_STUDIO) {
                            ClusterStudioScreen(
                                connectionState = connectionState,
                                negotiatedMtu = telemetry.negotiatedMtu,
                                welcomeName = settings.welcomeName,
                                savedWallpaperPath = settings.savedWallpaperPath,
                                savedWelcomePhotoPath = settings.savedWelcomePhotoPath,
                                wallpaperByteSize = wallpaperByteSize,
                                welcomePhotoByteSize = welcomePhotoByteSize,
                                resolutionPreset = settings.protocolProfile.resolutionPreset,
                                transferProgress = transferProgress,
                                onSelectResolutionPreset = { viewModel.updateResolutionPreset(it) },
                                onPickImage = { target, uri, quality ->
                                    viewModel.onImagePickedFromGallery(target, uri, quality)
                                },
                                onSendImageToScooter = { target, quality ->
                                    viewModel.sendClusterImageToScooter(target, quality)
                                },
                                onCancelTransfer = { viewModel.cancelImageTransfer() },
                                onSaveWelcomeName = { viewModel.saveAndSendWelcomeName(it) }
                            )
                        }

                        composable(NavRoutes.ROUTE_BLE_LAB) {
                            ProtocolLabScreen(
                                connectionState = connectionState,
                                discoveredServices = discoveredServices,
                                deviceInfo = deviceInfo,
                                protocolProfile = settings.protocolProfile,
                                packetLogs = packetLogs,
                                onSyncAllNow = { viewModel.syncAllNow() },
                                onSaveProtocolProfile = { viewModel.saveProtocolProfile(it) },
                                onSendRawHex = { viewModel.sendRawHexPacket(it) },
                                onClearLogs = { viewModel.clearHexLogs() }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBleScanSheet) {
        BleScanSheet(
            connectionState = connectionState,
            scannedDevices = scannedDevices,
            pairedAddress = settings.pairedScooterAddress,
            pairedName = settings.pairedScooterName,
            hasBlePermissions = permissions.hasBlePermissions,
            isBluetoothEnabled = permissions.isBluetoothEnabled,
            errorMessage = bluetoothError,
            onRequestPermissions = { requestBlePermissions() },
            onStartScan = { viewModel.startBleScan() },
            onStopScan = { viewModel.stopBleScan() },
            onConnectDevice = { address, name -> viewModel.connectScooter(address, name) },
            onDismiss = { showBleScanSheet = false }
        )
    }
}
