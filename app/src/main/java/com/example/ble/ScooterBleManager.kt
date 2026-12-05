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
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.model.BleConnectionState
import com.example.model.CallStatus
import com.example.model.ClusterImageTarget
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
import com.example.model.ScooterTelemetry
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
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

/**
 * Singleton BLE GATT Client Engine for TVS iQube & BLE scooter clusters.
 * Handles BLE scanning, auto-connect, MTU negotiation, GATT service discovery,
 * CCCD notification subscriptions, serialized packet writes, chunked image upload,
 * and live raw TX/RX hex inspection.
 */
@SuppressLint("MissingPermission")
class ScooterBleManager(private val appContext: Context) {

    companion object {
        private const val TAG = "ScooterBleManager"
        private const val MAX_LOG_ENTRIES = 120
        private val IQUBE_NAME_KEYWORDS = listOf("iqube", "tvs", "smartx", "scooter", "cluster")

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

    private var bluetoothGatt: BluetoothGatt? = null
    private var activeWriteChar: BluetoothGattCharacteristic? = null
    private var activeMediaChar: BluetoothGattCharacteristic? = null
    private var currentTimeChar: BluetoothGattCharacteristic? = null
    private var batteryLevelChar: BluetoothGattCharacteristic? = null

    private var scanJob: Job? = null
    private var transferJob: Job? = null
    private var rssiJob: Job? = null

    private val writeMutex = Mutex()
    private var pendingWriteDeferred: CompletableDeferred<Boolean>? = null
    private var pendingDescriptorDeferred: CompletableDeferred<Boolean>? = null
    private val logIdGen = AtomicLong(1L)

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
        if (_connectionState.value == BleConnectionState.DISCONNECTED) {
            _connectionState.value = BleConnectionState.SCANNING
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
        }
    }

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

        stopScan()
        disconnectInternal(keepStateConnecting = true)

        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(address)
        } catch (e: IllegalArgumentException) {
            _bluetoothError.value = "Invalid scooter MAC address: $address"
            _connectionState.value = BleConnectionState.DISCONNECTED
            return
        }

        _bluetoothError.value = null
        _connectionState.value = BleConnectionState.CONNECTING
        _connectedDeviceAddress.value = address
        _connectedDeviceName.value = displayName ?: device.name ?: "TVS iQube"
        appendLog(
            PacketDirection.INFO,
            "GATT",
            "",
            "Connecting to ${_connectedDeviceName.value} ($address, auto=$autoConnect)"
        )

        bluetoothGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            device.connectGatt(appContext, autoConnect, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } else {
            device.connectGatt(appContext, autoConnect, gattCallback)
        }
    }

    fun disconnect() {
        cancelImageTransfer()
        disconnectInternal(keepStateConnecting = false)
        appendLog(PacketDirection.INFO, "GATT", "", "Disconnected by user")
    }

    private fun disconnectInternal(keepStateConnecting: Boolean) {
        rssiJob?.cancel()
        rssiJob = null
        activeWriteChar = null
        activeMediaChar = null
        currentTimeChar = null
        batteryLevelChar = null
        pendingWriteDeferred?.complete(false)
        pendingDescriptorDeferred?.complete(false)

        if (hasBlePermissions()) {
            runCatching {
                bluetoothGatt?.disconnect()
                bluetoothGatt?.close()
            }
        }
        bluetoothGatt = null
        _discoveredServices.value = emptyList()
        if (!keepStateConnecting) {
            _connectionState.value = BleConnectionState.DISCONNECTED
            _telemetry.update { it.copy(rssiDbm = null) }
        }
    }

    fun rebindProtocolCharacteristics(profile: ProtocolProfile) {
        activeProfile = profile
        val gatt = bluetoothGatt ?: return
        resolveCharacteristics(gatt)
    }

    // --- High-level Scooter Commands ---

    fun syncTimeAndDate() {
        scope.launch {
            val now = Calendar.getInstance()
            val ctsChar = currentTimeChar
            var sent = false
            if (ctsChar != null) {
                val sigBytes = IqubeBleProtocol.encodeStandardCurrentTime(now)
                sent = writeCharacteristic(ctsChar, sigBytes, "Time Sync (0x2A2B)")
            }
            val cmdChar = activeWriteChar
            if (cmdChar != null) {
                val customBytes = IqubeBleProtocol.encodeClusterTimeSync(now)
                sent = writeCharacteristic(cmdChar, customBytes, "Cluster Time & Date Sync") || sent
            }
            if (sent) {
                _telemetry.update { it.copy(lastTimeSyncedMs = System.currentTimeMillis()) }
            } else {
                appendLog(
                    PacketDirection.INFO,
                    "TIME",
                    IqubeBleProtocol.bytesToHexString(IqubeBleProtocol.encodeClusterTimeSync(now)),
                    "Encoded time frame (connect scooter to transmit)"
                )
            }
        }
    }

    fun sendCallAlert(status: CallStatus, callerName: String?, callerNumber: String?) {
        scope.launch {
            val packet = IqubeBleProtocol.encodeCallAlert(status, callerName, callerNumber)
            val label = "Call ${status.name}: ${callerName ?: callerNumber ?: "Unknown"}"
            writeCommandOrLog(packet, label)
        }
    }

    fun sendAppNotification(appName: String, title: String, message: String): Boolean {
        val packet = IqubeBleProtocol.encodeAppNotification(appName, title, message)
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
            val packet = IqubeBleProtocol.encodeMediaInfo(media)
            writeCommandOrLog(packet, "Media: ${media.title}")
        }
    }

    fun sendWelcomeName(name: String) {
        scope.launch {
            val packet = IqubeBleProtocol.encodeWelcomeName(name, activeProfile)
            writeCommandOrLog(packet, "Welcome Name -> \"$name\"")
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
            // Reserve 3 bytes ATT header + 7 bytes framing overhead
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

        // Standard SIG characteristics
        batteryLevelChar = gatt.getService(IqubeBleProtocol.BATTERY_SERVICE_UUID)
            ?.getCharacteristic(IqubeBleProtocol.BATTERY_LEVEL_CHAR_UUID)
        currentTimeChar = gatt.getService(IqubeBleProtocol.CURRENT_TIME_SERVICE_UUID)
            ?.getCharacteristic(IqubeBleProtocol.CURRENT_TIME_CHAR_UUID)

        // Resolve user-mapped or auto-detected custom writable & notify characteristics
        val allChars = services.flatMap { it.characteristics }
        activeWriteChar = activeProfile.commandWriteCharUuid.takeIf { it.isNotBlank() }
            ?.let { findCharByUuid(it) }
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
            batteryLevelChar?.let { add(it) }
            activeProfile.telemetryNotifyCharUuid.takeIf { it.isNotBlank() }
                ?.let { findCharByUuid(it) }
                ?.let { add(it) }
                ?: allChars.filter { ch ->
                    ((ch.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
                        (ch.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) &&
                        ch.uuid != IqubeBleProtocol.BATTERY_LEVEL_CHAR_UUID
                }.take(3).forEach { add(it) }
        }.distinctBy { it.uuid }

        scope.launch {
            batteryLevelChar?.let { batt ->
                runCatching { gatt.readCharacteristic(batt) }
                delay(150)
            }
            for (ch in notifyTargets) {
                enableNotifications(ch)
                delay(120)
            }
            // Auto-sync clock on connect
            syncTimeAndDate()
        }
    }

    private fun handleIncomingBytes(uuid: UUID, value: ByteArray) {
        val hex = IqubeBleProtocol.bytesToHexString(value)
        val decoded = IqubeBleProtocol.decodeIncomingPacket(uuid, value, activeProfile)
        val note = when (decoded) {
            is IqubeBleProtocol.DecodedNotification.BatteryLevel ->
                "Battery: ${decoded.percent}%"
            is IqubeBleProtocol.DecodedNotification.ChargingStatus ->
                "Charge=${if (decoded.isCharging) "ON" else "OFF"} Batt=${decoded.batteryPercent ?: "--"}%"
            is IqubeBleProtocol.DecodedNotification.TpmsReading ->
                "TPMS F:${decoded.frontPsi} PSI / R:${decoded.rearPsi} PSI"
            is IqubeBleProtocol.DecodedNotification.ClusterSpeed ->
                "Cluster Speed: ${decoded.speedKmh.toInt()} km/h"
            is IqubeBleProtocol.DecodedNotification.JoystickEvent ->
                "Joystick: ${decoded.command.name}"
            null -> "Raw RX (${value.size}B)"
        }

        appendLog(PacketDirection.RX, IqubeBleProtocol.shortUuid(uuid), hex, note)

        val now = System.currentTimeMillis()
        when (decoded) {
            is IqubeBleProtocol.DecodedNotification.BatteryLevel -> {
                _telemetry.update { it.copy(batteryPercent = decoded.percent, lastPacketReceivedMs = now) }
            }
            is IqubeBleProtocol.DecodedNotification.ChargingStatus -> {
                _telemetry.update {
                    it.copy(
                        batteryPercent = decoded.batteryPercent ?: it.batteryPercent,
                        isCharging = decoded.isCharging,
                        estimatedRangeKm = decoded.estimatedRangeKm ?: it.estimatedRangeKm,
                        chargeMode = if (decoded.isCharging) "AC Charger Connected" else "Standby",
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

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            val name = result.scanRecord?.deviceName ?: device.name ?: "BLE Device"
            val likely = IQUBE_NAME_KEYWORDS.any { name.contains(it, ignoreCase = true) }

            _scannedDevices.update { current ->
                val updated = current.filterNot { it.address == address } + ScannedScooterDevice(
                    name = name,
                    address = address,
                    rssi = result.rssi,
                    isLikelyIqube = likely
                )
                updated.sortedWith(
                    compareByDescending<ScannedScooterDevice> { it.isLikelyIqube }
                        .thenByDescending { it.rssi }
                )
            }
        }

        override fun onScanFailed(errorCode: Int) {
            _bluetoothError.value = "BLE Scan error code: $errorCode"
            _connectionState.value = BleConnectionState.DISCONNECTED
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            Log.d(TAG, "onConnectionStateChange status=$status newState=$newState")
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                _connectionState.value = BleConnectionState.CONNECTED
                appendLog(PacketDirection.INFO, "GATT", "", "Connected! Requesting MTU 517…")
                gatt.requestMtu(517)
                startRssiPolling(gatt)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                rssiJob?.cancel()
                _connectionState.value = BleConnectionState.DISCONNECTED
                _discoveredServices.value = emptyList()
                _telemetry.update { it.copy(rssiDbm = null) }
                appendLog(PacketDirection.INFO, "GATT", "", "Disconnected (status=$status)")
                runCatching { gatt.close() }
                if (bluetoothGatt === gatt) {
                    bluetoothGatt = null
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            val effectiveMtu = if (status == BluetoothGatt.GATT_SUCCESS) mtu else 23
            _telemetry.update { it.copy(negotiatedMtu = effectiveMtu) }
            appendLog(PacketDirection.INFO, "MTU", "", "Negotiated MTU=$effectiveMtu, discovering services…")
            gatt.discoverServices()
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
            }
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU &&
                status == BluetoothGatt.GATT_SUCCESS
            ) {
                @Suppress("DEPRECATION")
                val value = characteristic.value ?: return
                handleIncomingBytes(characteristic.uuid, value)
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
