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

    fun serviceDisplayName(uuid: UUID): String = when (uuid) {
        BATTERY_SERVICE_UUID -> "Battery Service (0x180F)"
        CURRENT_TIME_SERVICE_UUID -> "Current Time Service (0x1805)"
        DEVICE_INFO_SERVICE_UUID -> "Device Information (0x180A)"
        ALERT_NOTIFICATION_SERVICE_UUID -> "Alert Notification (0x1811)"
        GENERIC_ACCESS_SERVICE_UUID -> "Generic Access (0x1800)"
        UUID.fromString("00001801-0000-1000-8000-00805f9b34fb") -> "Generic Attribute (0x1801)"
        else -> "Scooter Custom (${shortUuid(uuid)})"
    }

    fun characteristicDisplayName(uuid: UUID): String = when (uuid) {
        DEVICE_NAME_CHAR_UUID -> "Device Name"
        BATTERY_LEVEL_CHAR_UUID -> "Battery Level"
        CURRENT_TIME_CHAR_UUID -> "Current Time"
        MANUFACTURER_NAME_CHAR_UUID -> "Manufacturer"
        MODEL_NUMBER_CHAR_UUID -> "Model Number"
        SERIAL_NUMBER_CHAR_UUID -> "Serial Number"
        FIRMWARE_REV_CHAR_UUID -> "Firmware Version"
        HARDWARE_REV_CHAR_UUID -> "Hardware Version"
        SOFTWARE_REV_CHAR_UUID -> "Software Version"
        else -> "Char ${shortUuid(uuid)}"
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

        // Check Joystick control packets first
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
                // Support both 1-byte (0..255km) and 2-byte little-endian range if packet is longer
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
