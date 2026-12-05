package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ClusterResolutionPreset
import com.example.model.ProtocolProfile
import com.example.model.RelayAppCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.scooterDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "iqube_x_connect_prefs"
)

data class ScooterUserSettings(
    val pairedScooterAddress: String = "",
    val pairedScooterName: String = "",
    val autoConnectEnabled: Boolean = true,
    val welcomeName: String = "Rider",
    val savedWallpaperPath: String = "",
    val savedWelcomePhotoPath: String = "",
    val quickReplyMessage: String = "Riding my iQube right now, will call you back shortly.",
    val autoQuickReplyOnReject: Boolean = true,
    val enabledRelayPackages: Set<String> = RelayAppCatalog.defaultEnabledPackages,
    val protocolProfile: ProtocolProfile = ProtocolProfile()
)

class ScooterPreferencesRepository(private val context: Context) {

    private object Keys {
        val PAIRED_ADDRESS = stringPreferencesKey("paired_address")
        val PAIRED_NAME = stringPreferencesKey("paired_name")
        val AUTO_CONNECT = booleanPreferencesKey("auto_connect")
        val WELCOME_NAME = stringPreferencesKey("welcome_name")
        val WALLPAPER_PATH = stringPreferencesKey("wallpaper_path")
        val WELCOME_PHOTO_PATH = stringPreferencesKey("welcome_photo_path")
        val QUICK_REPLY_MSG = stringPreferencesKey("quick_reply_msg")
        val AUTO_QUICK_REPLY = booleanPreferencesKey("auto_quick_reply")
        val ENABLED_PACKAGES = stringSetPreferencesKey("enabled_packages")

        // Protocol profile keys
        val CMD_WRITE_UUID = stringPreferencesKey("cmd_write_uuid")
        val TELEMETRY_NOTIFY_UUID = stringPreferencesKey("telemetry_notify_uuid")
        val MEDIA_TRANSFER_UUID = stringPreferencesKey("media_transfer_uuid")
        val WALLPAPER_HEADER = stringPreferencesKey("wallpaper_header")
        val WELCOME_NAME_HEADER = stringPreferencesKey("welcome_name_header")
        val WELCOME_PHOTO_HEADER = stringPreferencesKey("welcome_photo_header")
        val TPMS_HEADER = stringPreferencesKey("tpms_header")
        val TPMS_FRONT_OFFSET = intPreferencesKey("tpms_front_offset")
        val TPMS_REAR_OFFSET = intPreferencesKey("tpms_rear_offset")
        val TPMS_SCALE_DIVISOR = floatPreferencesKey("tpms_scale_divisor")
        val SPEED_HEADER = stringPreferencesKey("speed_header")
        val SPEED_OFFSET = intPreferencesKey("speed_offset")
        val CHARGING_HEADER = stringPreferencesKey("charging_header")
        val BATTERY_OFFSET = intPreferencesKey("battery_offset")
        val CHARGING_FLAG_OFFSET = intPreferencesKey("charging_flag_offset")
        val RANGE_OFFSET = intPreferencesKey("range_offset")
        val JOYSTICK_REJECT_HEX = stringPreferencesKey("joystick_reject_hex")
        val JOYSTICK_PLAY_PAUSE_HEX = stringPreferencesKey("joystick_play_pause_hex")
        val JOYSTICK_NEXT_HEX = stringPreferencesKey("joystick_next_hex")
        val JOYSTICK_PREV_HEX = stringPreferencesKey("joystick_prev_hex")
        val RESOLUTION_PRESET = stringPreferencesKey("resolution_preset")
        val FRONT_MIN_PSI = floatPreferencesKey("front_min_psi")
        val REAR_MIN_PSI = floatPreferencesKey("rear_min_psi")
    }

    val settingsFlow: Flow<ScooterUserSettings> = context.scooterDataStore.data.map { prefs ->
        val defaults = ProtocolProfile()
        ScooterUserSettings(
            pairedScooterAddress = prefs[Keys.PAIRED_ADDRESS] ?: "",
            pairedScooterName = prefs[Keys.PAIRED_NAME] ?: "",
            autoConnectEnabled = prefs[Keys.AUTO_CONNECT] ?: true,
            welcomeName = prefs[Keys.WELCOME_NAME] ?: "Rider",
            savedWallpaperPath = prefs[Keys.WALLPAPER_PATH] ?: "",
            savedWelcomePhotoPath = prefs[Keys.WELCOME_PHOTO_PATH] ?: "",
            quickReplyMessage = prefs[Keys.QUICK_REPLY_MSG]
                ?: "Riding my iQube right now, will call you back shortly.",
            autoQuickReplyOnReject = prefs[Keys.AUTO_QUICK_REPLY] ?: true,
            enabledRelayPackages = prefs[Keys.ENABLED_PACKAGES]
                ?: RelayAppCatalog.defaultEnabledPackages,
            protocolProfile = ProtocolProfile(
                commandWriteCharUuid = prefs[Keys.CMD_WRITE_UUID] ?: defaults.commandWriteCharUuid,
                telemetryNotifyCharUuid = prefs[Keys.TELEMETRY_NOTIFY_UUID]
                    ?: defaults.telemetryNotifyCharUuid,
                mediaTransferCharUuid = prefs[Keys.MEDIA_TRANSFER_UUID]
                    ?: defaults.mediaTransferCharUuid,
                wallpaperHeaderHex = prefs[Keys.WALLPAPER_HEADER] ?: defaults.wallpaperHeaderHex,
                welcomeNameHeaderHex = prefs[Keys.WELCOME_NAME_HEADER]
                    ?: defaults.welcomeNameHeaderHex,
                welcomePhotoHeaderHex = prefs[Keys.WELCOME_PHOTO_HEADER]
                    ?: defaults.welcomePhotoHeaderHex,
                tpmsHeaderHex = prefs[Keys.TPMS_HEADER] ?: defaults.tpmsHeaderHex,
                tpmsFrontByteOffset = prefs[Keys.TPMS_FRONT_OFFSET]
                    ?: defaults.tpmsFrontByteOffset,
                tpmsRearByteOffset = prefs[Keys.TPMS_REAR_OFFSET] ?: defaults.tpmsRearByteOffset,
                tpmsScaleDivisor = prefs[Keys.TPMS_SCALE_DIVISOR] ?: defaults.tpmsScaleDivisor,
                speedHeaderHex = prefs[Keys.SPEED_HEADER] ?: defaults.speedHeaderHex,
                speedByteOffset = prefs[Keys.SPEED_OFFSET] ?: defaults.speedByteOffset,
                chargingHeaderHex = prefs[Keys.CHARGING_HEADER] ?: defaults.chargingHeaderHex,
                batteryByteOffset = prefs[Keys.BATTERY_OFFSET] ?: defaults.batteryByteOffset,
                chargingFlagOffset = prefs[Keys.CHARGING_FLAG_OFFSET]
                    ?: defaults.chargingFlagOffset,
                rangeByteOffset = prefs[Keys.RANGE_OFFSET] ?: defaults.rangeByteOffset,
                joystickRejectHex = prefs[Keys.JOYSTICK_REJECT_HEX] ?: defaults.joystickRejectHex,
                joystickPlayPauseHex = prefs[Keys.JOYSTICK_PLAY_PAUSE_HEX]
                    ?: defaults.joystickPlayPauseHex,
                joystickNextHex = prefs[Keys.JOYSTICK_NEXT_HEX] ?: defaults.joystickNextHex,
                joystickPrevHex = prefs[Keys.JOYSTICK_PREV_HEX] ?: defaults.joystickPrevHex,
                resolutionPreset = ClusterResolutionPreset.fromKey(prefs[Keys.RESOLUTION_PRESET]),
                frontMinPsi = prefs[Keys.FRONT_MIN_PSI] ?: defaults.frontMinPsi,
                rearMinPsi = prefs[Keys.REAR_MIN_PSI] ?: defaults.rearMinPsi
            )
        )
    }

    suspend fun savePairedScooter(address: String, name: String) {
        context.scooterDataStore.edit { prefs ->
            prefs[Keys.PAIRED_ADDRESS] = address
            prefs[Keys.PAIRED_NAME] = name
        }
    }

    suspend fun setAutoConnect(enabled: Boolean) {
        context.scooterDataStore.edit { prefs -> prefs[Keys.AUTO_CONNECT] = enabled }
    }

    suspend fun saveWelcomeName(name: String) {
        context.scooterDataStore.edit { prefs -> prefs[Keys.WELCOME_NAME] = name.take(20) }
    }

    suspend fun saveWallpaperPath(path: String) {
        context.scooterDataStore.edit { prefs -> prefs[Keys.WALLPAPER_PATH] = path }
    }

    suspend fun saveWelcomePhotoPath(path: String) {
        context.scooterDataStore.edit { prefs -> prefs[Keys.WELCOME_PHOTO_PATH] = path }
    }

    suspend fun saveQuickReplyConfig(message: String, autoReply: Boolean) {
        context.scooterDataStore.edit { prefs ->
            prefs[Keys.QUICK_REPLY_MSG] = message.take(140)
            prefs[Keys.AUTO_QUICK_REPLY] = autoReply
        }
    }

    suspend fun toggleRelayPackage(packageName: String, enabled: Boolean) {
        context.scooterDataStore.edit { prefs ->
            val current = (prefs[Keys.ENABLED_PACKAGES] ?: RelayAppCatalog.defaultEnabledPackages)
                .toMutableSet()
            if (enabled) current.add(packageName) else current.remove(packageName)
            prefs[Keys.ENABLED_PACKAGES] = current
        }
    }

    suspend fun saveProtocolProfile(profile: ProtocolProfile) {
        context.scooterDataStore.edit { prefs ->
            prefs[Keys.CMD_WRITE_UUID] = profile.commandWriteCharUuid.trim()
            prefs[Keys.TELEMETRY_NOTIFY_UUID] = profile.telemetryNotifyCharUuid.trim()
            prefs[Keys.MEDIA_TRANSFER_UUID] = profile.mediaTransferCharUuid.trim()
            prefs[Keys.WALLPAPER_HEADER] = profile.wallpaperHeaderHex.trim().uppercase()
            prefs[Keys.WELCOME_NAME_HEADER] = profile.welcomeNameHeaderHex.trim().uppercase()
            prefs[Keys.WELCOME_PHOTO_HEADER] = profile.welcomePhotoHeaderHex.trim().uppercase()
            prefs[Keys.TPMS_HEADER] = profile.tpmsHeaderHex.trim().uppercase()
            prefs[Keys.TPMS_FRONT_OFFSET] = profile.tpmsFrontByteOffset.coerceIn(0, 64)
            prefs[Keys.TPMS_REAR_OFFSET] = profile.tpmsRearByteOffset.coerceIn(0, 64)
            prefs[Keys.TPMS_SCALE_DIVISOR] = profile.tpmsScaleDivisor.coerceAtLeast(0.1f)
            prefs[Keys.SPEED_HEADER] = profile.speedHeaderHex.trim().uppercase()
            prefs[Keys.SPEED_OFFSET] = profile.speedByteOffset.coerceIn(0, 64)
            prefs[Keys.CHARGING_HEADER] = profile.chargingHeaderHex.trim().uppercase()
            prefs[Keys.BATTERY_OFFSET] = profile.batteryByteOffset.coerceIn(0, 64)
            prefs[Keys.CHARGING_FLAG_OFFSET] = profile.chargingFlagOffset.coerceIn(0, 64)
            prefs[Keys.RANGE_OFFSET] = profile.rangeByteOffset.coerceIn(0, 64)
            prefs[Keys.JOYSTICK_REJECT_HEX] = profile.joystickRejectHex.trim().uppercase()
            prefs[Keys.JOYSTICK_PLAY_PAUSE_HEX] = profile.joystickPlayPauseHex.trim().uppercase()
            prefs[Keys.JOYSTICK_NEXT_HEX] = profile.joystickNextHex.trim().uppercase()
            prefs[Keys.JOYSTICK_PREV_HEX] = profile.joystickPrevHex.trim().uppercase()
            prefs[Keys.RESOLUTION_PRESET] = profile.resolutionPreset.key
            prefs[Keys.FRONT_MIN_PSI] = profile.frontMinPsi.coerceIn(15f, 50f)
            prefs[Keys.REAR_MIN_PSI] = profile.rearMinPsi.coerceIn(15f, 55f)
        }
    }
}
