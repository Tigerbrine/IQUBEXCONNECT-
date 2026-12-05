package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BleConnectionState
import com.example.model.GpsSpeedState
import com.example.model.NavigationState
import com.example.model.ProtocolProfile
import com.example.model.ScooterDeviceInfo
import com.example.model.ScooterTelemetry
import com.example.model.SyncStatusState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EvEmerald
import com.example.ui.theme.MonoTelemetryFontFamily
import com.example.ui.theme.ObsidianVoid
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun DashboardScreen(
    connectionState: BleConnectionState,
    connectionStatusDetail: String,
    bluetoothError: String?,
    connectedDeviceName: String?,
    pairedDeviceName: String,
    autoConnectEnabled: Boolean,
    welcomeName: String,
    telemetry: ScooterTelemetry,
    deviceInfo: ScooterDeviceInfo,
    syncStatus: SyncStatusState,
    gpsSpeed: GpsSpeedState,
    navigationState: NavigationState,
    protocolProfile: ProtocolProfile,
    hasLocationPermission: Boolean,
    onOpenScanSheet: () -> Unit,
    onDisconnect: () -> Unit,
    onDismissError: () -> Unit,
    onToggleAutoConnect: (Boolean) -> Unit,
    onSyncAllNow: () -> Unit,
    onSyncTimeNow: () -> Unit,
    onRequestLocationAndStartGps: () -> Unit,
    onResetPeakSpeed: () -> Unit,
    onOpenBleLab: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Hero Scooter Banner + BLE Connection Header
            item {
                HeroScooterCard(
                    connectionState = connectionState,
                    connectionStatusDetail = connectionStatusDetail,
                    scooterName = connectedDeviceName ?: pairedDeviceName.ifBlank { "TVS iQube" },
                    welcomeName = welcomeName,
                    rssiDbm = telemetry.rssiDbm,
                    autoConnectEnabled = autoConnectEnabled,
                    onConnectClick = onOpenScanSheet,
                    onDisconnectClick = onDisconnect,
                    onToggleAutoConnect = onToggleAutoConnect
                )
            }

            // 1b. Actionable BLE Connection Error Banner (if connection failed / timed out)
            if (!bluetoothError.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ble_error_banner")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "BLE Error",
                                    tint = CrimsonAlert
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Bluetooth Connection Issue",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = bluetoothError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = onOpenScanSheet,
                                    modifier = Modifier.testTag("ble_error_retry_button")
                                ) {
                                    Text("Retry Connect")
                                }
                                FilledTonalButton(
                                    onClick = onDismissError
                                ) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }
            }

            // 1c. Auto-Sync & Collected Scooter Info Card
            item {
                ScooterSyncInfoCard(
                    connectionState = connectionState,
                    deviceInfo = deviceInfo,
                    syncStatus = syncStatus,
                    onSyncAllNow = onSyncAllNow,
                    onInspectAllInfo = onOpenBleLab
                )
            }

            // 2. LIVE CHARGING STATUS (Home Screen — Feature #8)
            item {
                LiveChargingHomeCard(
                    connectionState = connectionState,
                    telemetry = telemetry
                )
            }

            // 3. LIVE SPEEDOMETER GAUGE (Phone GPS + Cluster BLE — Feature #6)
            item {
                LiveSpeedometerCard(
                    gpsSpeed = gpsSpeed,
                    clusterSpeedKmh = telemetry.clusterSpeedKmh,
                    hasLocationPermission = hasLocationPermission,
                    onStartGps = onRequestLocationAndStartGps,
                    onResetPeak = onResetPeakSpeed
                )
            }

            // 4. FRONT & REAR TYRE PRESSURE (TPMS — Feature #7)
            item {
                TpmsDualCard(
                    frontPsi = telemetry.frontTpmsPsi,
                    rearPsi = telemetry.rearTpmsPsi,
                    frontMinPsi = protocolProfile.frontMinPsi,
                    rearMinPsi = protocolProfile.rearMinPsi,
                    onConfigureTpmsHex = onOpenBleLab
                )
            }

            // 5. Active Navigation Mini-Banner (if Google Maps/OsmAnd active)
            if (navigationState.isActive) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Navigation,
                                    contentDescription = "Active Navigation",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${navigationState.maneuver.label} • ${navigationState.distanceText}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = navigationState.instruction,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // 6. Time & Date Sync Quick Action
            item {
                TimeSyncQuickCard(
                    lastSyncedMs = telemetry.lastTimeSyncedMs,
                    isConnected = connectionState == BleConnectionState.CONNECTED,
                    onSyncTimeNow = onSyncTimeNow
                )
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun HeroScooterCard(
    connectionState: BleConnectionState,
    connectionStatusDetail: String,
    scooterName: String,
    welcomeName: String,
    rssiDbm: Int?,
    autoConnectEnabled: Boolean,
    onConnectClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onToggleAutoConnect: (Boolean) -> Unit
) {
    val isConnected = connectionState == BleConnectionState.CONNECTED
    val isConnecting = connectionState == BleConnectionState.CONNECTING
    val statusColor = when (connectionState) {
        BleConnectionState.CONNECTED -> EvEmerald
        BleConnectionState.CONNECTING, BleConnectionState.SCANNING -> ElectricCyan
        BleConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isConnected) EvEmerald.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_iqube_hero_1796408659229),
                    contentDescription = "TVS iQube electric scooter",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Dark directional gradient so text on the left is effortlessly readable
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0.0f to ObsidianVoid.copy(alpha = 0.96f),
                                0.48f to ObsidianVoid.copy(alpha = 0.72f),
                                1.0f to Color.Transparent
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Brand + BLE Status Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.app_brand_display),
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan,
                                letterSpacing = 1.6.sp
                            )
                            Text(
                                text = "Hi, ${welcomeName.ifBlank { "Rider" }}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ObsidianVoid.copy(alpha = 0.8f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .clickable { if (isConnected) onDisconnectClick() else onConnectClick() }
                                .testTag("hero_ble_status_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when (connectionState) {
                                        BleConnectionState.CONNECTED -> "LIVE"
                                        BleConnectionState.CONNECTING -> "LINKING"
                                        BleConnectionState.SCANNING -> "SCANNING"
                                        BleConnectionState.DISCONNECTED -> "OFFLINE"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Bottom left scooter info + action button
                    Column {
                        Text(
                            text = scooterName,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = if (isConnected) {
                                "$connectionStatusDetail${rssiDbm?.let { " • $it dBm" } ?: ""}"
                            } else {
                                connectionStatusDetail
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoTelemetryFontFamily,
                            color = Color(0xFFB8C7DC),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                if (isConnected || isConnecting) onDisconnectClick() else onConnectClick()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isConnected || isConnecting) {
                                    MaterialTheme.colorScheme.surfaceVariant
                                } else {
                                    ElectricCyan
                                },
                                contentColor = if (isConnected || isConnecting) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    ObsidianVoid
                                }
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("hero_connect_button")
                        ) {
                            Icon(
                                imageVector = if (isConnected) {
                                    Icons.Rounded.BluetoothConnected
                                } else {
                                    Icons.Rounded.Bluetooth
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    isConnected -> stringResource(R.string.ble_disconnect_action)
                                    isConnecting -> "Cancel Linking"
                                    else -> stringResource(R.string.ble_connect_action)
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // Auto-Connect strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ble_auto_connect),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Automatically reconnects when your iQube wakes up",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoConnectEnabled,
                    onCheckedChange = onToggleAutoConnect,
                    modifier = Modifier.testTag("auto_connect_switch")
                )
            }
        }
    }
}

@Composable
private fun LiveChargingHomeCard(
    connectionState: BleConnectionState,
    telemetry: ScooterTelemetry
) {
    val isCharging = telemetry.isCharging == true
    val infiniteTransition = rememberInfiniteTransition(label = "chargePulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val accentColor = when {
        isCharging -> EvEmerald
        telemetry.isCharging == false -> ElectricCyan
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val statusText = when {
        isCharging -> stringResource(R.string.charging_on)
        telemetry.isCharging == false -> stringResource(R.string.charging_off)
        connectionState == BleConnectionState.CONNECTED -> "CONNECTED • AWAITING PACKET"
        else -> stringResource(R.string.charging_awaiting).uppercase()
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (isCharging) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isCharging) 1.5.dp else 1.dp,
            color = if (isCharging) EvEmerald.copy(alpha = pulseAlpha) else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_charging_status_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isCharging) {
                                Icons.Rounded.BatteryChargingFull
                            } else {
                                Icons.Rounded.BatteryStd
                            },
                            contentDescription = "Charging status icon",
                            tint = accentColor
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.charging_status_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = telemetry.chargeMode ?: if (connectionState == BleConnectionState.CONNECTED) {
                                "Listening on BLE Battery & Charge GATT"
                            } else {
                                "Connect scooter for live battery & charger state"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Clear ON / OFF Charging Badge
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isCharging) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = EvEmerald,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.battery_label).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = telemetry.batteryPercent?.let { "$it%" } ?: "--%",
                        style = MaterialTheme.typography.displayMedium,
                        fontFamily = MonoTelemetryFontFamily,
                        color = if (isCharging) EvEmerald else MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.est_range_label).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = telemetry.estimatedRangeKm?.let { "$it km" } ?: "-- km",
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = MonoTelemetryFontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val progress = (telemetry.batteryPercent ?: 0) / 100f
            LinearProgressIndicator(
                progress = { progress },
                color = if (isCharging) EvEmerald else ElectricCyan,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
            )
        }
    }
}

@Composable
private fun LiveSpeedometerCard(
    gpsSpeed: GpsSpeedState,
    clusterSpeedKmh: Float?,
    hasLocationPermission: Boolean,
    onStartGps: () -> Unit,
    onResetPeak: () -> Unit
) {
    val usingCluster = clusterSpeedKmh != null
    val displayedSpeed = clusterSpeedKmh ?: gpsSpeed.speedKmh
    val animatedSpeed by animateFloatAsState(
        targetValue = displayedSpeed.coerceIn(0f, 95f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 220f),
        label = "speedNeedle"
    )

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryCyan = MaterialTheme.colorScheme.primary
    val emerald = EvEmerald
    val amber = AmberWarning

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_speedometer_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Live Speed",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (gpsSpeed.hasFix || usingCluster) {
                                Icons.Rounded.GpsFixed
                            } else {
                                Icons.Rounded.GpsOff
                            },
                            contentDescription = null,
                            tint = if (usingCluster || gpsSpeed.hasFix) EvEmerald else AmberWarning,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (usingCluster) {
                                stringResource(R.string.speed_source_cluster)
                            } else {
                                stringResource(R.string.speed_source_gps)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Custom Canvas Radial Speedometer Arc (0..90 km/h)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(210.dp)
                        .padding(top = 12.dp)
                ) {
                    val strokeWidth = 14.dp.toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val arcSize = Size(diameter, diameter)
                    val startAngle = 150f
                    val maxSweep = 240f

                    // Background arc
                    drawArc(
                        color = trackColor,
                        startAngle = startAngle,
                        sweepAngle = maxSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )

                    // Active speed sweep arc
                    val ratio = (animatedSpeed / 90f).coerceIn(0f, 1f)
                    val sweep = maxSweep * ratio
                    val activeBrush = Brush.sweepGradient(
                        0.0f to emerald,
                        0.5f to primaryCyan,
                        0.85f to amber,
                        1.0f to CrimsonAlert
                    )
                    if (sweep > 1f) {
                        drawArc(
                            brush = activeBrush,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }

                    // Tick marks around the dial
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val innerR = (diameter / 2f) - 18.dp.toPx()
                    val outerR = (diameter / 2f) - 11.dp.toPx()
                    for (i in 0..9) {
                        val angleDeg = startAngle + (maxSweep * i / 9f)
                        val rad = Math.toRadians(angleDeg.toDouble())
                        val p1 = Offset(
                            center.x + (innerR * cos(rad)).toFloat(),
                            center.y + (innerR * sin(rad)).toFloat()
                        )
                        val p2 = Offset(
                            center.x + (outerR * cos(rad)).toFloat(),
                            center.y + (outerR * sin(rad)).toFloat()
                        )
                        drawLine(
                            color = if (i / 9f <= ratio) primaryCyan else trackColor,
                            start = p1,
                            end = p2,
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 18.dp)
                ) {
                    Text(
                        text = "${displayedSpeed.toInt()}",
                        style = MaterialTheme.typography.displayLarge,
                        fontFamily = MonoTelemetryFontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.speed_unit_kmh).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan,
                        letterSpacing = 1.5.sp
                    )
                }
            }

            // GPS accuracy & Peak Speed bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        !hasLocationPermission -> "GPS permission needed for live speed"
                        gpsSpeed.hasFix -> "Peak: ${gpsSpeed.peakSpeedKmh.toInt()} km/h • ±${gpsSpeed.accuracyMeters?.toInt() ?: 0}m"
                        gpsSpeed.isTracking -> "Acquiring GPS satellite lock…"
                        else -> "Tap Start GPS to track speed"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )

                if (!hasLocationPermission || !gpsSpeed.isTracking) {
                    FilledTonalButton(
                        onClick = onStartGps,
                        modifier = Modifier.testTag("start_gps_button")
                    ) {
                        Text(if (hasLocationPermission) "Start GPS" else "Enable GPS")
                    }
                } else {
                    FilledTonalButton(
                        onClick = onResetPeak,
                        modifier = Modifier.testTag("reset_peak_speed_button")
                    ) {
                        Text("Reset Peak")
                    }
                }
            }
        }
    }
}

@Composable
private fun TpmsDualCard(
    frontPsi: Float?,
    rearPsi: Float?,
    frontMinPsi: Float,
    rearMinPsi: Float,
    onConfigureTpmsHex: () -> Unit
) {
    val frontLow = frontPsi != null && frontPsi < frontMinPsi
    val rearLow = rearPsi != null && rearPsi < rearMinPsi
    val hasAlert = frontLow || rearLow

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (hasAlert) 1.5.dp else 1.dp,
            color = if (hasAlert) CrimsonAlert else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tpms_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.TireRepair,
                        contentDescription = null,
                        tint = if (hasAlert) CrimsonAlert else ElectricCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.tpms_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .clickable(onClick = onConfigureTpmsHex)
                        .testTag("tpms_configure_hex_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Configure TPMS BLE Hex",
                            modifier = Modifier.size(14.dp),
                            tint = ElectricCyan
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "BLE Hex",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }
            }

            AnimatedVisibility(visible = hasAlert) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Low pressure warning",
                            tint = CrimsonAlert
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${stringResource(R.string.tpms_low_alert)} — Inflate tyres before riding!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TyrePsiTile(
                    label = stringResource(R.string.tpms_front),
                    psi = frontPsi,
                    minThreshold = frontMinPsi,
                    isLow = frontLow,
                    modifier = Modifier.weight(1f)
                )
                TyrePsiTile(
                    label = stringResource(R.string.tpms_rear),
                    psi = rearPsi,
                    minThreshold = rearMinPsi,
                    isLow = rearLow,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TyrePsiTile(
    label: String,
    psi: Float?,
    minThreshold: Float,
    isLow: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = when {
        isLow -> CrimsonAlert
        psi != null -> EvEmerald
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (psi != null) 0.5f else 0.2f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = psi?.let { "%.1f".format(it) } ?: "--.-",
                    style = MaterialTheme.typography.headlineMedium,
                    fontFamily = MonoTelemetryFontFamily,
                    color = if (isLow) CrimsonAlert else MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "PSI",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isLow) "LOW (<${minThreshold.toInt()})" else "Min ${minThreshold.toInt()} PSI",
                style = MaterialTheme.typography.labelSmall,
                color = if (isLow) CrimsonAlert else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TimeSyncQuickCard(
    lastSyncedMs: Long?,
    isConnected: Boolean,
    onSyncTimeNow: () -> Unit
) {
    val timeFormatter = SimpleDateFormat("hh:mm a • dd MMM", Locale.getDefault())
    val lastSyncLabel = lastSyncedMs?.let { "Last synced ${timeFormatter.format(Date(it))}" }
        ?: "Syncs phone clock & date to iQube TFT"

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccessTime,
                        contentDescription = "Time & Date Sync",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.sync_time_now),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = lastSyncLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))
            FilledTonalButton(
                onClick = onSyncTimeNow,
                modifier = Modifier
                    .height(44.dp)
                    .testTag("sync_time_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isConnected) "Sync" else "Frame")
            }
        }
    }
}

@Composable
private fun ScooterSyncInfoCard(
    connectionState: BleConnectionState,
    deviceInfo: ScooterDeviceInfo,
    syncStatus: SyncStatusState,
    onSyncAllNow: () -> Unit,
    onInspectAllInfo: () -> Unit
) {
    val isConnected = connectionState == BleConnectionState.CONNECTED
    val timeFmt = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
    val infoPairs = buildList {
        deviceInfo.deviceName?.let { add("Scooter" to it) }
        deviceInfo.manufacturer?.let { add("Maker" to it) }
        deviceInfo.modelNumber?.let { add("Model" to it) }
        deviceInfo.firmwareVersion?.let { add("Firmware" to it) }
        deviceInfo.hardwareVersion?.let { add("Hardware" to it) }
        deviceInfo.serialNumber?.let { add("Serial" to it) }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            when {
                syncStatus.isSyncing -> ElectricCyan.copy(alpha = 0.65f)
                syncStatus.pendingEditsCount > 0 -> AmberWarning.copy(alpha = 0.6f)
                isConnected -> EvEmerald.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scooter_sync_info_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live Two-Way Sync & Scooter Info",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = when {
                            syncStatus.isSyncing -> syncStatus.syncStepMessage
                            syncStatus.pendingEditsCount > 0 ->
                                "${syncStatus.pendingEditsCount} edited item(s) waiting for BLE connect"
                            syncStatus.lastFullSyncMs != null ->
                                "${syncStatus.syncStepMessage} • ${timeFmt.format(Date(syncStatus.lastFullSyncMs))}"
                            else -> "Auto-collects scooter info & pushes your edits on connect"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (syncStatus.pendingEditsCount > 0) {
                            AmberWarning
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onSyncAllNow,
                    enabled = isConnected && !syncStatus.isSyncing,
                    modifier = Modifier.testTag("sync_all_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(if (syncStatus.isSyncing) "Syncing" else "Sync All")
                }
            }

            if (syncStatus.isSyncing) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    color = ElectricCyan,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                )
            }

            if (!syncStatus.lastSyncedEditNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = syncStatus.lastSyncedEditNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (syncStatus.pendingEditsCount > 0) AmberWarning else EvEmerald
                )
            }

            if (infoPairs.isNotEmpty() || deviceInfo.characteristicSnapshots.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        infoPairs.forEach { (label, value) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = MonoTelemetryFontFamily,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Collected BLE Fields",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${deviceInfo.characteristicSnapshots.size} fields • View in BLE Lab →",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                modifier = Modifier.clickable(onClick = onInspectAllInfo)
                            )
                        }
                    }
                }
            }
        }
    }
}
