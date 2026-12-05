package com.example.viewmodel

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ble.ClusterImageEncoder
import com.example.ble.PreparedClusterImage
import com.example.ble.ScooterBleManager
import com.example.data.ScooterPreferencesRepository
import com.example.data.ScooterUserSettings
import com.example.model.ClusterImageTarget
import com.example.model.ClusterResolutionPreset
import com.example.model.DetectedVehicleProfile
import com.example.model.ProtocolProfile
import com.example.model.VehicleCategory
import com.example.model.VehicleClassifier
import com.example.relay.CallStateMonitor
import com.example.relay.ClusterRelayHub
import com.example.relay.GpsSpeedTracker
import com.example.relay.MediaRelayController
import com.example.service.ClusterNotificationListenerService
import com.example.service.ScooterConnectionService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class PermissionStatusSnapshot(
    val hasBlePermissions: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val hasPhonePermissions: Boolean = false,
    val isNotificationAccessGranted: Boolean = false
)

class ScooterViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val bleManager = ScooterBleManager.getInstance(appContext)
    private val prefsRepo = ScooterPreferencesRepository(appContext)
    private val gpsTracker = GpsSpeedTracker(appContext)
    private val callMonitor = CallStateMonitor(appContext, bleManager)
    private val mediaController = MediaRelayController(appContext, bleManager)

    val settings: StateFlow<ScooterUserSettings> = prefsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScooterUserSettings()
    )

    val connectionState = bleManager.connectionState
    val connectionStatusDetail = bleManager.connectionStatusDetail
    val connectedDeviceName = bleManager.connectedDeviceName
    val connectedDeviceAddress = bleManager.connectedDeviceAddress
    val scannedDevices = bleManager.scannedDevices
    val discoveredServices = bleManager.discoveredServices
    val telemetry = bleManager.telemetry
    val deviceInfo = bleManager.deviceInfo
    val syncStatus = bleManager.syncStatus
    val transferProgress = bleManager.transferProgress
    val packetLogs = bleManager.packetLogs
    val bluetoothError = bleManager.bluetoothError

    val detectedVehicle: StateFlow<DetectedVehicleProfile> = combine(
        connectionState,
        connectedDeviceName,
        deviceInfo,
        telemetry,
        settings
    ) { state, connName, info, telemetryState, userSettings ->
        VehicleClassifier.classify(
            connectionState = state,
            connectedDeviceName = connName,
            pairedDeviceName = userSettings.pairedScooterName,
            deviceInfo = info,
            manualCategoryOverrideKey = userSettings.vehicleCategoryOverride,
            selectedColorName = userSettings.vehicleColorName,
            hasTvsSmartXonnectService = telemetryState.isTvsSmartXonnectDetected
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VehicleClassifier.classify(
            connectionState = com.example.model.BleConnectionState.DISCONNECTED,
            connectedDeviceName = null,
            pairedDeviceName = null,
            deviceInfo = com.example.model.ScooterDeviceInfo(),
            manualCategoryOverrideKey = "",
            selectedColorName = "",
            hasTvsSmartXonnectService = false
        )
    )

    val gpsSpeed = ClusterRelayHub.gpsSpeedState
    val callState = ClusterRelayHub.callState
    val recentAlerts = ClusterRelayHub.recentAlerts
    val navigationState = ClusterRelayHub.navigationState
    val mediaState = ClusterRelayHub.mediaState

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionStatusSnapshot())
    val permissions: StateFlow<PermissionStatusSnapshot> = _permissions.asStateFlow()

    private val _wallpaperByteSize = MutableStateFlow<Int?>(null)
    val wallpaperByteSize: StateFlow<Int?> = _wallpaperByteSize.asStateFlow()

    private val _welcomePhotoByteSize = MutableStateFlow<Int?>(null)
    val welcomePhotoByteSize: StateFlow<Int?> = _welcomePhotoByteSize.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var cachedWallpaper: PreparedClusterImage? = null
    private var cachedWelcomePhoto: PreparedClusterImage? = null

    init {
        refreshPermissionsAndRelays()
        viewModelScope.launch {
            prefsRepo.settingsFlow.collect { userSettings ->
                _settingsLoaded.value = true
                ClusterRelayHub.enabledPackages = userSettings.enabledRelayPackages
                ClusterRelayHub.quickReplyMessage = userSettings.quickReplyMessage
                ClusterRelayHub.autoQuickReplyEnabled = userSettings.autoQuickReplyOnReject
                bleManager.desiredWelcomeName = userSettings.welcomeName
                bleManager.updateConfiguredFullRangeKm(userSettings.configuredFullRangeKm)
                bleManager.rebindProtocolCharacteristics(userSettings.protocolProfile)

                if (userSettings.savedWallpaperPath.isNotBlank() && _wallpaperByteSize.value == null) {
                    val file = File(userSettings.savedWallpaperPath)
                    if (file.exists()) _wallpaperByteSize.value = file.length().toInt()
                }
                if (userSettings.savedWelcomePhotoPath.isNotBlank() && _welcomePhotoByteSize.value == null) {
                    val file = File(userSettings.savedWelcomePhotoPath)
                    if (file.exists()) _welcomePhotoByteSize.value = file.length().toInt()
                }
            }
        }
    }

    fun refreshPermissionsAndRelays() {
        val snap = PermissionStatusSnapshot(
            hasBlePermissions = bleManager.hasBlePermissions(),
            isBluetoothEnabled = bleManager.isBluetoothEnabled(),
            hasLocationPermission = gpsTracker.hasLocationPermission(),
            hasPhonePermissions = callMonitor.hasReadPhoneStatePermission() &&
                callMonitor.hasAnswerCallsPermission(),
            isNotificationAccessGranted = isNotificationListenerEnabled()
        )
        _permissions.value = snap

        if (snap.hasLocationPermission) {
            gpsTracker.start()
        }
        if (snap.hasPhonePermissions) {
            callMonitor.start()
        }
        if (snap.isNotificationAccessGranted) {
            mediaController.refreshActiveSession()
        }
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(
            appContext.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val expected = ComponentName(appContext, ClusterNotificationListenerService::class.java)
            .flattenToString()
        return flat.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    // --- BLE Actions ---

    fun loadBondedDevices() {
        bleManager.loadBondedDevices()
    }

    fun clearBluetoothError() {
        bleManager.clearError()
    }

    fun startBleScan() {
        refreshPermissionsAndRelays()
        bleManager.startScan()
    }

    fun stopBleScan() {
        bleManager.stopScan()
    }

    fun connectScooter(address: String, name: String) {
        viewModelScope.launch {
            prefsRepo.savePairedScooter(address, name)
        }
        // Always use direct connect (autoConnect = false) for manual tap so Android connects immediately
        bleManager.connect(
            address = address,
            displayName = name,
            autoConnect = false
        )
        if (bleManager.hasBlePermissions()) {
            runCatching { ScooterConnectionService.start(appContext) }
        }
    }

    fun disconnectScooter() {
        bleManager.disconnect()
    }

    // --- Theme, Onboarding & Multi-Vehicle Profile Actions ---

    fun setDarkThemeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setDarkThemeEnabled(enabled)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            prefsRepo.setOnboardingCompleted(true)
        }
    }

    fun setVehicleCategoryOverride(category: VehicleCategory?) {
        viewModelScope.launch {
            prefsRepo.saveVehicleCategoryOverride(category?.key ?: "")
            prefsRepo.saveVehicleColorName("")
            _snackbarMessages.tryEmit(
                if (category != null) "Vehicle profile set to ${category.displayTitle}"
                else "Auto-detect enabled for connected Bluetooth device"
            )
        }
    }

    fun setVehicleColor(colorName: String) {
        viewModelScope.launch {
            prefsRepo.saveVehicleColorName(colorName)
            _snackbarMessages.tryEmit("Vehicle color updated to $colorName")
        }
    }

    fun setConfiguredFullRangeKm(rangeKm: Int) {
        bleManager.updateConfiguredFullRangeKm(rangeKm)
        viewModelScope.launch {
            prefsRepo.saveConfiguredFullRangeKm(rangeKm)
            _snackbarMessages.tryEmit("Pack range calibrated to $rangeKm km")
        }
    }

    fun setAutoConnect(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoConnect(enabled)
            _snackbarMessages.tryEmit(
                if (enabled) "Auto-connect enabled for paired vehicle" else "Auto-connect paused"
            )
        }
    }

    fun syncTimeNow() {
        bleManager.syncTimeAndDate()
        _snackbarMessages.tryEmit("Time & Date synced to vehicle")
    }

    fun syncAllNow() {
        bleManager.requestFullSyncNow()
        _snackbarMessages.tryEmit("Syncing scooter info & user edits…")
    }

    // --- GPS Actions ---

    fun startGpsTracking() {
        refreshPermissionsAndRelays()
        if (gpsTracker.hasLocationPermission()) {
            gpsTracker.start()
            _snackbarMessages.tryEmit("GPS speedometer started")
        }
    }

    fun resetPeakSpeed() {
        gpsTracker.resetPeak()
    }

    // --- Relay Actions (Calls, Quick Reply, Notifications, Media, Navigation) ---

    fun saveQuickReply(message: String, autoReply: Boolean) {
        viewModelScope.launch {
            prefsRepo.saveQuickReplyConfig(message, autoReply)
            _snackbarMessages.tryEmit("Quick reply saved")
        }
    }

    fun triggerCallReject() {
        val result = callMonitor.rejectCallFromCluster()
        _snackbarMessages.tryEmit(result)
    }

    fun openQuickReplySmsComposer() {
        callMonitor.openQuickReplySmsComposer(
            number = callState.value.callerNumber,
            message = settings.value.quickReplyMessage
        )
    }

    fun toggleRelayPackage(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.toggleRelayPackage(packageName, enabled)
        }
    }

    fun clearAlertHistory() {
        ClusterRelayHub.clearAlerts()
    }

    fun mediaPrev() = mediaController.skipPrevious()
    fun mediaPlayPause() = mediaController.togglePlayPause()
    fun mediaNext() = mediaController.skipNext()
    fun refreshMediaSession() {
        mediaController.refreshActiveSession()
        _snackbarMessages.tryEmit("Checked active media sessions")
    }

    fun launchGoogleMaps() {
        val launchIntent = appContext.packageManager
            .getLaunchIntentForPackage("com.google.android.apps.maps")
            ?: Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="))
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { appContext.startActivity(launchIntent) }
            .onFailure { _snackbarMessages.tryEmit("Maps app not installed on this device") }
    }

    // --- Cluster Studio Actions (Wallpaper, Welcome Name, Welcome Photo) ---

    fun updateResolutionPreset(preset: ClusterResolutionPreset) {
        viewModelScope.launch {
            val updated = settings.value.protocolProfile.copy(resolutionPreset = preset)
            prefsRepo.saveProtocolProfile(updated)
        }
    }

    fun onImagePickedFromGallery(target: ClusterImageTarget, uri: Uri, quality: Int) {
        viewModelScope.launch {
            val preset = settings.value.protocolProfile.resolutionPreset
            val result = ClusterImageEncoder.prepareImageFromUri(
                context = appContext,
                uri = uri,
                target = target,
                preset = preset,
                quality = quality
            )
            result.onSuccess { prepared ->
                when (target) {
                    ClusterImageTarget.WALLPAPER -> {
                        cachedWallpaper = prepared
                        _wallpaperByteSize.value = prepared.compressedBytes.size
                        prefsRepo.saveWallpaperPath(prepared.localFilePath)
                    }
                    ClusterImageTarget.WELCOME_PHOTO -> {
                        cachedWelcomePhoto = prepared
                        _welcomePhotoByteSize.value = prepared.compressedBytes.size
                        prefsRepo.saveWelcomePhotoPath(prepared.localFilePath)
                    }
                }
                _snackbarMessages.tryEmit(
                    "${target.label} compressed (${prepared.compressedBytes.size / 1024} KB)"
                )
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Image error: ${err.message}")
            }
        }
    }

    fun sendClusterImageToScooter(target: ClusterImageTarget, quality: Int) {
        viewModelScope.launch {
            val preset = settings.value.protocolProfile.resolutionPreset
            val existing = when (target) {
                ClusterImageTarget.WALLPAPER -> cachedWallpaper
                ClusterImageTarget.WELCOME_PHOTO -> cachedWelcomePhoto
            }
            val path = when (target) {
                ClusterImageTarget.WALLPAPER -> settings.value.savedWallpaperPath
                ClusterImageTarget.WELCOME_PHOTO -> settings.value.savedWelcomePhotoPath
            }
            val prepared = if (existing != null && existing.width == preset.width && existing.quality == quality) {
                existing
            } else if (path.isNotBlank()) {
                ClusterImageEncoder.loadPreparedFileBytes(path, preset, quality).getOrNull()
            } else {
                null
            }

            if (prepared == null) {
                _snackbarMessages.tryEmit("Pick a photo from gallery first")
                return@launch
            }
            bleManager.sendClusterImage(target, prepared)
        }
    }

    fun cancelImageTransfer() {
        bleManager.cancelImageTransfer()
    }

    fun saveAndSendWelcomeName(name: String) {
        val trimmed = name.trim().take(20)
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            prefsRepo.saveWelcomeName(trimmed)
            bleManager.sendWelcomeName(trimmed)
            val msg = if (connectionState.value == com.example.model.BleConnectionState.CONNECTED) {
                "Welcome Name \"$trimmed\" synced to scooter!"
            } else {
                "Welcome Name \"$trimmed\" saved — will auto-sync when connected"
            }
            _snackbarMessages.tryEmit(msg)
        }
    }

    // --- BLE Protocol Lab Actions ---

    fun saveProtocolProfile(profile: ProtocolProfile) {
        viewModelScope.launch {
            prefsRepo.saveProtocolProfile(profile)
            bleManager.rebindProtocolCharacteristics(profile)
            bleManager.sendTpmsThresholds(profile.frontMinPsi, profile.rearMinPsi)
            val msg = if (connectionState.value == com.example.model.BleConnectionState.CONNECTED) {
                "Settings & TPMS thresholds synced to scooter!"
            } else {
                "Settings saved — TPMS thresholds queued for next BLE connect"
            }
            _snackbarMessages.tryEmit(msg)
        }
    }

    fun sendRawHexPacket(hex: String) {
        bleManager.sendRawHexPacket(hex)
    }

    fun clearHexLogs() {
        bleManager.clearLogs()
    }

    override fun onCleared() {
        gpsTracker.stop()
        callMonitor.stop()
        super.onCleared()
    }
}
