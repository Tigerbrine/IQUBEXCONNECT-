package com.example.ble

import com.example.model.CallStatus
import com.example.model.ClusterImageTarget
import com.example.model.JoystickCommand
import com.example.model.MediaPlaybackState
import com.example.model.NavigationState
import com.example.model.ProtocolProfile
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Calendar
import java.util.UUID

/**
 * BLE packet framing, standard Bluetooth SIG profile codecs, and configurable
 * TVS iQube hex protocol encoder/decoder.
 */
object IqubeBleProtocol {

    // Real TVS SmartXonnect / iQube GATT Service & Characteristic identifiers
    // Service UUID spells ASCII "TVSMVGSASBENTORQ"
    val TVS_SMARTXONNECT_SERVICE_UUID: UUID =
        UUID.fromString("5456534d-5647-5341-5342-454e544f5251")
    const val TVS_NOTIFY_CHAR_HINT = "5354" // "ST" — Scooter Telemetry Notify
    const val TVS_WRITE_CHAR_HINT = "5352"  // "SR" — Scooter Command Write

    private const val TVS_FRAME_HEADER_A: Byte = 0x5A
    private const val TVS_FRAME_HEADER_B: Byte = 0x5B
    private const val TVS_FRAME_FOOTER: Byte = 0xFF.toByte()
    private const val TVS_XOR_KEY: Int = 0xEB

    const val TVS_DATA_ID_IGNITION: Int = 0x11
    const val TVS_DATA_ID_BATTERY_DTE: Int = 0x13
    const val TVS_DATA_ID_CALL: Int = 0x43
    const val TVS_DATA_ID_TIME_HEARTBEAT: Int = 0x4A
    const val TVS_DATA_ID_HELLO_OR_MSG: Int = 0x53
    const val TVS_DATA_ID_MEDIA: Int = 0x63

    // Standard Bluetooth SIG UUIDs
    val GENERIC_ACCESS_SERVICE_UUID: UUID = UUID.fromString("00001800-0000-1000-8000-00805f9b34fb")
    val DEVICE_NAME_CHAR_UUID: UUID = UUID.fromString("00002a00-0000-1000-8000-00805f9b34fb")
    val BATTERY_SERVICE_UUID: UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
    val BATTERY_LEVEL_CHAR_UUID: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
    val CURRENT_TIME_SERVICE_UUID: UUID = UUID.fromString("00001805-0000-1000-8000-00805f9b34fb")
    val CURRENT_TIME_CHAR_UUID: UUID = UUID.fromString("00002a2b-0000-1000-8000-00805f9b34fb")
    val DEVICE_INFO_SERVICE_UUID: UUID = UUID.fromString("0000180a-0000-1000-8000-00805f9b34fb")
    val MODEL_NUMBER_CHAR_UUID: UUID = UUID.fromString("00002a24-0000-1000-8000-00805f9b34fb")
    val SERIAL_NUMBER_CHAR_UUID: UUID = UUID.fromString("00002a25-0000-1000-8000-00805f9b34fb")
    val FIRMWARE_REV_CHAR_UUID: UUID = UUID.fromString("00002a26-0000-1000-8000-00805f9b34fb")
    val HARDWARE_REV_CHAR_UUID: UUID = UUID.fromString("00002a27-0000-1000-8000-00805f9b34fb")
    val SOFTWARE_REV_CHAR_UUID: UUID = UUID.fromString("00002a28-0000-1000-8000-00805f9b34fb")
    val MANUFACTURER_NAME_CHAR_UUID: UUID = UUID.fromString("00002a29-0000-1000-8000-00805f9b34fb")
    val ALERT_NOTIFICATION_SERVICE_UUID: UUID =
        UUID.fromString("00001811-0000-1000-8000-00805f9b34fb")
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private const val FRAME_TAIL: Byte = 0x55

    fun isTvsSmartXonnectService(uuid: UUID): Boolean =
        uuid == TVS_SMARTXONNECT_SERVICE_UUID ||
            uuid.toString().lowercase().startsWith("5456534d")

    fun isTvsNotifyChar(uuid: UUID): Boolean =
        uuid.toString().lowercase().contains(TVS_NOTIFY_CHAR_HINT)

    fun isTvsWriteChar(uuid: UUID): Boolean =
        uuid.toString().lowercase().contains(TVS_WRITE_CHAR_HINT)

    fun hexStringToBytes(hex: String): ByteArray {
        val cleaned = hex.replace(Regex("[^0-9A-Fa-f]"), "")
        if (cleaned.length < 2) return ByteArray(0)
        val evenLen = cleaned.length - (cleaned.length % 2)
        return ByteArray(evenLen / 2) { index ->
            cleaned.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }

    fun bytesToHexString(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it) }

    fun bytesToPrintableUtf8(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val trimmed = bytes.dropLastWhile { it == 0.toByte() }.toByteArray()
        if (trimmed.isEmpty()) return ""
        val printableCount = trimmed.count { b ->
            val v = b.toInt() and 0xFF
            v in 0x20..0x7E
        }
        return if (printableCount * 100 / trimmed.size >= 80) {
            String(trimmed, Charsets.UTF_8).trim()
        } else {
            ""
        }
    }

    fun shortUuid(uuid: UUID): String {
        val full = uuid.toString().uppercase()
        return if (full.endsWith("-0000-1000-8000-00805F9B34FB") && full.startsWith("0000")) {
            "0x${full.substring(4, 8)}"
        } else {
            full.take(8)
        }
    }

    fun serviceDisplayName(uuid: UUID): String = when {
        isTvsSmartXonnectService(uuid) -> "TVS SmartXonnect Cluster (TVSM)"
        uuid == BATTERY_SERVICE_UUID -> "Battery Service (0x180F)"
        uuid == CURRENT_TIME_SERVICE_UUID -> "Current Time Service (0x1805)"
        uuid == DEVICE_INFO_SERVICE_UUID -> "Device Information (0x180A)"
        uuid == ALERT_NOTIFICATION_SERVICE_UUID -> "Alert Notification (0x1811)"
        uuid == GENERIC_ACCESS_SERVICE_UUID -> "Generic Access (0x1800)"
        uuid == UUID.fromString("00001801-0000-1000-8000-00805f9b34fb") -> "Generic Attribute (0x1801)"
        else -> "Custom Service (${shortUuid(uuid)})"
    }

    fun characteristicDisplayName(uuid: UUID): String = when {
        isTvsNotifyChar(uuid) -> "TVS Telemetry Notify (5354)"
        isTvsWriteChar(uuid) -> "TVS Command Write (5352)"
        uuid == DEVICE_NAME_CHAR_UUID -> "Device Name"
        uuid == BATTERY_LEVEL_CHAR_UUID -> "Battery Level"
        uuid == CURRENT_TIME_CHAR_UUID -> "Current Time"
        uuid == MANUFACTURER_NAME_CHAR_UUID -> "Manufacturer"
        uuid == MODEL_NUMBER_CHAR_UUID -> "Model Number"
        uuid == SERIAL_NUMBER_CHAR_UUID -> "Serial Number"
        uuid == FIRMWARE_REV_CHAR_UUID -> "Firmware Version"
        uuid == HARDWARE_REV_CHAR_UUID -> "Hardware Version"
        uuid == SOFTWARE_REV_CHAR_UUID -> "Software Version"
        else -> "Char ${shortUuid(uuid)}"
    }

    /**
     * Builds a real 20-byte TVS SmartXonnect frame:
     * [Header (0x5A), DataId, 17 payload bytes XORed with 0xEB, Footer (0xFF)]
     */
    fun buildTvs20ByteFrame(
        dataId: Int,
        rawPayload: ByteArray = ByteArray(0),
        header: Byte = TVS_FRAME_HEADER_A,
        xorPayload: Boolean = true
    ): ByteArray {
        val frame = ByteArray(20)
        frame[0] = header
        frame[1] = (dataId and 0xFF).toByte()
        for (i in 0 until 17) {
            val rawByte = if (i < rawPayload.size) rawPayload[i].toInt() and 0xFF else 0x00
            frame[2 + i] = (if (xorPayload) rawByte xor TVS_XOR_KEY else rawByte).toByte()
        }
        frame[19] = TVS_FRAME_FOOTER
        return frame
    }

    /** Initial 0x53 Hello frame sent immediately after BLE subscribe to wake TVS telemetry stream. */
    fun encodeTvsHelloFrame(): ByteArray =
        buildTvs20ByteFrame(dataId = TVS_DATA_ID_HELLO_OR_MSG, rawPayload = ByteArray(17))

    /**
     * 0x4A Time-Sync Heartbeat frame sent every 2 seconds while connected to TVS SmartXonnect.
     * Morning (AM): 30 78 00 02 HH MM SS 00 00 05
     * Afternoon (PM): 43 78 00 02 HH MM SS 01 10 04
     */
    fun encodeTvsTimeHeartbeat(calendar: Calendar = Calendar.getInstance()): ByteArray {
        val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
        val isPm = hour24 >= 12
        val hour12 = when (val h = hour24 % 12) {
            0 -> 12
            else -> h
        }
        val minute = calendar.get(Calendar.MINUTE)
        val second = calendar.get(Calendar.SECOND)
        val payload = byteArrayOf(
            (if (isPm) 0x43 else 0x30).toByte(),
            0x78.toByte(),
            0x00.toByte(),
            0x02.toByte(),
            hour12.toByte(),
            minute.toByte(),
            second.toByte(),
            (if (isPm) 0x01 else 0x00).toByte(),
            (if (isPm) 0x10 else 0x00).toByte(),
            (if (isPm) 0x04 else 0x05).toByte()
        )
        return buildTvs20ByteFrame(dataId = TVS_DATA_ID_TIME_HEARTBEAT, rawPayload = payload)
    }

    /** 0x43 Incoming Call popup frame (max 17 ASCII chars). */
    fun encodeTvsCallFrame(callerText: String): ByteArray {
        val ascii = callerText.trim().take(17).toByteArray(Charsets.US_ASCII)
        return buildTvs20ByteFrame(dataId = TVS_DATA_ID_CALL, rawPayload = ascii)
    }

    /** 0x53 Text / WhatsApp message notification card (max 17 ASCII chars). */
    fun encodeTvsMessageFrame(messageText: String): ByteArray {
        val ascii = messageText.trim().take(17).toByteArray(Charsets.US_ASCII)
        return buildTvs20ByteFrame(dataId = TVS_DATA_ID_HELLO_OR_MSG, rawPayload = ascii)
    }

    /** 0x63 Music / Media track card (max 17 ASCII chars). */
    fun encodeTvsMediaFrame(trackText: String): ByteArray {
        val ascii = trackText.trim().take(17).toByteArray(Charsets.US_ASCII)
        return buildTvs20ByteFrame(dataId = TVS_DATA_ID_MEDIA, rawPayload = ascii)
    }

    private fun xorChecksum(bytes: ByteArray): Byte {
        var acc = 0
        for (b in bytes) {
            acc = acc xor (b.toInt() and 0xFF)
        }
        return acc.toByte()
    }

    private fun buildFramedPacket(header: ByteArray, payload: ByteArray): ByteArray {
        val body = ByteArrayOutputStream().apply {
            write(header)
            write(payload.size and 0xFF)
            write(payload)
        }.toByteArray()
        val checksum = xorChecksum(body)
        return ByteArrayOutputStream().apply {
            write(body)
            write(checksum.toInt())
            write(FRAME_TAIL.toInt())
        }.toByteArray()
    }

    /** Standard Bluetooth SIG Current Time Characteristic (0x2A2B) — 10 bytes */
    fun encodeStandardCurrentTime(calendar: Calendar = Calendar.getInstance()): ByteArray {
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        val second = calendar.get(Calendar.SECOND)
        // BLE Day of Week: Monday=1 .. Sunday=7
        val dow = when (calendar.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 0
        }
        return byteArrayOf(
            (year and 0xFF).toByte(),
            ((year shr 8) and 0xFF).toByte(),
            month.toByte(),
            day.toByte(),
            hour.toByte(),
            minute.toByte(),
            second.toByte(),
            dow.toByte(),
            0x00, // Fractions256
            0x01  // Manual time update
        )
    }

    /** Custom cluster time sync packet for scooters without SIG 0x2A2B */
    fun encodeClusterTimeSync(calendar: Calendar = Calendar.getInstance()): ByteArray {
        val header = byteArrayOf(0xAA.toByte(), 0x10)
        val payload = encodeStandardCurrentTime(calendar).copyOf(8)
        return buildFramedPacket(header, payload)
    }

    fun encodeCallAlert(
        status: CallStatus,
        callerName: String?,
        callerNumber: String?
    ): ByteArray {
        val header = byteArrayOf(0xAA.toByte(), 0x11)
        val statusByte: Byte = when (status) {
            CallStatus.IDLE -> 0x00
            CallStatus.RINGING -> 0x01
            CallStatus.ACTIVE -> 0x02
            CallStatus.MISSED -> 0x03
        }
        val safeName = (callerName?.takeIf { it.isNotBlank() } ?: "Unknown Caller")
            .take(24).toByteArray(Charsets.UTF_8)
        val safeNumber = (callerNumber?.takeIf { it.isNotBlank() } ?: "")
            .take(18).toByteArray(Charsets.UTF_8)

        val payload = ByteArrayOutputStream().apply {
            write(statusByte.toInt())
            write(safeName.size and 0xFF)
            write(safeName)
            write(safeNumber.size and 0xFF)
            write(safeNumber)
        }.toByteArray()
        return buildFramedPacket(header, payload)
    }

    fun encodeAppNotification(appName: String, title: String, message: String): ByteArray {
        val header = byteArrayOf(0xAA.toByte(), 0x12)
        val appCode: Byte = when {
            appName.contains("WhatsApp", ignoreCase = true) -> 0x01
            appName.contains("Message", ignoreCase = true) ||
                appName.contains("SMS", ignoreCase = true) -> 0x02
            appName.contains("Telegram", ignoreCase = true) -> 0x03
            appName.contains("Phone", ignoreCase = true) -> 0x04
            else -> 0x09
        }
        val titleBytes = title.take(20).toByteArray(Charsets.UTF_8)
        val msgBytes = message.take(48).toByteArray(Charsets.UTF_8)
        val payload = ByteArrayOutputStream().apply {
            write(appCode.toInt())
            write(titleBytes.size and 0xFF)
            write(titleBytes)
            write(msgBytes.size and 0xFF)
            write(msgBytes)
        }.toByteArray()
        return buildFramedPacket(header, payload)
    }

    fun encodeNavigation(nav: NavigationState): ByteArray {
        val header = byteArrayOf(0xAA.toByte(), 0x13)
        val activeByte: Byte = if (nav.isActive) 0x01 else 0x00
        val distBytes = nav.distanceText.take(14).toByteArray(Charsets.UTF_8)
        val instrBytes = nav.instruction.take(36).toByteArray(Charsets.UTF_8)
        val etaBytes = nav.etaText.take(12).toByteArray(Charsets.UTF_8)
        val payload = ByteArrayOutputStream().apply {
            write(activeByte.toInt())
            write(nav.maneuver.code.toInt())
            write(distBytes.size and 0xFF)
            write(distBytes)
            write(instrBytes.size and 0xFF)
            write(instrBytes)
            write(etaBytes.size and 0xFF)
            write(etaBytes)
        }.toByteArray()
        return buildFramedPacket(header, payload)
    }

    fun encodeMediaInfo(media: MediaPlaybackState): ByteArray {
        val header = byteArrayOf(0xAA.toByte(), 0x14)
        val stateByte: Byte = if (media.isPlaying) 0x01 else 0x00
        val titleBytes = media.title.take(28).toByteArray(Charsets.UTF_8)
        val artistBytes = media.artist.take(24).toByteArray(Charsets.UTF_8)
        val payload = ByteArrayOutputStream().apply {
            write(stateByte.toInt())
            write(titleBytes.size and 0xFF)
            write(titleBytes)
            write(artistBytes.size and 0xFF)
            write(artistBytes)
        }.toByteArray()
        return buildFramedPacket(header, payload)
    }

    fun encodeWelcomeName(name: String, profile: ProtocolProfile): ByteArray {
        val customHeader = hexStringToBytes(profile.welcomeNameHeaderHex)
            .takeIf { it.isNotEmpty() } ?: byteArrayOf(0xAA.toByte(), 0x31)
        val nameBytes = name.trim().take(20).toByteArray(Charsets.UTF_8)
        return buildFramedPacket(customHeader, nameBytes)
    }

    /** Encodes user-edited TPMS min-pressure thresholds to sync to the scooter cluster. */
    fun encodeTpmsThresholds(frontMinPsi: Float, rearMinPsi: Float): ByteArray {
        val header = byteArrayOf(0xAA.toByte(), 0x33)
        val payload = byteArrayOf(
            frontMinPsi.toInt().coerceIn(15, 60).toByte(),
            rearMinPsi.toInt().coerceIn(15, 65).toByte()
        )
        return buildFramedPacket(header, payload)
    }

    /** Requests a fresh full telemetry snapshot (battery, charging, TPMS, speed) on connect. */
    fun encodeTelemetryPollRequest(): ByteArray {
        val header = byteArrayOf(0xAA.toByte(), 0x01)
        return buildFramedPacket(header, byteArrayOf(0xFF.toByte()))
    }

    fun encodeImageStartFrame(
        target: ClusterImageTarget,
        totalBytes: Int,
        width: Int,
        height: Int,
        totalChunks: Int,
        profile: ProtocolProfile
    ): ByteArray {
        val headerHex = when (target) {
            ClusterImageTarget.WALLPAPER -> profile.wallpaperHeaderHex
            ClusterImageTarget.WELCOME_PHOTO -> profile.welcomePhotoHeaderHex
        }
        val header = hexStringToBytes(headerHex).takeIf { it.isNotEmpty() }
            ?: byteArrayOf(0xAA.toByte(), if (target == ClusterImageTarget.WALLPAPER) 0x30 else 0x32)
        val meta = ByteBuffer.allocate(11).order(ByteOrder.LITTLE_ENDIAN).apply {
            put(0x01) // START sub-opcode
            putInt(totalBytes)
            putShort(width.toShort())
            putShort(height.toShort())
            putShort(totalChunks.toShort())
        }.array()
        return buildFramedPacket(header, meta)
    }

    fun encodeImageChunkFrame(
        target: ClusterImageTarget,
        chunkIndex: Int,
        chunkBytes: ByteArray,
        profile: ProtocolProfile
    ): ByteArray {
        val headerHex = when (target) {
            ClusterImageTarget.WALLPAPER -> profile.wallpaperHeaderHex
            ClusterImageTarget.WELCOME_PHOTO -> profile.welcomePhotoHeaderHex
        }
        val header = hexStringToBytes(headerHex).takeIf { it.isNotEmpty() }
            ?: byteArrayOf(0xAA.toByte(), if (target == ClusterImageTarget.WALLPAPER) 0x30 else 0x32)
        val out = ByteArrayOutputStream().apply {
            write(header)
            write(0x02) // DATA CHUNK sub-opcode
            write(chunkIndex and 0xFF)
            write((chunkIndex shr 8) and 0xFF)
            write(chunkBytes)
        }.toByteArray()
        val checksum = xorChecksum(out)
        return ByteArrayOutputStream().apply {
            write(out)
            write(checksum.toInt())
        }.toByteArray()
    }

    fun encodeImageCommitFrame(
        target: ClusterImageTarget,
        fullDataCrc: Byte,
        profile: ProtocolProfile
    ): ByteArray {
        val headerHex = when (target) {
            ClusterImageTarget.WALLPAPER -> profile.wallpaperHeaderHex
            ClusterImageTarget.WELCOME_PHOTO -> profile.welcomePhotoHeaderHex
        }
        val header = hexStringToBytes(headerHex).takeIf { it.isNotEmpty() }
            ?: byteArrayOf(0xAA.toByte(), if (target == ClusterImageTarget.WALLPAPER) 0x30 else 0x32)
        return buildFramedPacket(header, byteArrayOf(0x03, fullDataCrc))
    }

    fun computeFullChecksum(bytes: ByteArray): Byte = xorChecksum(bytes)

    sealed interface DecodedNotification {
        data class BatteryLevel(val percent: Int) : DecodedNotification
        data class TvsBatteryAndRange(
            val batteryPercent: Int?,
            val dteRangeKmExact: Float?,
            val rawPayloadHex: String
        ) : DecodedNotification
        data class TvsIgnitionState(
            val ignitionOn: Boolean,
            val rawPayloadHex: String
        ) : DecodedNotification
        data class TvsRawFrame(
            val dataIdHex: String,
            val payloadHex: String
        ) : DecodedNotification
        data class ChargingStatus(
            val batteryPercent: Int?,
            val isCharging: Boolean,
            val estimatedRangeKm: Int?
        ) : DecodedNotification
        data class FuelStatus(
            val fuelPercent: Int?,
            val fuelRangeKm: Int?,
            val isReserve: Boolean
        ) : DecodedNotification
        data class TpmsReading(val frontPsi: Float, val rearPsi: Float) : DecodedNotification
        data class ClusterSpeed(val speedKmh: Float) : DecodedNotification
        data class JoystickEvent(val command: JoystickCommand) : DecodedNotification
    }

    private fun ByteArray.startsWithPrefix(prefix: ByteArray): Boolean {
        if (prefix.isEmpty() || this.size < prefix.size) return false
        for (i in prefix.indices) {
            if (this[i] != prefix[i]) return false
        }
        return true
    }

    private fun decodeTvs20ByteFrame(data: ByteArray): DecodedNotification? {
        if (data.size < 6) return null
        val b0 = data[0]
        val isDirectTvsHeader = b0 == TVS_FRAME_HEADER_A || b0 == TVS_FRAME_HEADER_B
        val b0Unmasked = ((b0.toInt() and 0xFF) xor TVS_XOR_KEY).toByte()
        val isFullXorTvsHeader = b0Unmasked == TVS_FRAME_HEADER_A || b0Unmasked == TVS_FRAME_HEADER_B

        if (!isDirectTvsHeader && !isFullXorTvsHeader) return null

        val frame: ByteArray = if (isDirectTvsHeader) {
            data
        } else {
            ByteArray(data.size) { idx -> ((data[idx].toInt() and 0xFF) xor TVS_XOR_KEY).toByte() }
        }

        val dataId = frame[1].toInt() and 0xFF
        val payloadEnd = if (frame.size >= 20 && frame[19] == TVS_FRAME_FOOTER) 19 else frame.size
        val rawPayload = frame.copyOfRange(2, payloadEnd)
        if (rawPayload.isEmpty()) return null

        // Some firmware versions send plaintext RX payloads; others XOR payload bytes with 0xEB.
        fun extractPayload(xorUnmask: Boolean): ByteArray = if (!xorUnmask) {
            rawPayload
        } else {
            ByteArray(rawPayload.size) { i -> ((rawPayload[i].toInt() and 0xFF) xor TVS_XOR_KEY).toByte() }
        }

        return when (dataId) {
            TVS_DATA_ID_BATTERY_DTE -> {
                // DataId 0x13: payload[0] = Battery %, payload[1..2] = Big-Endian tenths of a km (DTE)
                val directBatt = rawPayload[0].toInt() and 0xFF
                val xorBatt = directBatt xor TVS_XOR_KEY
                val useXor = directBatt > 100 && xorBatt in 0..100
                val payload = extractPayload(useXor)
                val batt = (payload[0].toInt() and 0xFF).takeIf { it in 0..100 }
                val dteKm = if (payload.size >= 3) {
                    val tenths = ((payload[1].toInt() and 0xFF) shl 8) or (payload[2].toInt() and 0xFF)
                    if (tenths in 1..4000) tenths / 10f else null
                } else null
                DecodedNotification.TvsBatteryAndRange(
                    batteryPercent = batt,
                    dteRangeKmExact = dteKm,
                    rawPayloadHex = bytesToHexString(payload)
                )
            }

            TVS_DATA_ID_IGNITION -> {
                // DataId 0x11: payload[3] = Ignition state (01 = ON, 00 = OFF)
                val payload = if (rawPayload.size >= 4) {
                    val b3 = rawPayload[3].toInt() and 0xFF
                    val b3Xor = b3 xor TVS_XOR_KEY
                    extractPayload(b3 !in 0..1 && b3Xor in 0..1)
                } else {
                    rawPayload
                }
                val ignitionOn = payload.size >= 4 && (payload[3].toInt() and 0xFF) == 0x01
                DecodedNotification.TvsIgnitionState(
                    ignitionOn = ignitionOn,
                    rawPayloadHex = bytesToHexString(payload)
                )
            }

            else -> {
                DecodedNotification.TvsRawFrame(
                    dataIdHex = "0x%02X".format(dataId),
                    payloadHex = bytesToHexString(rawPayload)
                )
            }
        }
    }

    fun decodeIncomingPacket(
        characteristicUuid: UUID,
        data: ByteArray,
        profile: ProtocolProfile
    ): DecodedNotification? {
        if (data.isEmpty()) return null

        // Standard BLE Battery Level characteristic (0x2A19)
        if (characteristicUuid == BATTERY_LEVEL_CHAR_UUID) {
            val pct = (data[0].toInt() and 0xFF).coerceIn(0, 100)
            return DecodedNotification.BatteryLevel(pct)
        }

        // Priority 1: Real TVS SmartXonnect 20-byte frames (0x5A / 0x5B ... 0xFF)
        decodeTvs20ByteFrame(data)?.let { return it }

        // Check Joystick control packets
        val rejectBytes = hexStringToBytes(profile.joystickRejectHex)
        if (data.startsWithPrefix(rejectBytes)) {
            return DecodedNotification.JoystickEvent(JoystickCommand.REJECT_CALL)
        }
        val playPauseBytes = hexStringToBytes(profile.joystickPlayPauseHex)
        if (data.startsWithPrefix(playPauseBytes)) {
            return DecodedNotification.JoystickEvent(JoystickCommand.MEDIA_PLAY_PAUSE)
        }
        val nextBytes = hexStringToBytes(profile.joystickNextHex)
        if (data.startsWithPrefix(nextBytes)) {
            return DecodedNotification.JoystickEvent(JoystickCommand.MEDIA_NEXT)
        }
        val prevBytes = hexStringToBytes(profile.joystickPrevHex)
        if (data.startsWithPrefix(prevBytes)) {
            return DecodedNotification.JoystickEvent(JoystickCommand.MEDIA_PREV)
        }

        // Check TPMS packet
        val tpmsPrefix = hexStringToBytes(profile.tpmsHeaderHex)
        if (data.startsWithPrefix(tpmsPrefix) &&
            data.size > maxOf(profile.tpmsFrontByteOffset, profile.tpmsRearByteOffset)
        ) {
            val divisor = profile.tpmsScaleDivisor.coerceAtLeast(0.1f)
            val front = (data[profile.tpmsFrontByteOffset].toInt() and 0xFF) / divisor
            val rear = (data[profile.tpmsRearByteOffset].toInt() and 0xFF) / divisor
            return DecodedNotification.TpmsReading(frontPsi = front, rearPsi = rear)
        }

        // Check Cluster Speed packet
        val speedPrefix = hexStringToBytes(profile.speedHeaderHex)
        if (data.startsWithPrefix(speedPrefix) && data.size > profile.speedByteOffset) {
            val speed = (data[profile.speedByteOffset].toInt() and 0xFF).toFloat()
            return DecodedNotification.ClusterSpeed(speedKmh = speed)
        }

        // Check Charging & Battery Status packet (EV)
        val chargePrefix = hexStringToBytes(profile.chargingHeaderHex)
        if (data.startsWithPrefix(chargePrefix) && data.size > profile.chargingFlagOffset) {
            val battery = if (data.size > profile.batteryByteOffset) {
                (data[profile.batteryByteOffset].toInt() and 0xFF).coerceIn(0, 100)
            } else null
            val isCharging = (data[profile.chargingFlagOffset].toInt() and 0xFF) != 0
            val range = if (data.size > profile.rangeByteOffset) {
                data[profile.rangeByteOffset].toInt() and 0xFF
            } else null
            return DecodedNotification.ChargingStatus(
                batteryPercent = battery,
                isCharging = isCharging,
                estimatedRangeKm = range
            )
        }

        // Check Petrol / Fuel Status packet (Jupiter, NTorq, Apache, Other Petrol Vehicles)
        val fuelPrefix = hexStringToBytes(profile.fuelHeaderHex)
        if (data.startsWithPrefix(fuelPrefix) && data.size > profile.fuelPercentByteOffset) {
            val fuelPct = (data[profile.fuelPercentByteOffset].toInt() and 0xFF).coerceIn(0, 100)
            val fuelRangeKm = if (data.size > profile.fuelRangeByteOffset) {
                data[profile.fuelRangeByteOffset].toInt() and 0xFF
            } else null
            val isReserve = if (data.size > profile.fuelReserveFlagOffset) {
                (data[profile.fuelReserveFlagOffset].toInt() and 0xFF) != 0
            } else {
                fuelPct <= 15
            }
            return DecodedNotification.FuelStatus(
                fuelPercent = fuelPct,
                fuelRangeKm = fuelRangeKm,
                isReserve = isReserve
            )
        }

        return null
    }
}
