package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BleConnectionState
import com.example.model.GattServiceInfo
import com.example.model.HexPacketLog
import com.example.model.PacketDirection
import com.example.model.ProtocolProfile
import com.example.model.ScooterDeviceInfo
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.MonoTelemetryFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProtocolLabScreen(
    connectionState: BleConnectionState,
    discoveredServices: List<GattServiceInfo>,
    deviceInfo: ScooterDeviceInfo,
    protocolProfile: ProtocolProfile,
    packetLogs: List<HexPacketLog>,
    onSyncAllNow: () -> Unit,
    onSaveProtocolProfile: (ProtocolProfile) -> Unit,
    onSendRawHex: (String) -> Unit,
    onClearLogs: () -> Unit
) {
    var draft by remember { mutableStateOf(protocolProfile) }
    var rawHexInput by remember { mutableStateOf("AA 31 05 52 69 64 65 72") }
    var savedBanner by remember { mutableStateOf(false) }

    LaunchedEffect(protocolProfile) {
        draft = protocolProfile
    }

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
            // Header Explanation
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.ble_lab_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Plug in hex headers & GATT UUIDs captured from Android HCI snoop logs (TVS Connect) for Wallpaper, Welcome Name/Photo, TPMS, and Cluster Speed.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 0. Auto-Collected Scooter Characteristics & Device Data
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Collected Scooter Data (${deviceInfo.characteristicSnapshots.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            OutlinedButton(
                                onClick = onSyncAllNow,
                                enabled = connectionState == BleConnectionState.CONNECTED,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Re-Sync", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (deviceInfo.characteristicSnapshots.isEmpty()) {
                            Text(
                                text = "Connect to your scooter — every readable characteristic (Model, Firmware, Battery, custom bytes) is automatically collected here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                deviceInfo.characteristicSnapshots.forEach { snap ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = snap.label,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = snap.shortUuid,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = MonoTelemetryFontFamily,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (snap.utf8Value.isNotBlank()) {
                                                Text(
                                                    text = "Text: ${snap.utf8Value}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                            Text(
                                                text = "Hex: ${snap.hexValue}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = MonoTelemetryFontFamily,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 1. Discovered GATT Services & One-Tap Characteristic Binding
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "GATT Services (${discoveredServices.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = connectionState.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (connectionState == BleConnectionState.CONNECTED) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        if (discoveredServices.isEmpty()) {
                            Text(
                                text = "Connect to your vehicle or BLE device from Cockpit tab to inspect all GATT services & bind write/notify characteristics with one tap.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                discoveredServices.forEach { service ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = service.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = service.uuid,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = MonoTelemetryFontFamily,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            service.characteristics.forEach { ch ->
                                                val flags = buildList {
                                                    if (ch.canRead) add("R")
                                                    if (ch.canWrite || ch.canWriteNoResponse) add("W")
                                                    if (ch.canNotify || ch.canIndicate) add("N")
                                                }.joinToString("/")
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "${ch.shortUuid} [$flags]",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontFamily = MonoTelemetryFontFamily
                                                        )
                                                    }
                                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        if (ch.canWrite || ch.canWriteNoResponse) {
                                                            OutlinedButton(
                                                                onClick = {
                                                                    val updated = draft.copy(commandWriteCharUuid = ch.uuid)
                                                                    draft = updated
                                                                    onSaveProtocolProfile(updated)
                                                                },
                                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                            ) {
                                                                Text("CMD", style = MaterialTheme.typography.labelSmall)
                                                            }
                                                            OutlinedButton(
                                                                onClick = {
                                                                    val updated = draft.copy(mediaTransferCharUuid = ch.uuid)
                                                                    draft = updated
                                                                    onSaveProtocolProfile(updated)
                                                                },
                                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                            ) {
                                                                Text("IMG", style = MaterialTheme.typography.labelSmall)
                                                            }
                                                        }
                                                        if (ch.canNotify || ch.canIndicate) {
                                                            OutlinedButton(
                                                                onClick = {
                                                                    val updated = draft.copy(telemetryNotifyCharUuid = ch.uuid)
                                                                    draft = updated
                                                                    onSaveProtocolProfile(updated)
                                                                },
                                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                            ) {
                                                                Text("RX", style = MaterialTheme.typography.labelSmall)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Captured TVS Connect Hex Headers & Telemetry Byte Decoder Config
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Captured Hex Packet Mapping",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        HexField(
                            label = "Wallpaper Header Hex",
                            value = draft.wallpaperHeaderHex,
                            onChange = { draft = draft.copy(wallpaperHeaderHex = it) }
                        )
                        HexField(
                            label = "Welcome Name Header Hex",
                            value = draft.welcomeNameHeaderHex,
                            onChange = { draft = draft.copy(welcomeNameHeaderHex = it) }
                        )
                        HexField(
                            label = "Welcome Photo Header Hex",
                            value = draft.welcomePhotoHeaderHex,
                            onChange = { draft = draft.copy(welcomePhotoHeaderHex = it) }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        HexField(
                            label = "TPMS Packet Header Hex",
                            value = draft.tpmsHeaderHex,
                            onChange = { draft = draft.copy(tpmsHeaderHex = it) }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HexField(
                                label = "Front Byte#",
                                value = draft.tpmsFrontByteOffset.toString(),
                                onChange = {
                                    it.toIntOrNull()?.let { v -> draft = draft.copy(tpmsFrontByteOffset = v) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            HexField(
                                label = "Rear Byte#",
                                value = draft.tpmsRearByteOffset.toString(),
                                onChange = {
                                    it.toIntOrNull()?.let { v -> draft = draft.copy(tpmsRearByteOffset = v) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            HexField(
                                label = "Scale ÷",
                                value = draft.tpmsScaleDivisor.toString(),
                                onChange = {
                                    it.toFloatOrNull()?.let { v -> draft = draft.copy(tpmsScaleDivisor = v) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HexField(
                                label = "Front Min PSI",
                                value = draft.frontMinPsi.toInt().toString(),
                                onChange = {
                                    it.toFloatOrNull()?.let { v -> draft = draft.copy(frontMinPsi = v) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            HexField(
                                label = "Rear Min PSI",
                                value = draft.rearMinPsi.toInt().toString(),
                                onChange = {
                                    it.toFloatOrNull()?.let { v -> draft = draft.copy(rearMinPsi = v) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HexField(
                                label = "Speed Header Hex",
                                value = draft.speedHeaderHex,
                                onChange = { draft = draft.copy(speedHeaderHex = it) },
                                modifier = Modifier.weight(1.4f)
                            )
                            HexField(
                                label = "Speed Byte#",
                                value = draft.speedByteOffset.toString(),
                                onChange = {
                                    it.toIntOrNull()?.let { v -> draft = draft.copy(speedByteOffset = v) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        HexField(
                            label = "Charging Status Header Hex (EV)",
                            value = draft.chargingHeaderHex,
                            onChange = { draft = draft.copy(chargingHeaderHex = it) }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        HexField(
                            label = "Petrol / Fuel Header Hex (Jupiter / Bikes)",
                            value = draft.fuelHeaderHex,
                            onChange = { draft = draft.copy(fuelHeaderHex = it) }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HexField(
                                label = "Fuel % Byte#",
                                value = draft.fuelPercentByteOffset.toString(),
                                onChange = {
                                    it.toIntOrNull()?.let { v -> draft = draft.copy(fuelPercentByteOffset = v) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            HexField(
                                label = "Range Byte#",
                                value = draft.fuelRangeByteOffset.toString(),
                                onChange = {
                                    it.toIntOrNull()?.let { v -> draft = draft.copy(fuelRangeByteOffset = v) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            HexField(
                                label = "Reserve Byte#",
                                value = draft.fuelReserveFlagOffset.toString(),
                                onChange = {
                                    it.toIntOrNull()?.let { v -> draft = draft.copy(fuelReserveFlagOffset = v) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        HexField(
                            label = "Joystick Call Reject Hex",
                            value = draft.joystickRejectHex,
                            onChange = { draft = draft.copy(joystickRejectHex = it) }
                        )

                        Button(
                            onClick = {
                                onSaveProtocolProfile(draft)
                                savedBanner = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_protocol_profile_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Protocol Mapping")
                        }

                        if (savedBanner) {
                            Text(
                                text = "Protocol mapping saved & applied to BLE engine.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            // 3. Manual Raw Hex Packet Sender & Live TX/RX Console
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Live Raw Hex Console",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            OutlinedButton(
                                onClick = onClearLogs,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("clear_hex_logs_button")
                            ) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Clear")
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = rawHexInput,
                                onValueChange = { rawHexInput = it },
                                label = { Text("Raw Hex TX") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("raw_hex_input")
                            )
                            FilledTonalButton(
                                onClick = { onSendRawHex(rawHexInput) },
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("send_raw_hex_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send Hex")
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (packetLogs.isEmpty()) {
                                Text(
                                    text = "No BLE packets logged yet. Connect to your scooter or trigger a sync command to inspect raw frames.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            } else {
                                val timeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    packetLogs.take(25).forEach { entry ->
                                        val dirColor = when (entry.direction) {
                                            PacketDirection.TX -> MaterialTheme.colorScheme.primary
                                            PacketDirection.RX -> MaterialTheme.colorScheme.secondary
                                            PacketDirection.INFO -> AmberWarning
                                        }
                                        Column {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "[${entry.direction.name}] ${entry.characteristicLabel} • ${entry.note}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = dirColor,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = timeFmt.format(Date(entry.timestampMs)),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = MonoTelemetryFontFamily,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (entry.hexPayload.isNotBlank()) {
                                                Text(
                                                    text = entry.hexPayload,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = MonoTelemetryFontFamily,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun HexField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        textStyle = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoTelemetryFontFamily),
        modifier = modifier
    )
}
