package com.example.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.model.BleConnectionState
import com.example.model.CallStatus
import com.example.model.ClusterImageTarget
import com.example.model.CollectedCharSnapshot
import com.example.model.GattCharacteristicInfo
import com.example.model.GattServiceInfo
import com.example.model.HexPacketLog
import com.example.model.ImageTransferProgress
import com.example.model.JoystickCommand
import com.example.model.MediaPlaybackState
import com.example.model.NavigationState
import com.example.model.PacketDirection
import com.example.model.ProtocolProfile
import com.example.model.ScannedScooterDevice
import com.example.model.ScooterDeviceInfo
import com.example.model.ScooterTelemetry
import com.example.model.SyncStatusState
import com.example.model.VehicleClassifier
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Singleton BLE GATT Client Engine for TVS iQube & BLE scooter clusters.
 * Handles BLE scanning + bonded devices, reliable direct connect with GATT-133 retry,
 * bonding/pairing observation, MTU negotiation with fallback service discovery,
 * CCCD notification subscriptions, serialized packet writes, and chunked image upload.
 */
@SuppressLint("MissingPermission")
class ScooterBleManager(private val appContext: Context) {

    companion object {
        private const val TAG = "ScooterBleManager"
        private const val MAX_LOG_ENTRIES = 120
        private const val MAX_CONNECT_RETRIES = 2
        private const val CONNECT_TIMEOUT_MS = 15_000L

        @Volatile
        private var instance: ScooterBleManager? = null

        fun getInstance(context: Context): ScooterBleManager =
            instance ?: synchronized(this) {
                instance ?: ScooterBleManager(context.applicationContext).also { instance = it }
            }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _connectionState = MutableStateFlow(BleConnectionState.DISCONNECTED)
    val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    private val _connectionStatusDetail = MutableStateFlow("Tap Connect to pair via BLE")
    val connectionStatusDetail: StateFlow<String> = _connectionStatusDetail.asStateFlow()

    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    val connectedDeviceName: StateFlow<String?> = _connectedDeviceName.asStateFlow()

    private val _connectedDeviceAddress = MutableStateFlow<String?>(null)
    val connectedDeviceAddress: StateFlow<String?> = _connectedDeviceAddress.asStateFlow()

    private val _scannedDevices = MutableStateFlow<List<ScannedScooterDevice>>(emptyList())
    val scannedDevices: StateFlow<List<ScannedScooterDevice>> = _scannedDevices.asStateFlow()

    private val _discoveredServices = MutableStateFlow<List<GattServiceInfo>>(emptyList())
    val discoveredServices: StateFlow<List<GattServiceInfo>> = _discoveredServices.asStateFlow()

    private val _telemetry = MutableStateFlow(ScooterTelemetry())
    val telemetry: StateFlow<ScooterTelemetry> = _telemetry.asStateFlow()

    private val _deviceInfo = MutableStateFlow(ScooterDeviceInfo())
    val deviceInfo: StateFlow<ScooterDeviceInfo> = _deviceInfo.asStateFlow()

    private val _syncStatus = MutableStateFlow(SyncStatusState())
    val syncStatus: StateFlow<SyncStatusState> = _syncStatus.asStateFlow()

    private val _transferProgress = MutableStateFlow(ImageTransferProgress())
    val transferProgress: StateFlow<ImageTransferProgress> = _transferProgress.asStateFlow()

    private val _packetLogs = MutableStateFlow<List<HexPacketLog>>(emptyList())
    val packetLogs: StateFlow<List<HexPacketLog>> = _packetLogs.asStateFlow()

    private val _joystickEvents = MutableSharedFlow<JoystickCommand>(extraBufferCapacity = 16)
    val joystickEvents: SharedFlow<JoystickCommand> = _joystickEvents.asSharedFlow()

    private val _bluetoothError = MutableStateFlow<String?>(null)
    val bluetoothError: StateFlow<String?> = _bluetoothError.asStateFlow()

    @Volatile
    var activeProfile: ProtocolProfile = ProtocolProfile()

    @Volatile
    var desiredWelcomeName: String = "Rider"

    @Volatile
    var configuredFullRangeKm: Int = 100

    @Volatile
    var userRequestedDisconnect: Boolean = false
        private set

    // Dynamic charging rate tracking (for scooters without a dedicated charging flag byte)
    private var chargeBaselinePct: Int? = null
    private var chargeBaselineTimeMs: Long = 0L
    private var lastObservedBatteryPct: Int? = null

    // Queue of edits made while offline — automatically flushed to scooter upon BLE connect
    private data class PendingEdit(val label: String, val packetProvider: () -> ByteArray)
    private val pendingEdits = ConcurrentHashMap<String, PendingEdit>()

    // Cache actual scanned/bonded BluetoothDevice objects to preserve BLE address type (public vs random)
    private val cachedDevices = ConcurrentHashMap<String, BluetoothDevice>()

    private var bluetoothGatt: BluetoothGatt? = null
    private var activeWriteChar: BluetoothGattCharacteristic? = null
    private var activeMediaChar: BluetoothGattCharacteristic? = null
    private var currentTimeChar: BluetoothGattCharacteristic? = null
    private var batteryLevelChar: BluetoothGattCharacteristic? = null
    private var isTvsSmartXonnectLink: Boolean = false

    private var scanJob: Job? = null
    private var connectJob: Job? = null
    private var connectTimeoutJob: Job? = null
    private var mtuFallbackJob: Job? = null
    private var fullSyncJob: Job? = null
    private var tvsHeartbeatJob: Job? = null
    private var transferJob: Job? = null
    private var rssiJob: Job? = null

    private var currentConnectRetry = 0
    private var targetConnectAddress: String? = null
    private var targetConnectName: String? = null
    private val servicesDiscoveryStarted = AtomicBoolean(false)

    private val writeMutex = Mutex()
    private var pendingWriteDeferred: CompletableDeferred<Boolean>? = null
    private var pendingReadDeferred: CompletableDeferred<ByteArray?>? = null
    private var pendingDescriptorDeferred: CompletableDeferred<Boolean>? = null
    private val logIdGen = AtomicLong(1L)

    private val bondReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != BluetoothDevice.ACTION_BOND_STATE_CHANGED) return
            val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            }
            val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)
            val addr = device?.address ?: return
            if (addr != _connectedDeviceAddress.value && addr != targetConnectAddress) return

            when (bondState) {
                BluetoothDevice.BOND_BONDING -> {
                    _connectionStatusDetail.value = "Pairing… Confirm PIN on scooter TFT / phone"
                    appendLog(PacketDirection.INFO, "BOND", "", "Bonding started with $addr")
                }
                BluetoothDevice.BOND_BONDED -> {
                    _connectionStatusDetail.value = "Paired! Discovering scooter services…"
                    appendLog(PacketDirection.INFO, "BOND", "", "Bonding succeeded with $addr")
                    val gatt = bluetoothGatt
                    if (gatt != null && _connectionState.value == BleConnectionState.CONNECTED) {
                        scope.launch {
                            delay(300L)
                            withContext(Dispatchers.Main) {
                                runCatching { gatt.discoverServices() }
                            }
                        }
                    }
                }
                BluetoothDevice.BOND_NONE -> {
                    appendLog(PacketDirection.INFO, "BOND", "", "Bonding not completed for $addr")
                }
            }
        }
    }

    init {
        val filter = IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(bondReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            appContext.registerReceiver(bondReceiver, filter)
        }
    }

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    fun hasBlePermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    fun clearError() {
        _bluetoothError.value = null
    }

    fun clearLogs() {
        _packetLogs.value = emptyList()
    }

    fun updateConfiguredFullRangeKm(rangeKm: Int) {
        val clamped = rangeKm.coerceIn(40, 250)
        configuredFullRangeKm = clamped
        _telemetry.update { current ->
            val pct = current.batteryPercent
            if (pct != null && current.rangeSource != "Cluster DTE (0x13)") {
                val estExact = (pct * clamped) / 100f
                current.copy(
                    estimatedRangeKm = kotlin.math.round(estExact).toInt(),
                    estimatedRangeExactKm = estExact,
                    rangeSource = "Est. (${clamped}km pack)"
                )
            } else {
                current
            }
        }
    }

    /** Loads already-paired Bluetooth devices from Android Settings so bonded iQubes show immediately. */
    fun loadBondedDevices() {
        if (!hasBlePermissions()) return
        val bonded = runCatching { bluetoothAdapter?.bondedDevices.orEmpty() }.getOrDefault(emptySet())
        if (bonded.isEmpty()) return

        val bondedUi = bonded.mapNotNull { dev ->
            val addr = dev.address ?: return@mapNotNull null
            cachedDevices[addr] = dev
            val name = dev.name ?: "Paired Device"
            val (isVehicle, badge) = VehicleClassifier.classifyScanBadge(name)
            // Include BLE, Dual-mode, Unknown-type, or any vehicle-named paired device
            val isBleCapable = dev.type != BluetoothDevice.DEVICE_TYPE_CLASSIC || isVehicle
            if (!isBleCapable) return@mapNotNull null
            ScannedScooterDevice(
                name = name,
                address = addr,
                rssi = -50,
                isLikelyIqube = isVehicle,
                isBonded = true,
                deviceBadge = badge
            )
        }

        if (bondedUi.isNotEmpty()) {
            _scannedDevices.update { current ->
                val merged = (current.filterNot { existing -> bondedUi.any { it.address == existing.address } } + bondedUi)
                merged.sortedWith(
                    compareByDescending<ScannedScooterDevice> { it.isLikelyIqube }
                        .thenByDescending { it.isBonded }
                        .thenByDescending { it.rssi }
                )
            }
        }
    }

    fun startScan(durationMs: Long = 15_000L) {
        if (!hasBlePermissions()) {
            _bluetoothError.value = "Bluetooth permissions required to scan for your iQube."
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _bluetoothError.value = "Please turn on Bluetooth to scan for scooters."
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            _bluetoothError.value = "BLE Scanner unavailable on this device."
            return
        }

        stopScan()
        _bluetoothError.value = null
        _scannedDevices.value = emptyList()
        loadBondedDevices()

        if (_connectionState.value == BleConnectionState.DISCONNECTED) {
            _connectionState.value = BleConnectionState.SCANNING
            _connectionStatusDetail.value = "Scanning nearby BLE scooters…"
        }
        appendLog(PacketDirection.INFO, "SCAN", "", "Started BLE scan (${durationMs / 1000}s)")

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            scanner.startScan(null, settings, scanCallback)
        }.onFailure { err ->
            _bluetoothError.value = "BLE scan failed: ${err.message}"
            _connectionState.value = BleConnectionState.DISCONNECTED
            _connectionStatusDetail.value = "Scan failed"
            return
        }

        scanJob = scope.launch {
            delay(durationMs)
            stopScan()
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        if (hasBlePermissions()) {
            runCatching { bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback) }
        }
        if (_connectionState.value == BleConnectionState.SCANNING) {
            _connectionState.value = BleConnectionState.DISCONNECTED
            _connectionStatusDetail.value = "Tap Connect to pair via BLE"
        }
    }

    /**
     * Connects to a BLE scooter.
     * IMPORTANT: Always use autoConnect = false for explicit user taps so Android connects
     * immediately instead of hanging in passive background scan mode.
     */
    fun connect(address: String, displayName: String? = null, autoConnect: Boolean = false) {
        if (!hasBlePermissions()) {
            _bluetoothError.value = "Bluetooth Connect permission required."
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _bluetoothError.value = "Turn on Bluetooth before connecting."
            return
        }
        if (address.isBlank()) return

        // Avoid cancelling an active handshake to the exact same scooter
        if ((_connectionState.value == BleConnectionState.CONNECTING ||
                _connectionState.value == BleConnectionState.CONNECTED) &&
            _connectedDeviceAddress.value.equals(address, ignoreCase = true)
        ) {
            return
        }

        userRequestedDisconnect = false
        targetConnectAddress = address
        targetConnectName = displayName
        currentConnectRetry = 0

        connectJob?.cancel()
        connectJob = scope.launch {
            performConnectAttempt(
                address = address,
                displayName = displayName,
                autoConnect = autoConnect,
                transport = BluetoothDevice.TRANSPORT_LE
            )
        }
    }

    private suspend fun performConnectAttempt(
        address: String,
        displayName: String?,
        autoConnect: Boolean,
        transport: Int
    ) {
        val adapter = bluetoothAdapter ?: return

        // 1. Stop any active BLE scan and let the radio settle (prevents Android GATT error 133)
        stopScan()
        disconnectInternal(keepStateConnecting = true)

        val device: BluetoothDevice = cachedDevices[address] ?: try {
            adapter.getRemoteDevice(address)
        } catch (e: IllegalArgumentException) {
            _bluetoothError.value = "Invalid scooter MAC address: $address"
            _connectionState.value = BleConnectionState.DISCONNECTED
            _connectionStatusDetail.value = "Invalid MAC address"
            return
        }

        val previousAddress = _connectedDeviceAddress.value
        if (previousAddress != null && !previousAddress.equals(address, ignoreCase = true)) {
            _deviceInfo.value = ScooterDeviceInfo()
            _telemetry.value = ScooterTelemetry()
        }

        _bluetoothError.value = null
        _connectionState.value = BleConnectionState.CONNECTING
        _connectedDeviceAddress.value = address
        val resolvedName = displayName?.takeIf { it.isNotBlank() } ?: device.name ?: "Bluetooth Device"
        _connectedDeviceName.value = resolvedName
        servicesDiscoveryStarted.set(false)

        val transportLabel = if (transport == BluetoothDevice.TRANSPORT_LE) "LE" else "AUTO"
        _connectionStatusDetail.value = if (currentConnectRetry == 0) {
            "Connecting to $resolvedName…"
        } else {
            "Retrying ($currentConnectRetry/$MAX_CONNECT_RETRIES, $transportLabel)…"
        }

        appendLog(
            PacketDirection.INFO,
            "GATT",
            "",
            "Connecting to $resolvedName ($address, auto=$autoConnect, transport=$transportLabel, bond=${device.bondState})"
        )

        // Critical settle delay after stopScan() / gatt.close() for Xiaomi, Samsung, OnePlus, Realme BLE stacks
        delay(300L)

        // Initiate connectGatt on Main thread (recommended by Android BLE stack)
        val gatt = withContext(Dispatchers.Main) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                device.connectGatt(appContext, autoConnect, gattCallback, transport)
            } else {
                device.connectGatt(appContext, autoConnect, gattCallback)
            }
        }

        if (gatt == null) {
            _bluetoothError.value = "Android Bluetooth returned null GATT handle. Toggle Bluetooth OFF/ON and retry."
            _connectionState.value = BleConnectionState.DISCONNECTED
            _connectionStatusDetail.value = "Connection failed"
            return
        }

        bluetoothGatt = gatt

        // Guard against stuck CONNECTING state when using direct connect
        connectTimeoutJob?.cancel()
        if (!autoConnect) {
            connectTimeoutJob = scope.launch {
                delay(CONNECT_TIMEOUT_MS)
                if (_connectionState.value == BleConnectionState.CONNECTING && bluetoothGatt === gatt) {
                    appendLog(PacketDirection.INFO, "GATT", "", "Connection timed out after ${CONNECT_TIMEOUT_MS / 1000}s")
                    if (currentConnectRetry < MAX_CONNECT_RETRIES) {
                        currentConnectRetry++
                        val nextTransport = if (currentConnectRetry == MAX_CONNECT_RETRIES) {
                            BluetoothDevice.TRANSPORT_AUTO
                        } else {
                            BluetoothDevice.TRANSPORT_LE
                        }
                        performConnectAttempt(address, resolvedName, autoConnect = false, transport = nextTransport)
                    } else {
                        disconnectInternal(keepStateConnecting = false)
                        _bluetoothError.value =
                            "Scooter didn't respond (timeout). Keep ignition ON, close official TVS Connect app if running, and retry."
                        _connectionStatusDetail.value = "Connection timed out"
                    }
                }
            }
        }
    }

    fun disconnect() {
        userRequestedDisconnect = true
        connectJob?.cancel()
        connectTimeoutJob?.cancel()
        mtuFallbackJob?.cancel()
        cancelImageTransfer()
        disconnectInternal(keepStateConnecting = false)
        _connectionStatusDetail.value = "Disconnected"
        appendLog(PacketDirection.INFO, "GATT", "", "Disconnected by user")
    }

    private fun disconnectInternal(keepStateConnecting: Boolean) {
        connectTimeoutJob?.cancel()
        mtuFallbackJob?.cancel()
        fullSyncJob?.cancel()
        tvsHeartbeatJob?.cancel()
        tvsHeartbeatJob = null
        rssiJob?.cancel()
        rssiJob = null
        activeWriteChar = null
        activeMediaChar = null
        currentTimeChar = null
        batteryLevelChar = null
        isTvsSmartXonnectLink = false
        chargeBaselinePct = null
        chargeBaselineTimeMs = 0L
        lastObservedBatteryPct = null
        pendingWriteDeferred?.complete(false)
        pendingReadDeferred?.complete(null)
        pendingDescriptorDeferred?.complete(false)

        val oldGatt = bluetoothGatt
        bluetoothGatt = null
        if (oldGatt != null && hasBlePermissions()) {
            runCatching {
                oldGatt.disconnect()
                oldGatt.close()
            }
        }
        _discoveredServices.value = emptyList()
        if (!keepStateConnecting) {
            _connectionState.value = BleConnectionState.DISCONNECTED
            _telemetry.update { it.copy(rssiDbm = null) }
            _syncStatus.update {
                it.copy(
                    isSyncing = false,
                    syncStepMessage = if (pendingEdits.isNotEmpty()) {
                        "${pendingEdits.size} edit(s) queued for next connect"
                    } else {
                        "Idle"
                    },
                    pendingEditsCount = pendingEdits.size
                )
            }
        }
    }

    /** Clears Android's internal GATT attribute cache to recover from error 133 / stale services. */
    private fun refreshGattCache(gatt: BluetoothGatt) {
        runCatching {
            val method = gatt.javaClass.getMethod("refresh")
            method.invoke(gatt)
        }
    }

    fun rebindProtocolCharacteristics(profile: ProtocolProfile) {
        val oldProfile = activeProfile
        activeProfile = profile
        val gatt = bluetoothGatt ?: return
        if (_connectionState.value == BleConnectionState.CONNECTED &&
            (oldProfile.commandWriteCharUuid != profile.commandWriteCharUuid ||
                oldProfile.telemetryNotifyCharUuid != profile.telemetryNotifyCharUuid ||
                oldProfile.mediaTransferCharUuid != profile.mediaTransferCharUuid)
        ) {
            resolveCharacteristics(gatt)
        }
    }

    fun requestFullSyncNow() {
        val gatt = bluetoothGatt
        if (gatt != null && _connectionState.value == BleConnectionState.CONNECTED) {
            resolveCharacteristics(gatt)
        } else {
            _syncStatus.update {
                it.copy(
                    syncStepMessage = "Connect scooter to sync",
                    pendingEditsCount = pendingEdits.size
                )
            }
        }
    }

    // --- High-level Scooter Commands & Bidirectional Edit Sync ---

    fun syncTimeAndDate() {
        scope.launch {
            syncTimeAndDateSuspend()
        }
    }

    private suspend fun syncTimeAndDateSuspend(): Boolean {
        val now = Calendar.getInstance()
        val ctsChar = currentTimeChar
        var sent = false
        if (ctsChar != null) {
            val sigBytes = IqubeBleProtocol.encodeStandardCurrentTime(now)
            sent = writeCharacteristic(ctsChar, sigBytes, "Time Sync (0x2A2B)")
        }
        val cmdChar = activeWriteChar
        if (cmdChar != null) {
            val timeBytes = if (isTvsSmartXonnectLink) {
                IqubeBleProtocol.encodeTvsTimeHeartbeat(now)
            } else {
                IqubeBleProtocol.encodeClusterTimeSync(now)
            }
            val label = if (isTvsSmartXonnectLink) "TVS Time Heartbeat (0x4A)" else "Cluster Time & Date Sync"
            sent = writeCharacteristic(cmdChar, timeBytes, label) || sent
        }
        if (sent) {
            _telemetry.update { it.copy(lastTimeSyncedMs = System.currentTimeMillis()) }
        } else {
            appendLog(
                PacketDirection.INFO,
                "TIME",
                IqubeBleProtocol.bytesToHexString(IqubeBleProtocol.encodeTvsTimeHeartbeat(now)),
                "Encoded TVS 0x4A time frame (connect vehicle to transmit)"
            )
        }
        return sent
    }

    fun sendCallAlert(status: CallStatus, callerName: String?, callerNumber: String?) {
        scope.launch {
            val display = callerName?.takeIf { it.isNotBlank() }
                ?: callerNumber?.takeIf { it.isNotBlank() }
                ?: "Incoming Call"
            val packet = if (isTvsSmartXonnectLink) {
                val text = when (status) {
                    CallStatus.IDLE -> ""
                    CallStatus.MISSED -> "Missed: $display"
                    else -> display
                }
                IqubeBleProtocol.encodeTvsCallFrame(text)
            } else {
                IqubeBleProtocol.encodeCallAlert(status, callerName, callerNumber)
            }
            val label = "Call ${status.name}: $display"
            writeCommandOrLog(packet, label)
        }
    }

    fun sendAppNotification(appName: String, title: String, message: String): Boolean {
        val packet = if (isTvsSmartXonnectLink) {
            val compact = if (title.isNotBlank()) "$title: $message" else message
            IqubeBleProtocol.encodeTvsMessageFrame(compact)
        } else {
            IqubeBleProtocol.encodeAppNotification(appName, title, message)
        }
        val connected = _connectionState.value == BleConnectionState.CONNECTED && activeWriteChar != null
        scope.launch {
            writeCommandOrLog(packet, "Alert [$appName]: $title")
        }
        return connected
    }

    fun sendNavigationUpdate(nav: NavigationState) {
        scope.launch {
            val packet = IqubeBleProtocol.encodeNavigation(nav)
            writeCommandOrLog(packet, "Nav: ${nav.maneuver.label} ${nav.distanceText}")
        }
    }

    fun sendMediaInfo(media: MediaPlaybackState) {
        scope.launch {
            val packet = if (isTvsSmartXonnectLink) {
                val track = media.title.ifBlank { media.artist }.ifBlank { "Playing" }
                IqubeBleProtocol.encodeTvsMediaFrame(track)
            } else {
                IqubeBleProtocol.encodeMediaInfo(media)
            }
            writeCommandOrLog(packet, "Media: ${media.title}")
        }
    }

    fun sendWelcomeName(name: String) {
        val trimmed = name.trim().take(20)
        desiredWelcomeName = trimmed
        queueOrWriteEditableSetting(
            key = "welcome_name",
            label = "Welcome Name -> \"$trimmed\"",
            packetProvider = { IqubeBleProtocol.encodeWelcomeName(trimmed, activeProfile) }
        )
    }

    fun sendTpmsThresholds(frontMinPsi: Float, rearMinPsi: Float) {
        queueOrWriteEditableSetting(
            key = "tpms_thresholds",
            label = "TPMS Thresholds (F:${frontMinPsi.toInt()} / R:${rearMinPsi.toInt()} PSI)",
            packetProvider = { IqubeBleProtocol.encodeTpmsThresholds(frontMinPsi, rearMinPsi) }
        )
    }

    private fun queueOrWriteEditableSetting(
        key: String,
        label: String,
        packetProvider: () -> ByteArray
    ) {
        scope.launch {
            val packet = packetProvider()
            val cmdChar = activeWriteChar
            if (cmdChar != null && _connectionState.value == BleConnectionState.CONNECTED) {
                val ok = writeCharacteristic(cmdChar, packet, "Sync Edit: $label")
                if (ok) {
                    pendingEdits.remove(key)
                    _syncStatus.update {
                        it.copy(
                            pendingEditsCount = pendingEdits.size,
                            lastSyncedEditNote = "Synced: $label",
                            lastFullSyncMs = System.currentTimeMillis()
                        )
                    }
                    return@launch
                }
            }
            // Queue for immediate auto-sync as soon as scooter connects
            pendingEdits[key] = PendingEdit(label, packetProvider)
            appendLog(
                PacketDirection.INFO,
                "SYNC-Q",
                IqubeBleProtocol.bytesToHexString(packet),
                "Queued edit ($label) — auto-syncs when BLE connects"
            )
            _syncStatus.update {
                it.copy(
                    pendingEditsCount = pendingEdits.size,
                    lastSyncedEditNote = "Queued for scooter: $label"
                )
            }
        }
    }

    fun sendRawHexPacket(hexInput: String, targetCharUuid: String? = null) {
        scope.launch {
            val bytes = IqubeBleProtocol.hexStringToBytes(hexInput)
            if (bytes.isEmpty()) {
                _bluetoothError.value = "Enter valid hex bytes (e.g. AA 31 05 52 69 64 65 72)"
                return@launch
            }
            val targetChar = targetCharUuid?.takeIf { it.isNotBlank() }?.let { findCharByUuid(it) }
                ?: activeWriteChar
            if (targetChar != null && _connectionState.value == BleConnectionState.CONNECTED) {
                writeCharacteristic(targetChar, bytes, "Manual Hex TX")
            } else {
                appendLog(
                    PacketDirection.INFO,
                    "MANUAL",
                    IqubeBleProtocol.bytesToHexString(bytes),
                    "Not connected to writable GATT characteristic"
                )
            }
        }
    }

    fun sendClusterImage(
        target: ClusterImageTarget,
        image: PreparedClusterImage
    ) {
        if (_connectionState.value != BleConnectionState.CONNECTED) {
            _transferProgress.value = ImageTransferProgress(
                target = target,
                isTransferring = false,
                progressPercent = 0,
                totalBytes = image.compressedBytes.size,
                statusMessage = "Connect to your iQube via BLE first to upload ${target.label}"
            )
            return
        }

        val targetChar = activeMediaChar ?: activeWriteChar
        if (targetChar == null) {
            _transferProgress.value = ImageTransferProgress(
                target = target,
                isTransferring = false,
                progressPercent = 0,
                totalBytes = image.compressedBytes.size,
                statusMessage = "No writable GATT characteristic mapped — assign one in BLE Lab"
            )
            return
        }

        transferJob?.cancel()
        transferJob = scope.launch {
            val payload = image.compressedBytes
            val mtu = _telemetry.value.negotiatedMtu.coerceAtLeast(23)
            val chunkDataSize = (mtu - 10).coerceIn(16, 480)
            val totalChunks = (payload.size + chunkDataSize - 1) / chunkDataSize
            val startTimeMs = System.currentTimeMillis()

            _transferProgress.value = ImageTransferProgress(
                target = target,
                isTransferring = true,
                progressPercent = 0,
                bytesSent = 0,
                totalBytes = payload.size,
                chunksSent = 0,
                totalChunks = totalChunks,
                speedKbps = 0f,
                statusMessage = "Starting ${target.label} transfer…"
            )

            val startFrame = IqubeBleProtocol.encodeImageStartFrame(
                target = target,
                totalBytes = payload.size,
                width = image.width,
                height = image.height,
                totalChunks = totalChunks,
                profile = activeProfile
            )
            val startOk = writeCharacteristic(targetChar, startFrame, "${target.label} START")
            if (!startOk) {
                _transferProgress.update {
                    it.copy(isTransferring = false, statusMessage = "Failed to send START packet")
                }
                return@launch
            }

            var bytesSent = 0
            for (chunkIndex in 0 until totalChunks) {
                val offset = chunkIndex * chunkDataSize
                val end = minOf(offset + chunkDataSize, payload.size)
                val slice = payload.copyOfRange(offset, end)
                val frame = IqubeBleProtocol.encodeImageChunkFrame(
                    target = target,
                    chunkIndex = chunkIndex,
                    chunkBytes = slice,
                    profile = activeProfile
                )
                val ok = writeCharacteristic(
                    characteristic = targetChar,
                    data = frame,
                    note = if (chunkIndex == 0 || chunkIndex == totalChunks - 1) {
                        "${target.label} chunk ${chunkIndex + 1}/$totalChunks"
                    } else null
                )
                if (!ok) {
                    _transferProgress.update {
                        it.copy(
                            isTransferring = false,
                            statusMessage = "Transfer interrupted at chunk ${chunkIndex + 1}/$totalChunks"
                        )
                    }
                    return@launch
                }

                bytesSent += slice.size
                val pct = ((bytesSent * 100L) / payload.size.coerceAtLeast(1)).toInt().coerceIn(0, 99)
                val elapsedSec = ((System.currentTimeMillis() - startTimeMs) / 1000f).coerceAtLeast(0.1f)
                val kbps = (bytesSent / 1024f) / elapsedSec

                _transferProgress.value = ImageTransferProgress(
                    target = target,
                    isTransferring = true,
                    progressPercent = pct,
                    bytesSent = bytesSent,
                    totalBytes = payload.size,
                    chunksSent = chunkIndex + 1,
                    totalChunks = totalChunks,
                    speedKbps = kbps,
                    statusMessage = "Uploading ${chunkIndex + 1}/$totalChunks chunks…"
                )
            }

            val fullCrc = IqubeBleProtocol.computeFullChecksum(payload)
            val commitFrame = IqubeBleProtocol.encodeImageCommitFrame(target, fullCrc, activeProfile)
            val commitOk = writeCharacteristic(targetChar, commitFrame, "${target.label} COMMIT")

            val elapsedSec = ((System.currentTimeMillis() - startTimeMs) / 1000f).coerceAtLeast(0.1f)
            _transferProgress.value = ImageTransferProgress(
                target = target,
                isTransferring = false,
                progressPercent = if (commitOk) 100 else _transferProgress.value.progressPercent,
                bytesSent = payload.size,
                totalBytes = payload.size,
                chunksSent = totalChunks,
                totalChunks = totalChunks,
                speedKbps = (payload.size / 1024f) / elapsedSec,
                statusMessage = if (commitOk) {
                    "${target.label} uploaded (100%)"
                } else {
                    "Commit packet failed"
                }
            )
        }
    }

    fun cancelImageTransfer() {
        transferJob?.cancel()
        transferJob = null
        if (_transferProgress.value.isTransferring) {
            _transferProgress.update {
                it.copy(isTransferring = false, statusMessage = "Transfer cancelled")
            }
        }
    }

    // --- Internal BLE Mechanics ---

    private suspend fun writeCommandOrLog(packet: ByteArray, note: String) {
        val cmdChar = activeWriteChar
        if (cmdChar != null && _connectionState.value == BleConnectionState.CONNECTED) {
            writeCharacteristic(cmdChar, packet, note)
        } else {
            appendLog(
                PacketDirection.INFO,
                "QUEUE",
                IqubeBleProtocol.bytesToHexString(packet),
                "$note (disconnected — frame ready)"
            )
        }
    }

    private suspend fun writeCharacteristic(
        characteristic: BluetoothGattCharacteristic,
        data: ByteArray,
        note: String?
    ): Boolean = writeMutex.withLock {
        val gatt = bluetoothGatt ?: return false
        if (!hasBlePermissions()) return false

        val props = characteristic.properties
        val writeType = if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0 &&
            (props and BluetoothGattCharacteristic.PROPERTY_WRITE) == 0
        ) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }

        val deferred = CompletableDeferred<Boolean>()
        pendingWriteDeferred = deferred

        val initiated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(characteristic, data, writeType) ==
                BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            characteristic.writeType = writeType
            @Suppress("DEPRECATION")
            characteristic.value = data
            @Suppress("DEPRECATION")
            gatt.writeCharacteristic(characteristic)
        }

        if (!initiated) {
            pendingWriteDeferred = null
            return false
        }

        if (note != null) {
            appendLog(
                PacketDirection.TX,
                IqubeBleProtocol.shortUuid(characteristic.uuid),
                IqubeBleProtocol.bytesToHexString(data),
                note
            )
        }

        val ok = withTimeoutOrNull(2_500L) { deferred.await() } ?: false
        pendingWriteDeferred = null
        ok
    }

    private suspend fun readCharacteristic(
        characteristic: BluetoothGattCharacteristic
    ): ByteArray? = writeMutex.withLock {
        val gatt = bluetoothGatt ?: return null
        if (!hasBlePermissions()) return null

        val deferred = CompletableDeferred<ByteArray?>()
        pendingReadDeferred = deferred

        val initiated = runCatching { gatt.readCharacteristic(characteristic) }.getOrDefault(false)
        if (!initiated) {
            pendingReadDeferred = null
            return null
        }

        val data = withTimeoutOrNull(2_000L) { deferred.await() }
        pendingReadDeferred = null
        data
    }

    private suspend fun enableNotifications(characteristic: BluetoothGattCharacteristic): Boolean =
        writeMutex.withLock {
            val gatt = bluetoothGatt ?: return false
            if (!hasBlePermissions()) return false

            gatt.setCharacteristicNotification(characteristic, true)
            val descriptor = characteristic.getDescriptor(IqubeBleProtocol.CCCD_UUID) ?: return true
            val value = if ((characteristic.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) {
                BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            } else {
                BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            }

            val deferred = CompletableDeferred<Boolean>()
            pendingDescriptorDeferred = deferred

            val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(descriptor, value) == BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = value
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(descriptor)
            }
            if (!started) {
                pendingDescriptorDeferred = null
                return false
            }

            val ok = withTimeoutOrNull(2_000L) { deferred.await() } ?: false
            pendingDescriptorDeferred = null
            if (ok) {
                appendLog(
                    PacketDirection.INFO,
                    IqubeBleProtocol.shortUuid(characteristic.uuid),
                    "",
                    "Subscribed to BLE notifications"
                )
            }
            ok
        }

    private fun findCharByUuid(uuidStr: String): BluetoothGattCharacteristic? {
        val parsed = runCatching { UUID.fromString(uuidStr.trim()) }.getOrNull() ?: return null
        val services = bluetoothGatt?.services ?: return null
        for (service in services) {
            service.getCharacteristic(parsed)?.let { return it }
        }
        return null
    }

    private fun triggerDiscoverServicesOnce(gatt: BluetoothGatt) {
        if (!servicesDiscoveryStarted.compareAndSet(false, true)) return
        mtuFallbackJob?.cancel()
        scope.launch {
            // Brief settle delay prevents service discovery failures on clusters initiating bonding
            delay(250L)
            if (bluetoothGatt === gatt && _connectionState.value == BleConnectionState.CONNECTED) {
                _connectionStatusDetail.value = "Discovering scooter services…"
                withContext(Dispatchers.Main) {
                    val started = runCatching { gatt.discoverServices() }.getOrDefault(false)
                    if (!started) {
                        appendLog(PacketDirection.INFO, "GATT", "", "discoverServices() returned false")
                    }
                }
            }
        }
    }

    private fun resolveCharacteristics(gatt: BluetoothGatt) {
        val services = gatt.services.orEmpty()
        val uiServices = services.map { service ->
            GattServiceInfo(
                uuid = service.uuid.toString(),
                shortUuid = IqubeBleProtocol.shortUuid(service.uuid),
                displayName = IqubeBleProtocol.serviceDisplayName(service.uuid),
                characteristics = service.characteristics.map { ch ->
                    val p = ch.properties
                    GattCharacteristicInfo(
                        uuid = ch.uuid.toString(),
                        shortUuid = IqubeBleProtocol.shortUuid(ch.uuid),
                        serviceUuid = service.uuid.toString(),
                        canRead = (p and BluetoothGattCharacteristic.PROPERTY_READ) != 0,
                        canWrite = (p and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0,
                        canWriteNoResponse =
                            (p and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0,
                        canNotify = (p and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0,
                        canIndicate = (p and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                    )
                }
            )
        }
        _discoveredServices.value = uiServices
        _connectionStatusDetail.value = "BLE Linked • ${services.size} GATT services"

        val tvsService = services.firstOrNull { IqubeBleProtocol.isTvsSmartXonnectService(it.uuid) }
        val tvsWriteChar = tvsService?.characteristics?.firstOrNull {
            IqubeBleProtocol.isTvsWriteChar(it.uuid) &&
                ((it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                    (it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0)
        }
        val tvsNotifyChar = tvsService?.characteristics?.firstOrNull {
            IqubeBleProtocol.isTvsNotifyChar(it.uuid) &&
                ((it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
                    (it.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0)
        }

        val allChars = services.flatMap { it.characteristics }
        isTvsSmartXonnectLink = tvsService != null ||
            allChars.any { IqubeBleProtocol.isTvsNotifyChar(it.uuid) || IqubeBleProtocol.isTvsWriteChar(it.uuid) }

        _telemetry.update { it.copy(isTvsSmartXonnectDetected = isTvsSmartXonnectLink) }

        batteryLevelChar = gatt.getService(IqubeBleProtocol.BATTERY_SERVICE_UUID)
            ?.getCharacteristic(IqubeBleProtocol.BATTERY_LEVEL_CHAR_UUID)
        currentTimeChar = gatt.getService(IqubeBleProtocol.CURRENT_TIME_SERVICE_UUID)
            ?.getCharacteristic(IqubeBleProtocol.CURRENT_TIME_CHAR_UUID)

        activeWriteChar = activeProfile.commandWriteCharUuid.takeIf { it.isNotBlank() }
            ?.let { findCharByUuid(it) }
            ?: tvsWriteChar
            ?: allChars.firstOrNull { IqubeBleProtocol.isTvsWriteChar(it.uuid) }
            ?: allChars.firstOrNull { ch ->
                ch.service.uuid != IqubeBleProtocol.BATTERY_SERVICE_UUID &&
                    ch.service.uuid != IqubeBleProtocol.CURRENT_TIME_SERVICE_UUID &&
                    ((ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                        (ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0)
            }

        activeMediaChar = activeProfile.mediaTransferCharUuid.takeIf { it.isNotBlank() }
            ?.let { findCharByUuid(it) }
            ?: activeWriteChar

        val notifyTargets = buildList {
            tvsNotifyChar?.let { add(it) }
            allChars.filter { IqubeBleProtocol.isTvsNotifyChar(it.uuid) }.forEach { add(it) }
            batteryLevelChar?.let { add(it) }
            activeProfile.telemetryNotifyCharUuid.takeIf { it.isNotBlank() }
                ?.let { findCharByUuid(it) }
                ?.let { add(it) }
            allChars.filter { ch ->
                (ch.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
                    (ch.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
            }.forEach { add(it) }
        }.distinctBy { it.uuid }

        // Prioritize Device Info & Battery reads first, then collect all other readable characteristics
        val prioritizedReadUuids = setOf(
            IqubeBleProtocol.DEVICE_NAME_CHAR_UUID,
            IqubeBleProtocol.MANUFACTURER_NAME_CHAR_UUID,
            IqubeBleProtocol.MODEL_NUMBER_CHAR_UUID,
            IqubeBleProtocol.SERIAL_NUMBER_CHAR_UUID,
            IqubeBleProtocol.FIRMWARE_REV_CHAR_UUID,
            IqubeBleProtocol.HARDWARE_REV_CHAR_UUID,
            IqubeBleProtocol.SOFTWARE_REV_CHAR_UUID,
            IqubeBleProtocol.BATTERY_LEVEL_CHAR_UUID
        )
        val readableChars = allChars
            .filter { (it.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0 }
            .distinctBy { it.uuid }
            .sortedByDescending { it.uuid in prioritizedReadUuids }

        fullSyncJob?.cancel()
        tvsHeartbeatJob?.cancel()
        fullSyncJob = scope.launch {
            _syncStatus.update {
                it.copy(
                    isSyncing = true,
                    syncStepMessage = if (isTvsSmartXonnectLink) {
                        "TVS SmartXonnect detected! Subscribing to live telemetry…"
                    } else {
                        "Collecting device info (${readableChars.size} fields)…"
                    },
                    pendingEditsCount = pendingEdits.size
                )
            }

            // 1. Subscribe to ALL notify/indicate characteristics FIRST so we never miss TVS handshake responses
            for (ch in notifyTargets) {
                if (_connectionState.value != BleConnectionState.CONNECTED) break
                enableNotifications(ch)
                delay(70L)
            }

            // 2. If TVS SmartXonnect cluster detected (or TVS-named cluster), send 0x53 Hello + start 2s 0x4A Time Heartbeat!
            val cmdChar = activeWriteChar
            if (cmdChar != null && _connectionState.value == BleConnectionState.CONNECTED) {
                if (isTvsSmartXonnectLink) {
                    _syncStatus.update {
                        it.copy(syncStepMessage = "Sending TVS 0x53 Hello & 0x4A Heartbeat…")
                    }
                    writeCharacteristic(
                        cmdChar,
                        IqubeBleProtocol.encodeTvsHelloFrame(),
                        "TVS SmartXonnect Hello (0x53)"
                    )
                    delay(150L)
                    syncTimeAndDateSuspend()
                    startTvsHeartbeatLoop(cmdChar)
                } else {
                    syncTimeAndDateSuspend()
                    writeCharacteristic(
                        cmdChar,
                        IqubeBleProtocol.encodeTelemetryPollRequest(),
                        "Telemetry Refresh Poll"
                    )
                    delay(80L)
                }
            }

            // 3. Collect all readable characteristic values (Model, Firmware, Hardware, Battery, custom fields)
            _syncStatus.update {
                it.copy(syncStepMessage = "Reading ${readableChars.size} hardware info fields…")
            }
            var collectedCount = 0
            for (ch in readableChars) {
                if (_connectionState.value != BleConnectionState.CONNECTED) break
                val bytes = readCharacteristic(ch)
                if (bytes != null) collectedCount++
                delay(55L)
            }

            // 4. Push user edits (Welcome Name + any queued edits)
            if (cmdChar != null && _connectionState.value == BleConnectionState.CONNECTED) {
                if (!isTvsSmartXonnectLink && !pendingEdits.containsKey("welcome_name") && desiredWelcomeName.isNotBlank()) {
                    writeCharacteristic(
                        cmdChar,
                        IqubeBleProtocol.encodeWelcomeName(desiredWelcomeName, activeProfile),
                        "Auto-Sync Welcome Name -> \"$desiredWelcomeName\""
                    )
                    delay(80L)
                }

                val queuedEntries = pendingEdits.entries.toList()
                for ((key, edit) in queuedEntries) {
                    if (_connectionState.value != BleConnectionState.CONNECTED) break
                    val ok = writeCharacteristic(cmdChar, edit.packetProvider(), "Flush Edit: ${edit.label}")
                    if (ok) {
                        pendingEdits.remove(key)
                    }
                    delay(80L)
                }
            }

            val now = System.currentTimeMillis()
            val syncSummary = if (isTvsSmartXonnectLink) {
                "TVS SmartXonnect Live • 2s Heartbeat Active • $collectedCount fields"
            } else {
                "Synced • $collectedCount info fields collected"
            }
            _syncStatus.update {
                it.copy(
                    isSyncing = false,
                    syncStepMessage = syncSummary,
                    lastFullSyncMs = now,
                    pendingEditsCount = pendingEdits.size
                )
            }
            _connectionStatusDetail.value = if (isTvsSmartXonnectLink) {
                "TVS SmartXonnect • ${services.size} services"
            } else {
                "Synced • ${services.size} services • $collectedCount fields"
            }
            appendLog(
                PacketDirection.INFO,
                "SYNC",
                "",
                "Sync complete (TVS=$isTvsSmartXonnectLink, $collectedCount read, ${notifyTargets.size} subscribed)"
            )
        }
    }

    /**
     * Continuously sends the 0x4A 12-hour time heartbeat every 2 seconds while connected
     * to a TVS SmartXonnect cluster (matches official TVS Connect / Mtvs protocol so
     * cluster stays linked and streams 0x13 battery/range & 0x11 ignition telemetry).
     */
    private fun startTvsHeartbeatLoop(writeChar: BluetoothGattCharacteristic) {
        tvsHeartbeatJob?.cancel()
        tvsHeartbeatJob = scope.launch {
            var count = 0
            while (_connectionState.value == BleConnectionState.CONNECTED && bluetoothGatt != null) {
                delay(2_000L)
                if (_connectionState.value != BleConnectionState.CONNECTED) break
                val frame = IqubeBleProtocol.encodeTvsTimeHeartbeat(Calendar.getInstance())
                val logNote = if (count == 0 || count % 30 == 0) "TVS 0x4A Heartbeat (#${count + 1})" else null
                val ok = writeCharacteristic(writeChar, frame, logNote)
                if (ok) {
                    count++
                    _telemetry.update {
                        it.copy(
                            heartbeatCount = count,
                            lastTimeSyncedMs = System.currentTimeMillis()
                        )
                    }
                }
            }
        }
    }

    private fun updateChargingRateAndEstimate(newBatteryPct: Int, nowMs: Long): Triple<Boolean?, Int?, Int?> {
        val prevPct = lastObservedBatteryPct
        lastObservedBatteryPct = newBatteryPct

        if (chargeBaselinePct == null) {
            chargeBaselinePct = newBatteryPct
            chargeBaselineTimeMs = nowMs
            return Triple(null, null, null)
        }

        val basePct = chargeBaselinePct ?: newBatteryPct
        if (newBatteryPct < basePct) {
            // Battery dropped -> riding/discharging, reset charging tracker
            chargeBaselinePct = newBatteryPct
            chargeBaselineTimeMs = nowMs
            return Triple(false, null, null)
        }

        if (newBatteryPct > basePct) {
            val deltaPct = newBatteryPct - basePct
            val elapsedMin = ((nowMs - chargeBaselineTimeMs) / 60_000f).coerceAtLeast(0.5f)
            val pctPerMin = deltaPct / elapsedMin
            val to80 = if (newBatteryPct < 80 && pctPerMin > 0.01f) {
                ((80 - newBatteryPct) / pctPerMin).toInt().coerceIn(1, 600)
            } else null
            val to100 = if (newBatteryPct < 100 && pctPerMin > 0.01f) {
                ((100 - newBatteryPct) / pctPerMin).toInt().coerceIn(1, 900)
            } else null
            return Triple(true, to80, to100)
        }

        // Same battery % as baseline; preserve existing charging state unless prev dropped
        val wasRising = prevPct != null && newBatteryPct > prevPct
        return Triple(if (wasRising) true else null, null, null)
    }

    private fun handleIncomingBytes(uuid: UUID, value: ByteArray) {
        val hex = IqubeBleProtocol.bytesToHexString(value)
        val utf8 = IqubeBleProtocol.bytesToPrintableUtf8(value)
        val now = System.currentTimeMillis()

        // Capture Device Information & Characteristic Snapshot for inspection
        val snapshot = CollectedCharSnapshot(
            uuid = uuid.toString(),
            shortUuid = IqubeBleProtocol.shortUuid(uuid),
            label = IqubeBleProtocol.characteristicDisplayName(uuid),
            hexValue = hex,
            utf8Value = utf8,
            updatedAtMs = now
        )
        _deviceInfo.update { info ->
            val updatedList = (listOf(snapshot) + info.characteristicSnapshots.filterNot { it.uuid == snapshot.uuid })
                .take(40)
            when (uuid) {
                IqubeBleProtocol.DEVICE_NAME_CHAR_UUID -> info.copy(
                    deviceName = utf8.ifBlank { info.deviceName },
                    characteristicSnapshots = updatedList
                )
                IqubeBleProtocol.MANUFACTURER_NAME_CHAR_UUID -> info.copy(
                    manufacturer = utf8.ifBlank { info.manufacturer },
                    characteristicSnapshots = updatedList
                )
                IqubeBleProtocol.MODEL_NUMBER_CHAR_UUID -> info.copy(
                    modelNumber = utf8.ifBlank { info.modelNumber },
                    characteristicSnapshots = updatedList
                )
                IqubeBleProtocol.SERIAL_NUMBER_CHAR_UUID -> info.copy(
                    serialNumber = utf8.ifBlank { info.serialNumber },
                    characteristicSnapshots = updatedList
                )
                IqubeBleProtocol.FIRMWARE_REV_CHAR_UUID -> info.copy(
                    firmwareVersion = utf8.ifBlank { info.firmwareVersion },
                    characteristicSnapshots = updatedList
                )
                IqubeBleProtocol.HARDWARE_REV_CHAR_UUID -> info.copy(
                    hardwareVersion = utf8.ifBlank { info.hardwareVersion },
                    characteristicSnapshots = updatedList
                )
                IqubeBleProtocol.SOFTWARE_REV_CHAR_UUID -> info.copy(
                    softwareVersion = utf8.ifBlank { info.softwareVersion },
                    characteristicSnapshots = updatedList
                )
                else -> info.copy(characteristicSnapshots = updatedList)
            }
        }

        val decoded = IqubeBleProtocol.decodeIncomingPacket(uuid, value, activeProfile)
        val note = when (decoded) {
            is IqubeBleProtocol.DecodedNotification.BatteryLevel ->
                "Battery: ${decoded.percent}%"
            is IqubeBleProtocol.DecodedNotification.TvsBatteryAndRange ->
                "TVS 0x13: Batt=${decoded.batteryPercent ?: "--"}% DTE=${decoded.dteRangeKmExact?.let { "%.1f km".format(it) } ?: "--"}"
            is IqubeBleProtocol.DecodedNotification.TvsIgnitionState ->
                "TVS 0x11: Ignition ${if (decoded.ignitionOn) "ON" else "OFF"}"
            is IqubeBleProtocol.DecodedNotification.TvsRawFrame ->
                "TVS Frame ${decoded.dataIdHex}"
            is IqubeBleProtocol.DecodedNotification.ChargingStatus ->
                "Charge=${if (decoded.isCharging) "ON" else "OFF"} Batt=${decoded.batteryPercent ?: "--"}%"
            is IqubeBleProtocol.DecodedNotification.FuelStatus ->
                "Fuel=${decoded.fuelPercent ?: "--"}% Range=${decoded.fuelRangeKm ?: "--"}km${if (decoded.isReserve) " (RESERVE)" else ""}"
            is IqubeBleProtocol.DecodedNotification.TpmsReading ->
                "TPMS F:${decoded.frontPsi} PSI / R:${decoded.rearPsi} PSI"
            is IqubeBleProtocol.DecodedNotification.ClusterSpeed ->
                "Cluster Speed: ${decoded.speedKmh.toInt()} km/h"
            is IqubeBleProtocol.DecodedNotification.JoystickEvent ->
                "Joystick: ${decoded.command.name}"
            null -> if (utf8.isNotBlank()) "${IqubeBleProtocol.characteristicDisplayName(uuid)}: $utf8" else "Raw RX (${value.size}B)"
        }

        appendLog(PacketDirection.RX, IqubeBleProtocol.shortUuid(uuid), hex, note)

        when (decoded) {
            is IqubeBleProtocol.DecodedNotification.BatteryLevel -> {
                val (detectedCharging, to80, to100) = updateChargingRateAndEstimate(decoded.percent, now)
                _telemetry.update { current ->
                    val fallbackRangeExact = current.estimatedRangeExactKm
                        ?: ((decoded.percent / 100f) * configuredFullRangeKm)
                    val fallbackSource = current.rangeSource
                        ?: "Est. (${configuredFullRangeKm}km pack)"
                    current.copy(
                        batteryPercent = decoded.percent,
                        estimatedRangeExactKm = fallbackRangeExact,
                        estimatedRangeKm = fallbackRangeExact.toInt(),
                        rangeSource = fallbackSource,
                        isCharging = detectedCharging ?: current.isCharging,
                        minutesTo80Percent = to80 ?: current.minutesTo80Percent,
                        minutesTo100Percent = to100 ?: current.minutesTo100Percent,
                        lastPacketReceivedMs = now
                    )
                }
            }
            is IqubeBleProtocol.DecodedNotification.TvsBatteryAndRange -> {
                val batt = decoded.batteryPercent
                val (detectedCharging, to80, to100) = if (batt != null) {
                    updateChargingRateAndEstimate(batt, now)
                } else Triple(null, null, null)

                _telemetry.update { current ->
                    val effectiveBatt = batt ?: current.batteryPercent
                    val exactRange = decoded.dteRangeKmExact
                        ?: effectiveBatt?.let { (it / 100f) * configuredFullRangeKm }
                        ?: current.estimatedRangeExactKm
                    val rangeSource = when {
                        decoded.dteRangeKmExact != null -> "Cluster DTE (0x13)"
                        effectiveBatt != null -> "Est. (${configuredFullRangeKm}km pack)"
                        else -> current.rangeSource
                    }
                    // TVS iQube keeps streaming 0x13 while plugged in even with ignition OFF
                    val inferredCharging = detectedCharging ?: current.isCharging
                    val chargeModeText = when {
                        inferredCharging == true -> "Charging Detected (Rising SoC)"
                        current.ignitionOn == false -> "Ignition OFF • Cluster Streaming (Plugged In / Standby)"
                        current.ignitionOn == true -> "Ignition ON • Riding / Ready"
                        else -> "TVS 0x13 Telemetry Live"
                    }
                    current.copy(
                        batteryPercent = effectiveBatt,
                        estimatedRangeExactKm = exactRange,
                        estimatedRangeKm = exactRange?.toInt(),
                        rangeSource = rangeSource,
                        isCharging = inferredCharging,
                        chargeMode = chargeModeText,
                        minutesTo80Percent = to80 ?: current.minutesTo80Percent,
                        minutesTo100Percent = to100 ?: current.minutesTo100Percent,
                        lastTvsDataIdHex = "0x13",
                        lastPacketReceivedMs = now
                    )
                }
            }
            is IqubeBleProtocol.DecodedNotification.TvsIgnitionState -> {
                _telemetry.update { current ->
                    current.copy(
                        ignitionOn = decoded.ignitionOn,
                        chargeMode = if (decoded.ignitionOn) {
                            "Ignition ON • Active Ride"
                        } else if (current.isCharging == true) {
                            "Charging ON (Ignition OFF)"
                        } else {
                            "Ignition OFF • Parked / Plugged In"
                        },
                        lastTvsDataIdHex = "0x11",
                        lastPacketReceivedMs = now
                    )
                }
            }
            is IqubeBleProtocol.DecodedNotification.TvsRawFrame -> {
                _telemetry.update {
                    it.copy(
                        lastTvsDataIdHex = decoded.dataIdHex,
                        lastPacketReceivedMs = now
                    )
                }
            }
            is IqubeBleProtocol.DecodedNotification.ChargingStatus -> {
                _telemetry.update {
                    it.copy(
                        batteryPercent = decoded.batteryPercent ?: it.batteryPercent,
                        isCharging = decoded.isCharging,
                        estimatedRangeKm = decoded.estimatedRangeKm ?: it.estimatedRangeKm,
                        estimatedRangeExactKm = decoded.estimatedRangeKm?.toFloat() ?: it.estimatedRangeExactKm,
                        rangeSource = if (decoded.estimatedRangeKm != null) "Cluster BLE" else it.rangeSource,
                        chargeMode = if (decoded.isCharging) "AC Charger Connected" else "Standby",
                        lastPacketReceivedMs = now
                    )
                }
            }
            is IqubeBleProtocol.DecodedNotification.FuelStatus -> {
                _telemetry.update {
                    it.copy(
                        fuelPercent = decoded.fuelPercent ?: it.fuelPercent,
                        fuelRangeKm = decoded.fuelRangeKm ?: it.fuelRangeKm,
                        isReserveFuel = decoded.isReserve,
                        lastPacketReceivedMs = now
                    )
                }
            }
            is IqubeBleProtocol.DecodedNotification.TpmsReading -> {
                _telemetry.update {
                    it.copy(
                        frontTpmsPsi = decoded.frontPsi,
                        rearTpmsPsi = decoded.rearPsi,
                        lastPacketReceivedMs = now
                    )
                }
            }
            is IqubeBleProtocol.DecodedNotification.ClusterSpeed -> {
                _telemetry.update {
                    it.copy(clusterSpeedKmh = decoded.speedKmh, lastPacketReceivedMs = now)
                }
            }
            is IqubeBleProtocol.DecodedNotification.JoystickEvent -> {
                _joystickEvents.tryEmit(decoded.command)
            }
            null -> {
                _telemetry.update { it.copy(lastPacketReceivedMs = now) }
            }
        }
    }

    private fun appendLog(
        direction: PacketDirection,
        charLabel: String,
        hex: String,
        note: String
    ) {
        val entry = HexPacketLog(
            id = logIdGen.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            direction = direction,
            characteristicLabel = charLabel,
            hexPayload = hex,
            note = note
        )
        _packetLogs.update { existing ->
            (listOf(entry) + existing).take(MAX_LOG_ENTRIES)
        }
    }

    private fun humanReadableGattError(status: Int): String = when (status) {
        133 -> "BLE Error 133 (GATT busy/rejected). Close official TVS Connect app if running, keep ignition ON, and retry."
        8 -> "Connection timeout (status 8) — scooter out of range or went to sleep."
        19 -> "Scooter closed connection (status 19) — pairing PIN or single-client limit (close TVS Connect app)."
        22 -> "Phone terminated BLE link (status 22) — check Bluetooth pairing in Settings."
        62 -> "Failed to establish BLE link (status 62) — move closer to scooter and retry."
        else -> "BLE disconnected with status $status. Check Bluetooth pairing or close TVS Connect app."
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            cachedDevices[address] = device
            val name = result.scanRecord?.deviceName ?: device.name ?: "BLE Device"
            val advertisedUuids = result.scanRecord?.serviceUuids.orEmpty().map { it.uuid }
            val hasTvsUuid = advertisedUuids.any { IqubeBleProtocol.isTvsSmartXonnectService(it) }
            val (baseIsVehicle, baseBadge) = VehicleClassifier.classifyScanBadge(name)
            val isVehicle = baseIsVehicle || hasTvsUuid
            val badge = if (hasTvsUuid && !baseIsVehicle) "TVS SmartXonnect" else baseBadge
            val bonded = device.bondState == BluetoothDevice.BOND_BONDED

            _scannedDevices.update { current ->
                val updated = current.filterNot { it.address == address } + ScannedScooterDevice(
                    name = name,
                    address = address,
                    rssi = result.rssi,
                    isLikelyIqube = isVehicle,
                    isBonded = bonded,
                    deviceBadge = badge
                )
                updated.sortedWith(
                    compareByDescending<ScannedScooterDevice> { it.isLikelyIqube }
                        .thenByDescending { it.isBonded }
                        .thenByDescending { it.rssi }
                )
            }
        }

        override fun onScanFailed(errorCode: Int) {
            _bluetoothError.value = "BLE Scan error code: $errorCode"
            _connectionState.value = BleConnectionState.DISCONNECTED
            _connectionStatusDetail.value = "Scan error ($errorCode)"
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            Log.d(TAG, "onConnectionStateChange status=$status newState=$newState")
            connectTimeoutJob?.cancel()

            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                currentConnectRetry = 0
                _bluetoothError.value = null
                _connectionState.value = BleConnectionState.CONNECTED
                _connectionStatusDetail.value = "Connected! Negotiating MTU…"
                appendLog(PacketDirection.INFO, "GATT", "", "Connected! Requesting MTU 517…")
                startRssiPolling(gatt)

                // Request higher MTU, with guaranteed fallback to discoverServices() if scooter ignores MTU
                val mtuRequested = runCatching { gatt.requestMtu(517) }.getOrDefault(false)
                if (!mtuRequested) {
                    triggerDiscoverServicesOnce(gatt)
                } else {
                    mtuFallbackJob?.cancel()
                    mtuFallbackJob = scope.launch {
                        delay(2_000L)
                        if (!servicesDiscoveryStarted.get() && bluetoothGatt === gatt) {
                            appendLog(PacketDirection.INFO, "MTU", "", "MTU callback timeout — discovering services directly")
                            triggerDiscoverServicesOnce(gatt)
                        }
                    }
                }
            } else {
                rssiJob?.cancel()
                mtuFallbackJob?.cancel()
                tvsHeartbeatJob?.cancel()
                fullSyncJob?.cancel()
                isTvsSmartXonnectLink = false
                val wasConnecting = _connectionState.value == BleConnectionState.CONNECTING
                val shouldRetry = !userRequestedDisconnect &&
                    status != BluetoothGatt.GATT_SUCCESS &&
                    wasConnecting &&
                    currentConnectRetry < MAX_CONNECT_RETRIES &&
                    !targetConnectAddress.isNullOrBlank()

                appendLog(
                    PacketDirection.INFO,
                    "GATT",
                    "",
                    "Disconnected (status=$status, newState=$newState, retry=$currentConnectRetry)"
                )

                if (status == 133) {
                    refreshGattCache(gatt)
                }
                runCatching { gatt.close() }
                if (bluetoothGatt === gatt) {
                    bluetoothGatt = null
                }

                if (shouldRetry) {
                    currentConnectRetry++
                    val retryAddr = targetConnectAddress!!
                    val retryName = targetConnectName
                    val nextTransport = if (currentConnectRetry == MAX_CONNECT_RETRIES) {
                        BluetoothDevice.TRANSPORT_AUTO
                    } else {
                        BluetoothDevice.TRANSPORT_LE
                    }
                    connectJob?.cancel()
                    connectJob = scope.launch {
                        _connectionStatusDetail.value =
                            "BLE status $status — Retrying ($currentConnectRetry/$MAX_CONNECT_RETRIES)…"
                        delay(650L)
                        performConnectAttempt(
                            address = retryAddr,
                            displayName = retryName,
                            autoConnect = false,
                            transport = nextTransport
                        )
                    }
                } else {
                    _connectionState.value = BleConnectionState.DISCONNECTED
                    _discoveredServices.value = emptyList()
                    _telemetry.update {
                        it.copy(
                            rssiDbm = null,
                            isTvsSmartXonnectDetected = false,
                            heartbeatCount = 0
                        )
                    }
                    if (!userRequestedDisconnect && status != BluetoothGatt.GATT_SUCCESS) {
                        val msg = humanReadableGattError(status)
                        _bluetoothError.value = msg
                        _connectionStatusDetail.value = "Failed (GATT $status)"
                    } else {
                        _connectionStatusDetail.value = "Disconnected"
                    }
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            val effectiveMtu = if (status == BluetoothGatt.GATT_SUCCESS) mtu else 23
            _telemetry.update { it.copy(negotiatedMtu = effectiveMtu) }
            appendLog(PacketDirection.INFO, "MTU", "", "Negotiated MTU=$effectiveMtu, discovering services…")
            triggerDiscoverServicesOnce(gatt)
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                appendLog(
                    PacketDirection.INFO,
                    "GATT",
                    "",
                    "Discovered ${gatt.services.size} GATT services"
                )
                resolveCharacteristics(gatt)
            } else {
                appendLog(PacketDirection.INFO, "GATT", "", "Service discovery failed ($status)")
                _connectionStatusDetail.value = "Connected (Service discovery status $status)"
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            pendingWriteDeferred?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            pendingDescriptorDeferred?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                handleIncomingBytes(characteristic.uuid, value)
                pendingReadDeferred?.complete(value)
            } else {
                pendingReadDeferred?.complete(null)
            }
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    @Suppress("DEPRECATION")
                    val value = characteristic.value
                    if (value != null) {
                        handleIncomingBytes(characteristic.uuid, value)
                    }
                    pendingReadDeferred?.complete(value)
                } else {
                    pendingReadDeferred?.complete(null)
                }
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleIncomingBytes(characteristic.uuid, value)
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                val value = characteristic.value ?: return
                handleIncomingBytes(characteristic.uuid, value)
            }
        }

        override fun onReadRemoteRssi(gatt: BluetoothGatt, rssi: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                _telemetry.update { it.copy(rssiDbm = rssi) }
            }
        }
    }

    private fun startRssiPolling(gatt: BluetoothGatt) {
        rssiJob?.cancel()
        rssiJob = scope.launch {
            while (_connectionState.value == BleConnectionState.CONNECTED) {
                runCatching { gatt.readRemoteRssi() }
                delay(5_000L)
            }
        }
    }
}
