package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BleConnectionState
import com.example.model.DetectedVehicleProfile
import com.example.model.GattServiceInfo
import com.example.model.ScooterDeviceInfo
import com.example.model.ScooterTelemetry
import com.example.model.VehicleCategory
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EvEmerald
import com.example.ui.theme.MonoTelemetryFontFamily
import com.example.ui.theme.ObsidianVoid

@Composable
fun VehicleHeroCard(
    connectionState: BleConnectionState,
    connectionStatusDetail: String,
    vehicleProfile: DetectedVehicleProfile,
    welcomeName: String,
    rssiDbm: Int?,
    autoConnectEnabled: Boolean,
    onConnectClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onToggleAutoConnect: (Boolean) -> Unit,
    onSelectVehicleColor: (String) -> Unit,
    onOpenVehiclePicker: () -> Unit
) {
    val isConnected = connectionState == BleConnectionState.CONNECTED
    val isConnecting = connectionState == BleConnectionState.CONNECTING
    val statusColor = when (connectionState) {
        BleConnectionState.CONNECTED -> EvEmerald
        BleConnectionState.CONNECTING, BleConnectionState.SCANNING -> ElectricCyan
        BleConnectionState.DISCONNECTED -> Color(0xFF94A3B8)
    }

    val selectedSwatchColor = Color(vehicleProfile.selectedColorHex)

    val heroImageRes: Int? = when (vehicleProfile.category) {
        VehicleCategory.TVS_IQUBE_EV, VehicleCategory.OTHER_EV_SCOOTER ->
            R.drawable.img_iqube_hero_1796408659229
        VehicleCategory.TVS_JUPITER_PETROL,
        VehicleCategory.TVS_NTORQ_PETROL,
        VehicleCategory.OTHER_PETROL_SCOOTER ->
            R.drawable.img_petrol_scooter_1796472637116
        VehicleCategory.TVS_APACHE_MOTORCYCLE, VehicleCategory.OTHER_MOTORCYCLE ->
            R.drawable.img_petrol_motorcycle_1796472637583
        VehicleCategory.CAR_VEHICLE, VehicleCategory.GENERIC_BLE_DEVICE -> null
    }

    val verifyBadgeColor = when {
        vehicleProfile.isVerifiedTvs -> EvEmerald
        vehicleProfile.isVerifiedVehicle -> ElectricCyan
        else -> AmberWarning
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isConnected) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vehicle_hero_card")
    ) {
        Column {
            // Vehicle studio banner with photo + verification + live BLE controls
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(224.dp)
            ) {
                if (heroImageRes != null) {
                    Image(
                        painter = painterResource(id = heroImageRes),
                        contentDescription = vehicleProfile.displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Studio artwork canvas for Car/OBD or Generic Bluetooth Device
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF0A1220),
                                        selectedSwatchColor.copy(alpha = 0.35f),
                                        Color(0xFF0B1726)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Icon(
                            imageVector = if (vehicleProfile.category == VehicleCategory.CAR_VEHICLE) {
                                Icons.Rounded.DirectionsCar
                            } else {
                                Icons.Rounded.DevicesOther
                            },
                            contentDescription = vehicleProfile.displayTitle,
                            tint = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier
                                .padding(end = 18.dp)
                                .size(136.dp)
                        )
                    }
                }

                // Subtle vehicle color rim glow on right + dark readable gradient on left
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0.0f to ObsidianVoid.copy(alpha = 0.96f),
                                0.55f to ObsidianVoid.copy(alpha = 0.72f),
                                1.0f to selectedSwatchColor.copy(alpha = 0.22f)
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Row: Verification Shield Pill + BLE Live Status Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ObsidianVoid.copy(alpha = 0.82f),
                            border = BorderStroke(1.dp, verifyBadgeColor.copy(alpha = 0.65f)),
                            modifier = Modifier.testTag("vehicle_verification_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (vehicleProfile.isVerifiedVehicle) {
                                        Icons.Rounded.Verified
                                    } else {
                                        Icons.Rounded.Info
                                    },
                                    contentDescription = "Verification status",
                                    tint = verifyBadgeColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = vehicleProfile.verificationLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = verifyBadgeColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ObsidianVoid.copy(alpha = 0.82f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .clickable { if (isConnected) onDisconnectClick() else onConnectClick() }
                                .testTag("hero_ble_status_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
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

                    // Middle: Rider greeting + Verified Vehicle Name + Specs
                    Column {
                        Text(
                            text = "Hi, ${welcomeName.ifBlank { "Rider" }} • ${vehicleProfile.brand}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                        Text(
                            text = vehicleProfile.displayTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            text = vehicleProfile.tankOrBatterySpec,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1
                        )
                        Text(
                            text = if (isConnected) {
                                "$connectionStatusDetail${rssiDbm?.let { " • $it dBm" } ?: ""}"
                            } else {
                                vehicleProfile.verificationDetail
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoTelemetryFontFamily,
                            color = Color(0xFF94A3B8),
                            maxLines = 1
                        )
                    }

                    // Bottom Action Row: Connect/Disconnect + Change Vehicle Profile
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (isConnected || isConnecting) onDisconnectClick() else onConnectClick()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isConnected || isConnecting) {
                                    Color(0xFF223044)
                                } else {
                                    ElectricCyan
                                },
                                contentColor = if (isConnected || isConnecting) {
                                    Color.White
                                } else {
                                    ObsidianVoid
                                }
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("hero_connect_button")
                        ) {
                            Icon(
                                imageVector = if (isConnected) {
                                    Icons.Rounded.BluetoothConnected
                                } else {
                                    Icons.Rounded.Bluetooth
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    isConnected -> stringResource(R.string.ble_disconnect_action)
                                    isConnecting -> "Cancel"
                                    else -> stringResource(R.string.ble_connect_action)
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        Surface(
                            color = ObsidianVoid.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .clickable(onClick = onOpenVehiclePicker)
                                .testTag("switch_vehicle_profile_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "Switch vehicle type",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Vehicle",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Vehicle Color Swatch Strip (shows exact vehicle color + lets user match their color)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(selectedSwatchColor)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Color: ${vehicleProfile.selectedColorName}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = vehicleProfile.powertrain.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    vehicleProfile.availableColors.forEach { option ->
                        val isSelected = option.name.equals(vehicleProfile.selectedColorName, ignoreCase = true)
                        val swatchColor = Color(option.hexColor)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    },
                                    shape = CircleShape
                                )
                                .clickable { onSelectVehicleColor(option.name) }
                                .testTag("vehicle_color_${option.name}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                val checkTint = if (option.hexColor == 0xFFF1F5F9 ||
                                    option.hexColor == 0xFFEAEFF5 ||
                                    option.hexColor == 0xFFE2E8F0
                                ) {
                                    Color.Black
                                } else {
                                    Color.White
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = option.name,
                                    tint = checkTint,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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
                        text = "Auto-reconnects when your paired vehicle or device is nearby",
                        style = MaterialTheme.typography.bodySmall,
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
fun LiveEvChargingCard(
    connectionState: BleConnectionState,
    telemetry: ScooterTelemetry,
    configuredFullRangeKm: Int,
    onSelectFullRangeKm: (Int) -> Unit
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
        isCharging -> MaterialTheme.colorScheme.secondary
        telemetry.isCharging == false -> MaterialTheme.colorScheme.primary
        telemetry.batteryPercent != null -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val statusText = when {
        isCharging -> stringResource(R.string.charging_on)
        telemetry.isCharging == false -> stringResource(R.string.charging_off)
        telemetry.isTvsSmartXonnectDetected && telemetry.batteryPercent != null -> "TVS LIVE (0x13)"
        telemetry.isTvsSmartXonnectDetected -> "TVS LINKED • 0x4A ACTIVE"
        connectionState == BleConnectionState.CONNECTED -> "CONNECTED • AWAITING PACKET"
        else -> stringResource(R.string.charging_awaiting).uppercase()
    }

    val displayedRangeText = when {
        telemetry.estimatedRangeExactKm != null -> "${"%.1f".format(telemetry.estimatedRangeExactKm)} km"
        telemetry.estimatedRangeKm != null -> "${telemetry.estimatedRangeKm} km"
        telemetry.batteryPercent != null -> {
            val fallbackKm = (telemetry.batteryPercent * configuredFullRangeKm) / 100f
            "${"%.1f".format(fallbackKm)} km"
        }
        else -> "-- km"
    }

    val displayedRangeSource = when {
        !telemetry.rangeSource.isNullOrBlank() -> telemetry.rangeSource
        telemetry.batteryPercent != null -> "Est. (${configuredFullRangeKm}km pack)"
        telemetry.isTvsSmartXonnectDetected -> "Awaiting 0x13 DTE frame"
        else -> "Cluster DTE Range"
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
            color = if (isCharging) {
                MaterialTheme.colorScheme.secondary.copy(alpha = pulseAlpha)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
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
                            text = telemetry.chargeMode ?: when {
                                telemetry.isTvsSmartXonnectDetected ->
                                    "TVS SmartXonnect 0x4A Heartbeat #${telemetry.heartbeatCount}"
                                connectionState == BleConnectionState.CONNECTED ->
                                    "Listening on EV Battery & Charge GATT"
                                else -> "Connect EV for live battery, DTE range & charger state"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isCharging) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = accentColor,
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

            // Live TVS Ignition + Protocol Status Pills (when connected or decoded)
            if (telemetry.ignitionOn != null || telemetry.isTvsSmartXonnectDetected) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    telemetry.ignitionOn?.let { ignOn ->
                        val ignColor = if (ignOn) EvEmerald else AmberWarning
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = ignColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ignColor.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("ignition_status_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PowerSettingsNew,
                                    contentDescription = "Ignition status",
                                    tint = ignColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (ignOn) "IGNITION ON (0x11)" else "IGNITION OFF (0x11)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ignColor
                                )
                            }
                        }
                    }

                    if (telemetry.isTvsSmartXonnectDetected) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.testTag("tvs_protocol_active_pill")
                        ) {
                            Text(
                                text = "SmartXonnect 0x4A • ${telemetry.lastTvsDataIdHex?.let { "Last $it" } ?: "Synced"}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoTelemetryFontFamily,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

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
                        color = if (isCharging) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.est_range_label).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = displayedRangeText,
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = MonoTelemetryFontFamily,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("ev_range_km_text")
                    )
                    Text(
                        text = displayedRangeSource,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (telemetry.rangeSource == "Cluster DTE (0x13)") {
                            EvEmerald
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val progress = (telemetry.batteryPercent ?: 0) / 100f
            LinearProgressIndicator(
                progress = { progress },
                color = if (isCharging) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
            )

            // Dynamic Charging ETA row (when battery is rising while plugged in)
            if (telemetry.minutesTo80Percent != null || telemetry.minutesTo100Percent != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = "Charging ETA",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val etaParts = buildList {
                            telemetry.minutesTo80Percent?.let { add("To 80%: ${formatEtaMinutes(it)}") }
                            telemetry.minutesTo100Percent?.let { add("To 100%: ${formatEtaMinutes(it)}") }
                        }
                        Text(
                            text = "Charging ETA • ${etaParts.joinToString(" • ")}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoTelemetryFontFamily,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // Battery Pack Variant Range Calibration Chips (iQube 2.2 / 3.4 / ST 5.1 kWh)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pack Range:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        75 to "75 km",
                        100 to "100 km",
                        150 to "150 km"
                    ).forEach { (km, label) ->
                        val selected = configuredFullRangeKm == km
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clickable { onSelectFullRangeKm(km) }
                                .testTag("pack_range_${km}_chip")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatEtaMinutes(totalMinutes: Int): String {
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

@Composable
fun LivePetrolFuelCard(
    connectionState: BleConnectionState,
    vehicleProfile: DetectedVehicleProfile,
    telemetry: ScooterTelemetry,
    onConfigureFuelHex: () -> Unit
) {
    val isReserve = telemetry.isReserveFuel == true
    val tankLitres = vehicleProfile.tankCapacityLitres ?: 5.1f
    val estLitres = telemetry.fuelPercent?.let { (it / 100f) * tankLitres }

    val accentColor = when {
        isReserve -> CrimsonAlert
        telemetry.fuelPercent != null -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val badgeLabel = when {
        isReserve -> "RESERVE FUEL"
        telemetry.fuelPercent != null -> "FUEL LIVE"
        connectionState == BleConnectionState.CONNECTED -> "AWAITING FUEL BLE"
        else -> "CONNECT FOR FUEL"
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (isReserve) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isReserve) 1.5.dp else 1.dp,
            color = if (isReserve) CrimsonAlert else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_petrol_fuel_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalGasStation,
                            contentDescription = "Petrol level",
                            tint = accentColor
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.petrol_status_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Tank Capacity: ${"%.1f".format(tankLitres)} L • ${vehicleProfile.displayTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (isReserve) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Low fuel",
                            tint = CrimsonAlert,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Reserve Fuel Alert — Refuel your ${vehicleProfile.displayTitle} soon!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.SemiBold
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
                        text = stringResource(R.string.petrol_level_label).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = telemetry.fuelPercent?.let { "$it%" } ?: "--%",
                        style = MaterialTheme.typography.displayMedium,
                        fontFamily = MonoTelemetryFontFamily,
                        color = if (isReserve) CrimsonAlert else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = estLitres?.let { "~${"%.1f".format(it)} L / ${"%.1f".format(tankLitres)} L" }
                            ?: "Awaiting BLE fuel packet",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    val computedPetrolRange = telemetry.fuelRangeKm
                        ?: telemetry.estimatedRangeKm
                        ?: estLitres?.let { kotlin.math.round(it * 48f).toInt() }
                    val petrolRangeNote = when {
                        telemetry.fuelRangeKm != null -> "Cluster Fuel DTE"
                        telemetry.estimatedRangeKm != null -> telemetry.rangeSource ?: "Cluster DTE (0x13)"
                        estLitres != null -> "Est. (~48 km/L)"
                        else -> "Distance to Empty"
                    }
                    Text(
                        text = stringResource(R.string.petrol_range_label).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = computedPetrolRange?.let { "$it km" } ?: "-- km",
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = MonoTelemetryFontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = petrolRangeNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val progress = (telemetry.fuelPercent ?: 0) / 100f
            LinearProgressIndicator(
                progress = { progress },
                color = if (isReserve) CrimsonAlert else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Decodes live petrol % & km range from cluster BLE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable(onClick = onConfigureFuelHex)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Fuel BLE Hex",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Fuel Hex",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GenericBleDeviceDetailsCard(
    connectionState: BleConnectionState,
    connectedDeviceAddress: String?,
    vehicleProfile: DetectedVehicleProfile,
    telemetry: ScooterTelemetry,
    deviceInfo: ScooterDeviceInfo,
    discoveredServices: List<GattServiceInfo>,
    onInspectBleLab: () -> Unit,
    onSwitchToVehicleProfile: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("generic_ble_device_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            .background(MaterialTheme.colorScheme.tertiaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DevicesOther,
                            contentDescription = "Bluetooth device",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Verified Bluetooth Device Details",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Not a TVS vehicle — displaying all live BLE hardware data",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val rows = buildList {
                add("Device Name" to vehicleProfile.displayTitle)
                connectedDeviceAddress?.takeIf { it.isNotBlank() }?.let { add("MAC Address" to it) }
                add("Brand / Maker" to (deviceInfo.manufacturer ?: vehicleProfile.brand))
                deviceInfo.modelNumber?.let { add("Model Number" to it) }
                deviceInfo.firmwareVersion?.let { add("Firmware" to it) }
                deviceInfo.hardwareVersion?.let { add("Hardware" to it) }
                deviceInfo.serialNumber?.let { add("Serial" to it) }
                add("Battery (0x180F)" to (telemetry.batteryPercent?.let { "$it%" } ?: "Not advertised"))
                add("Signal RSSI" to (telemetry.rssiDbm?.let { "$it dBm" } ?: "--"))
                add("MTU / Services" to "${telemetry.negotiatedMtu} B • ${discoveredServices.size} GATT services")
                add("Link State" to connectionState.name)
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rows.forEach { (k, v) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = k,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = v,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoTelemetryFontFamily,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSwitchToVehicleProfile,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Is This a Vehicle?", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onInspectBleLab,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Inspect GATT (${deviceInfo.characteristicSnapshots.size})", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun VehicleCategoryPickerDialog(
    currentCategory: VehicleCategory,
    isManualOverride: Boolean,
    onSelectAuto: () -> Unit,
    onSelectCategory: (VehicleCategory) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Select Vehicle / Device Profile",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Xconnect auto-verifies your connected Bluetooth device. You can also choose your exact vehicle here:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    color = if (!isManualOverride) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectAuto()
                            onDismiss()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Auto-Detect via Bluetooth (Recommended)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (!isManualOverride) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                VehicleCategory.entries.forEach { cat ->
                    val selected = isManualOverride && cat == currentCategory
                    Surface(
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectCategory(cat)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cat.displayTitle,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = cat.powertrain.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
