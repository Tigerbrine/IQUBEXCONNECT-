package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ble.ScooterBleManager
import com.example.data.ScooterPreferencesRepository
import com.example.model.BleConnectionState
import com.example.model.JoystickCommand
import com.example.relay.CallStateMonitor
import com.example.relay.ClusterRelayHub
import com.example.relay.GpsSpeedTracker
import com.example.relay.MediaRelayController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Foreground service keeping BLE auto-connect, telemetry listeners, GPS speed,
 * call sync, joystick commands, and low-TPMS warning alerts active during rides.
 */
class ScooterConnectionService : Service() {

    companion object {
        const val ACTION_START = "com.example.action.START_SCOOTER_SERVICE"
        const val ACTION_STOP = "com.example.action.STOP_SCOOTER_SERVICE"

        private const val CHANNEL_STATUS = "iqube_ble_status"
        private const val CHANNEL_ALERTS = "iqube_tpms_alerts"
        private const val NOTIFICATION_ID_STATUS = 1001
        private const val NOTIFICATION_ID_TPMS = 1002

        fun start(context: Context) {
            val intent = Intent(context, ScooterConnectionService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ScooterConnectionService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var bleManager: ScooterBleManager
    private lateinit var prefsRepo: ScooterPreferencesRepository
    private lateinit var callMonitor: CallStateMonitor
    private lateinit var mediaController: MediaRelayController
    private lateinit var gpsTracker: GpsSpeedTracker
    private var lastTpmsAlertTimeMs = 0L

    override fun onCreate() {
        super.onCreate()
        bleManager = ScooterBleManager.getInstance(applicationContext)
        prefsRepo = ScooterPreferencesRepository(applicationContext)
        callMonitor = CallStateMonitor(applicationContext, bleManager)
        mediaController = MediaRelayController(applicationContext, bleManager)
        gpsTracker = GpsSpeedTracker(applicationContext)

        createNotificationChannels()
        observeSettingsAndTelemetry()
        observeJoystickCommands()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        startAsForeground()
        callMonitor.start()
        gpsTracker.start()
        mediaController.refreshActiveSession()
        return START_STICKY
    }

    override fun onDestroy() {
        callMonitor.stop()
        gpsTracker.stop()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAsForeground() {
        val notification = buildStatusNotification(
            title = "Xconnect Active",
            content = "Monitoring BLE vehicle link & live ride telemetry"
        )
        val hasLocationPerm = gpsTracker.hasLocationPermission()
        val hasBlePerm = bleManager.hasBlePermissions()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var type = 0
            if (hasBlePerm) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            if (hasLocationPerm) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            if (type == 0) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else type
        } else {
            0
        }

        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID_STATUS, notification, fgsType)
        }
    }

    private fun observeSettingsAndTelemetry() {
        serviceScope.launch {
            prefsRepo.settingsFlow.collect { settings ->
                ClusterRelayHub.enabledPackages = settings.enabledRelayPackages
                ClusterRelayHub.quickReplyMessage = settings.quickReplyMessage
                ClusterRelayHub.autoQuickReplyEnabled = settings.autoQuickReplyOnReject
                bleManager.rebindProtocolCharacteristics(settings.protocolProfile)

                if (settings.autoConnectEnabled &&
                    !bleManager.userRequestedDisconnect &&
                    settings.pairedScooterAddress.isNotBlank() &&
                    bleManager.connectionState.value == BleConnectionState.DISCONNECTED &&
                    bleManager.hasBlePermissions() &&
                    bleManager.isBluetoothEnabled()
                ) {
                    bleManager.connect(
                        address = settings.pairedScooterAddress,
                        displayName = settings.pairedScooterName.ifBlank { "Xconnect Vehicle" },
                        autoConnect = true
                    )
                }
            }
        }

        serviceScope.launch {
            combine(
                bleManager.connectionState,
                bleManager.connectedDeviceName,
                bleManager.telemetry
            ) { state, name, telemetry ->
                Triple(state, name, telemetry)
            }.collect { (state, name, telemetry) ->
                val title = when (state) {
                    BleConnectionState.CONNECTED -> "${name ?: "Vehicle"} Connected"
                    BleConnectionState.CONNECTING -> "Connecting to ${name ?: "Device"}…"
                    BleConnectionState.SCANNING -> "Scanning nearby BLE devices…"
                    BleConnectionState.DISCONNECTED -> "Xconnect Standby"
                }
                val contentText = if (telemetry.fuelPercent != null) {
                    val rangePart = telemetry.fuelRangeKm?.let { " • Est. $it km" } ?: ""
                    "Petrol ${telemetry.fuelPercent}%$rangePart"
                } else {
                    val battStr = telemetry.batteryPercent?.let { "$it%" } ?: "--%"
                    val chargeStr = when (telemetry.isCharging) {
                        true -> "Charging ON"
                        false -> "Not Charging"
                        null -> "Awaiting BLE"
                    }
                    "Battery $battStr • $chargeStr"
                }
                updateStatusNotification(title, contentText)

                // Trigger low TPMS alert if either tyre drops below threshold
                val profile = bleManager.activeProfile
                val frontLow = telemetry.frontTpmsPsi != null &&
                    telemetry.frontTpmsPsi < profile.frontMinPsi
                val rearLow = telemetry.rearTpmsPsi != null &&
                    telemetry.rearTpmsPsi < profile.rearMinPsi
                if ((frontLow || rearLow) &&
                    System.currentTimeMillis() - lastTpmsAlertTimeMs > 60_000L
                ) {
                    lastTpmsAlertTimeMs = System.currentTimeMillis()
                    postLowTpmsNotification(telemetry.frontTpmsPsi, telemetry.rearTpmsPsi)
                }
            }
        }
    }

    private fun observeJoystickCommands() {
        serviceScope.launch {
            bleManager.joystickEvents.collect { command ->
                when (command) {
                    JoystickCommand.REJECT_CALL -> callMonitor.rejectCallFromCluster()
                    JoystickCommand.MEDIA_PLAY_PAUSE -> mediaController.togglePlayPause()
                    JoystickCommand.MEDIA_NEXT -> mediaController.skipNext()
                    JoystickCommand.MEDIA_PREV -> mediaController.skipPrevious()
                }
            }
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_STATUS,
                    "Scooter BLE Connection",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ALERTS,
                    "Tyre Pressure (TPMS) Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }
    }

    private fun buildStatusNotification(title: String, content: String): Notification {
        val launchIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_STATUS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setContentIntent(launchIntent)
            .build()
    }

    private fun updateStatusNotification(title: String, content: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIFICATION_ID_STATUS, buildStatusNotification(title, content))
    }

    private fun postLowTpmsNotification(frontPsi: Float?, rearPsi: Float?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val frontText = frontPsi?.let { "%.1f PSI".format(it) } ?: "--"
        val rearText = rearPsi?.let { "%.1f PSI".format(it) } ?: "--"
        val alert = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Low Tyre Pressure Detected")
            .setContentText("Front: $frontText • Rear: $rearText — Check tyres before riding.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIFICATION_ID_TPMS, alert)
    }
}
