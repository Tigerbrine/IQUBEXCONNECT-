package com.example.model

enum class BleConnectionState {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    CONNECTED
}

data class ScannedScooterDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val isLikelyIqube: Boolean,
    val isBonded: Boolean = false,
    val deviceBadge: String = ""
)

enum class PowertrainType(val label: String) {
    ELECTRIC("Electric (EV)"),
    PETROL("Petrol (ICE)"),
    GENERIC_DEVICE("Bluetooth Device")
}

enum class VehicleCategory(
    val key: String,
    val displayTitle: String,
    val brand: String,
    val powertrain: PowertrainType,
    val isTvs: Boolean,
    val isVehicle: Boolean,
    val defaultSpec: String,
    val tankCapacityLitres: Float? = null
) {
    TVS_IQUBE_EV(
        key = "tvs_iqube_ev",
        displayTitle = "TVS iQube Electric",
        brand = "TVS Motor",
        powertrain = PowertrainType.ELECTRIC,
        isTvs = true,
        isVehicle = true,
        defaultSpec = "3.4 kWh Li-Ion • SmartXonnect TFT"
    ),
    TVS_JUPITER_PETROL(
        key = "tvs_jupiter_petrol",
        displayTitle = "TVS Jupiter SmartXonnect",
        brand = "TVS Motor",
        powertrain = PowertrainType.PETROL,
        isTvs = true,
        isVehicle = true,
        defaultSpec = "113cc Petrol • 5.1 L Tank • SmartXonnect",
        tankCapacityLitres = 5.1f
    ),
    TVS_NTORQ_PETROL(
        key = "tvs_ntorq_petrol",
        displayTitle = "TVS NTorq 125 Race XP",
        brand = "TVS Motor",
        powertrain = PowertrainType.PETROL,
        isTvs = true,
        isVehicle = true,
        defaultSpec = "124.8cc Petrol • 5.8 L Tank • SmartXonnect",
        tankCapacityLitres = 5.8f
    ),
    TVS_APACHE_MOTORCYCLE(
        key = "tvs_apache_motorcycle",
        displayTitle = "TVS Apache / Raider",
        brand = "TVS Motor",
        powertrain = PowertrainType.PETROL,
        isTvs = true,
        isVehicle = true,
        defaultSpec = "Petrol Motorcycle • 12.0 L Tank • SmartXonnect",
        tankCapacityLitres = 12.0f
    ),
    OTHER_EV_SCOOTER(
        key = "other_ev_scooter",
        displayTitle = "Electric Scooter (EV)",
        brand = "Multi-Brand EV",
        powertrain = PowertrainType.ELECTRIC,
        isTvs = false,
        isVehicle = true,
        defaultSpec = "Electric Two-Wheeler • BLE Cluster"
    ),
    OTHER_PETROL_SCOOTER(
        key = "other_petrol_scooter",
        displayTitle = "Petrol Scooter",
        brand = "Multi-Brand Scooter",
        powertrain = PowertrainType.PETROL,
        isTvs = false,
        isVehicle = true,
        defaultSpec = "Petrol Scooter • 5.3 L Tank • BLE Cluster",
        tankCapacityLitres = 5.3f
    ),
    OTHER_MOTORCYCLE(
        key = "other_motorcycle",
        displayTitle = "Petrol Motorcycle",
        brand = "Multi-Brand Bike",
        powertrain = PowertrainType.PETROL,
        isTvs = false,
        isVehicle = true,
        defaultSpec = "Petrol Motorcycle • 13.0 L Tank • BLE Cluster",
        tankCapacityLitres = 13.0f
    ),
    CAR_VEHICLE(
        key = "car_vehicle",
        displayTitle = "Car / OBD-II Vehicle",
        brand = "Automotive BLE",
        powertrain = PowertrainType.PETROL,
        isTvs = false,
        isVehicle = true,
        defaultSpec = "4-Wheeler • 40.0 L Tank • OBD / BLE Head Unit",
        tankCapacityLitres = 40.0f
    ),
    GENERIC_BLE_DEVICE(
        key = "generic_ble_device",
        displayTitle = "Bluetooth Device",
        brand = "Non-Vehicle Peripheral",
        powertrain = PowertrainType.GENERIC_DEVICE,
        isTvs = false,
        isVehicle = false,
        defaultSpec = "Standard BLE GATT Device"
    );

    companion object {
        fun fromKey(key: String?): VehicleCategory? =
            entries.firstOrNull { it.key == key }
    }
}

data class VehicleColorOption(
    val name: String,
    val hexColor: Long
)

data class DetectedVehicleProfile(
    val category: VehicleCategory,
    val displayTitle: String,
    val brand: String,
    val powertrain: PowertrainType,
    val isVerifiedTvs: Boolean,
    val isVerifiedVehicle: Boolean,
    val verificationLabel: String,
    val verificationDetail: String,
    val tankOrBatterySpec: String,
    val tankCapacityLitres: Float?,
    val availableColors: List<VehicleColorOption>,
    val selectedColorName: String,
    val selectedColorHex: Long,
    val isManualOverride: Boolean = false
)

data class GattCharacteristicInfo(
    val uuid: String,
    val shortUuid: String,
    val serviceUuid: String,
    val canRead: Boolean,
    val canWrite: Boolean,
    val canWriteNoResponse: Boolean,
    val canNotify: Boolean,
    val canIndicate: Boolean
)

data class GattServiceInfo(
    val uuid: String,
    val shortUuid: String,
    val displayName: String,
    val characteristics: List<GattCharacteristicInfo>
)

data class ScooterTelemetry(
    val batteryPercent: Int? = null,
    val isCharging: Boolean? = null,
    val estimatedRangeKm: Int? = null,
    val estimatedRangeExactKm: Float? = null,
    val rangeSource: String? = null,
    val chargeMode: String? = null,
    val minutesTo80Percent: Int? = null,
    val minutesTo100Percent: Int? = null,
    val ignitionOn: Boolean? = null,
    val isTvsSmartXonnectDetected: Boolean = false,
    val heartbeatCount: Int = 0,
    val lastTvsDataIdHex: String? = null,
    val fuelPercent: Int? = null,
    val fuelRangeKm: Int? = null,
    val isReserveFuel: Boolean? = null,
    val odometerKm: Float? = null,
    val clusterSpeedKmh: Float? = null,
    val frontTpmsPsi: Float? = null,
    val rearTpmsPsi: Float? = null,
    val rssiDbm: Int? = null,
    val negotiatedMtu: Int = 23,
    val lastTimeSyncedMs: Long? = null,
    val lastPacketReceivedMs: Long? = null
)

data class CollectedCharSnapshot(
    val uuid: String,
    val shortUuid: String,
    val label: String,
    val hexValue: String,
    val utf8Value: String,
    val updatedAtMs: Long
)

data class ScooterDeviceInfo(
    val deviceName: String? = null,
    val manufacturer: String? = null,
    val modelNumber: String? = null,
    val serialNumber: String? = null,
    val firmwareVersion: String? = null,
    val hardwareVersion: String? = null,
    val softwareVersion: String? = null,
    val characteristicSnapshots: List<CollectedCharSnapshot> = emptyList()
)

data class SyncStatusState(
    val isSyncing: Boolean = false,
    val syncStepMessage: String = "Idle",
    val lastFullSyncMs: Long? = null,
    val pendingEditsCount: Int = 0,
    val lastSyncedEditNote: String? = null
)

data class GpsSpeedState(
    val speedKmh: Float = 0f,
    val accuracyMeters: Float? = null,
    val isTracking: Boolean = false,
    val hasFix: Boolean = false,
    val peakSpeedKmh: Float = 0f
)

enum class CallStatus {
    IDLE,
    RINGING,
    ACTIVE,
    MISSED
}

data class CallSyncState(
    val status: CallStatus = CallStatus.IDLE,
    val callerName: String? = null,
    val callerNumber: String? = null,
    val lastUpdatedMs: Long = 0L,
    val lastJoystickAction: String? = null,
    val hasInlineReplyAction: Boolean = false
)

data class ClusterAlertItem(
    val id: String,
    val appName: String,
    val packageName: String,
    val title: String,
    val text: String,
    val timestampMs: Long,
    val sentToCluster: Boolean
)

enum class TurnManeuver(val code: Byte, val label: String) {
    STRAIGHT(0x01, "Continue Straight"),
    SLIGHT_LEFT(0x02, "Slight Left"),
    LEFT(0x03, "Turn Left"),
    SHARP_LEFT(0x04, "Sharp Left"),
    SLIGHT_RIGHT(0x05, "Slight Right"),
    RIGHT(0x06, "Turn Right"),
    SHARP_RIGHT(0x07, "Sharp Right"),
    U_TURN(0x08, "Make U-Turn"),
    ROUNDABOUT(0x09, "Roundabout"),
    DESTINATION(0x0A, "Arriving"),
    NONE(0x00, "Idle")
}

data class NavigationState(
    val isActive: Boolean = false,
    val maneuver: TurnManeuver = TurnManeuver.NONE,
    val distanceText: String = "",
    val instruction: String = "",
    val etaText: String = "",
    val sourceApp: String = ""
)

data class MediaPlaybackState(
    val isPlaying: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val sourceApp: String = "",
    val hasActiveSession: Boolean = false
)

enum class ClusterImageTarget(val label: String) {
    WALLPAPER("Cluster Wallpaper"),
    WELCOME_PHOTO("Welcome Boot Photo")
}

data class ImageTransferProgress(
    val target: ClusterImageTarget = ClusterImageTarget.WALLPAPER,
    val isTransferring: Boolean = false,
    val progressPercent: Int = 0,
    val bytesSent: Int = 0,
    val totalBytes: Int = 0,
    val chunksSent: Int = 0,
    val totalChunks: Int = 0,
    val speedKbps: Float = 0f,
    val statusMessage: String = "Ready"
)

enum class PacketDirection {
    TX,
    RX,
    INFO
}

data class HexPacketLog(
    val id: Long,
    val timestampMs: Long,
    val direction: PacketDirection,
    val characteristicLabel: String,
    val hexPayload: String,
    val note: String
)

enum class ClusterResolutionPreset(
    val key: String,
    val label: String,
    val width: Int,
    val height: Int
) {
    TFT_5_INCH("480x272", "5\" TFT (480×272)", 480, 272),
    TFT_7_INCH("800x480", "7\" TFT (800×480)", 800, 480),
    COMPACT("320x240", "Compact (320×240)", 320, 240);

    companion object {
        fun fromKey(key: String?): ClusterResolutionPreset =
            entries.firstOrNull { it.key == key } ?: TFT_5_INCH
    }
}

enum class JoystickCommand {
    REJECT_CALL,
    MEDIA_PLAY_PAUSE,
    MEDIA_NEXT,
    MEDIA_PREV
}

data class ProtocolProfile(
    val commandWriteCharUuid: String = "",
    val telemetryNotifyCharUuid: String = "",
    val mediaTransferCharUuid: String = "",
    val wallpaperHeaderHex: String = "AA 30",
    val welcomeNameHeaderHex: String = "AA 31",
    val welcomePhotoHeaderHex: String = "AA 32",
    val tpmsHeaderHex: String = "BB 40",
    val tpmsFrontByteOffset: Int = 2,
    val tpmsRearByteOffset: Int = 3,
    val tpmsScaleDivisor: Float = 1f,
    val speedHeaderHex: String = "BB 41",
    val speedByteOffset: Int = 2,
    val chargingHeaderHex: String = "BB 42",
    val batteryByteOffset: Int = 2,
    val chargingFlagOffset: Int = 3,
    val rangeByteOffset: Int = 4,
    val fuelHeaderHex: String = "BB 43",
    val fuelPercentByteOffset: Int = 2,
    val fuelRangeByteOffset: Int = 3,
    val fuelReserveFlagOffset: Int = 4,
    val joystickRejectHex: String = "BB 50 01",
    val joystickPlayPauseHex: String = "BB 51 01",
    val joystickNextHex: String = "BB 51 02",
    val joystickPrevHex: String = "BB 51 03",
    val resolutionPreset: ClusterResolutionPreset = ClusterResolutionPreset.TFT_5_INCH,
    val frontMinPsi: Float = 26f,
    val rearMinPsi: Float = 30f
)

data class SupportedRelayApp(
    val packageName: String,
    val displayName: String,
    val category: String
)

object RelayAppCatalog {
    val defaultApps = listOf(
        SupportedRelayApp("com.whatsapp", "WhatsApp", "Messaging"),
        SupportedRelayApp("com.whatsapp.w4b", "WhatsApp Business", "Messaging"),
        SupportedRelayApp("com.google.android.apps.messaging", "Messages (SMS)", "SMS"),
        SupportedRelayApp("com.samsung.android.messaging", "Samsung Messages", "SMS"),
        SupportedRelayApp("org.telegram.messenger", "Telegram", "Messaging"),
        SupportedRelayApp("com.google.android.dialer", "Phone Dialer", "Calls"),
        SupportedRelayApp("com.instagram.android", "Instagram", "Social"),
        SupportedRelayApp("com.google.android.gm", "Gmail", "Email")
    )

    val defaultEnabledPackages: Set<String> = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "org.telegram.messenger",
        "com.google.android.dialer"
    )
}
