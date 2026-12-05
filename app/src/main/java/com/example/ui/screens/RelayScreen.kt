package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CallMissed
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RoundaboutLeft
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CallStatus
import com.example.model.CallSyncState
import com.example.model.ClusterAlertItem
import com.example.model.MediaPlaybackState
import com.example.model.NavigationState
import com.example.model.RelayAppCatalog
import com.example.model.TurnManeuver
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EvEmerald
import com.example.ui.theme.MonoTelemetryFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RelayScreen(
    isNotificationAccessGranted: Boolean,
    hasPhonePermissions: Boolean,
    callState: CallSyncState,
    quickReplyMessage: String,
    autoQuickReply: Boolean,
    navigationState: NavigationState,
    mediaState: MediaPlaybackState,
    enabledPackages: Set<String>,
    recentAlerts: List<ClusterAlertItem>,
    onOpenNotificationAccessSettings: () -> Unit,
    onRequestPhonePermissions: () -> Unit,
    onSaveQuickReply: (String, Boolean) -> Unit,
    onTriggerCallReject: () -> Unit,
    onOpenSmsComposer: () -> Unit,
    onLaunchGoogleMaps: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onRefreshMedia: () -> Unit,
    onToggleAppPackage: (String, Boolean) -> Unit,
    onClearAlerts: () -> Unit
) {
    var draftQuickReply by remember { mutableStateOf(quickReplyMessage) }
    LaunchedEffect(quickReplyMessage) {
        if (draftQuickReply.isBlank()) draftQuickReply = quickReplyMessage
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
            // 1. System Bridge & Permissions Readiness Card
            item {
                BridgeAccessCard(
                    isNotificationAccessGranted = isNotificationAccessGranted,
                    hasPhonePermissions = hasPhonePermissions,
                    onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                    onRequestPhonePermissions = onRequestPhonePermissions
                )
            }

            // 2. Call Alert, Status Sync, Missed Call & Joystick Reject / Quick Reply
            item {
                CallRelayCard(
                    callState = callState,
                    draftQuickReply = draftQuickReply,
                    onDraftChange = { draftQuickReply = it },
                    autoQuickReply = autoQuickReply,
                    onToggleAutoQuickReply = { onSaveQuickReply(draftQuickReply, it) },
                    onSaveMessage = { onSaveQuickReply(draftQuickReply, autoQuickReply) },
                    onTriggerCallReject = onTriggerCallReject,
                    onOpenSmsComposer = onOpenSmsComposer
                )
            }

            // 3. Turn-by-Turn Navigation Relay (Google Maps / OsmAnd)
            item {
                NavigationRelayCard(
                    navigationState = navigationState,
                    onLaunchGoogleMaps = onLaunchGoogleMaps
                )
            }

            // 4. Music / Media Info & Controls
            item {
                MediaRelayCard(
                    mediaState = mediaState,
                    onPrev = onMediaPrev,
                    onPlayPause = onMediaPlayPause,
                    onNext = onMediaNext,
                    onRefresh = onRefreshMedia
                )
            }

            // 5. WhatsApp, SMS & Selected Apps Alerts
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
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.relay_notifications_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            if (recentAlerts.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = onClearAlerts,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text("Clear", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Select apps to forward live alerts to your iQube cluster:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RelayAppCatalog.defaultApps.forEach { app ->
                                val selected = app.packageName in enabledPackages
                                FilterChip(
                                    selected = selected,
                                    onClick = { onToggleAppPackage(app.packageName, !selected) },
                                    label = { Text(app.displayName) },
                                    modifier = Modifier.testTag("relay_app_chip_${app.packageName}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "LIVE RELAY FEED",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        if (recentAlerts.isEmpty()) {
                            Text(
                                text = if (isNotificationAccessGranted) {
                                    "Listening for incoming WhatsApp, SMS & selected app alerts…"
                                } else {
                                    "Enable Notification Access above to start relaying alerts to your scooter."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                recentAlerts.take(8).forEach { alert ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "${alert.appName} • ${alert.title}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = if (alert.sentToCluster) "SENT" else "QUEUED",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (alert.sentToCluster) EvEmerald else AmberWarning
                                                )
                                            }
                                            if (alert.text.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = alert.text,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = timeFmt.format(Date(alert.timestampMs)),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = MonoTelemetryFontFamily,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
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
private fun BridgeAccessCard(
    isNotificationAccessGranted: Boolean,
    hasPhonePermissions: Boolean,
    onOpenNotificationAccessSettings: () -> Unit,
    onRequestPhonePermissions: () -> Unit
) {
    val allReady = isNotificationAccessGranted && hasPhonePermissions
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (allReady) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
        },
        border = BorderStroke(
            1.dp,
            if (allReady) EvEmerald.copy(alpha = 0.5f) else AmberWarning.copy(alpha = 0.6f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (allReady) Icons.Rounded.CheckCircle else Icons.Rounded.Security,
                    contentDescription = null,
                    tint = if (allReady) EvEmerald else AmberWarning
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (allReady) "Cluster Relay Bridge Active" else "Complete Relay Setup",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = if (allReady) {
                            "Calls, WhatsApp/SMS, Google Maps & Media are live"
                        } else {
                            "Enable Notification Access & Phone State for real-time cluster sync"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!allReady) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!isNotificationAccessGranted) {
                        Button(
                            onClick = onOpenNotificationAccessSettings,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("enable_notification_access_button")
                        ) {
                            Text("Notification Access", maxLines = 1)
                        }
                    }
                    if (!hasPhonePermissions) {
                        FilledTonalButton(
                            onClick = onRequestPhonePermissions,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("grant_phone_perm_button")
                        ) {
                            Text("Phone / Reject", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallRelayCard(
    callState: CallSyncState,
    draftQuickReply: String,
    onDraftChange: (String) -> Unit,
    autoQuickReply: Boolean,
    onToggleAutoQuickReply: (Boolean) -> Unit,
    onSaveMessage: () -> Unit,
    onTriggerCallReject: () -> Unit,
    onOpenSmsComposer: () -> Unit
) {
    val badgeColor = when (callState.status) {
        CallStatus.RINGING -> AmberWarning
        CallStatus.ACTIVE -> EvEmerald
        CallStatus.MISSED -> CrimsonAlert
        CallStatus.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("call_relay_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (callState.status == CallStatus.MISSED) {
                            Icons.Rounded.CallMissed
                        } else {
                            Icons.Rounded.Call
                        },
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.relay_call_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeColor.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = callState.status.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Live Cluster Call Status Box
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = callState.callerName ?: "No active or missed call",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = callState.callerNumber
                            ?: "Incoming caller name, number & missed call alerts sync automatically",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!callState.lastJoystickAction.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Last joystick action: ${callState.lastJoystickAction}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto Quick-Reply on Joystick Reject",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Uses notification inline reply when supported",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoQuickReply,
                    onCheckedChange = onToggleAutoQuickReply,
                    modifier = Modifier.testTag("auto_quick_reply_switch")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = draftQuickReply,
                onValueChange = { onDraftChange(it.take(140)) },
                label = { Text("Quick Reply Message") },
                singleLine = false,
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_reply_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onSaveMessage,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("save_quick_reply_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Reply")
                }

                Button(
                    onClick = onTriggerCallReject,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonAlert,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("reject_call_button")
                ) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reject Call")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenSmsComposer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("open_sms_composer_button")
            ) {
                Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Send Quick Reply via SMS App")
            }
        }
    }
}

@Composable
private fun NavigationRelayCard(
    navigationState: NavigationState,
    onLaunchGoogleMaps: () -> Unit
) {
    val maneuverIcon = when (navigationState.maneuver) {
        TurnManeuver.LEFT, TurnManeuver.SLIGHT_LEFT, TurnManeuver.SHARP_LEFT -> Icons.Rounded.TurnLeft
        TurnManeuver.RIGHT, TurnManeuver.SLIGHT_RIGHT, TurnManeuver.SHARP_RIGHT -> Icons.Rounded.TurnRight
        TurnManeuver.U_TURN -> Icons.Rounded.UTurnLeft
        TurnManeuver.ROUNDABOUT -> Icons.Rounded.RoundaboutLeft
        TurnManeuver.DESTINATION -> Icons.Rounded.Flag
        TurnManeuver.STRAIGHT -> Icons.Rounded.ArrowUpward
        TurnManeuver.NONE -> Icons.Rounded.Map
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (navigationState.isActive) ElectricCyan.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("navigation_relay_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Map,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.relay_nav_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                FilledTonalButton(
                    onClick = onLaunchGoogleMaps,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("launch_maps_button")
                ) {
                    Text("Open Maps", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // TFT Turn-by-Turn Preview Box
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (navigationState.isActive) {
                                    ElectricCyan.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = maneuverIcon,
                            contentDescription = navigationState.maneuver.label,
                            tint = if (navigationState.isActive) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (navigationState.isActive) {
                                navigationState.distanceText
                            } else {
                                "No Active Route"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = MonoTelemetryFontFamily,
                            color = if (navigationState.isActive) ElectricCyan else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (navigationState.isActive) {
                                navigationState.instruction
                            } else {
                                "Start Google Maps or OsmAnd navigation — live arrows & distance push to cluster automatically"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (navigationState.isActive && navigationState.etaText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${navigationState.sourceApp} • ${navigationState.etaText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EvEmerald
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaRelayCard(
    mediaState: MediaPlaybackState,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onRefresh: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("media_relay_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = EvEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.relay_media_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                FilledTonalIconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("media_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh active media session"
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (mediaState.hasActiveSession) mediaState.title else "No Active Media Session",
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (mediaState.hasActiveSession) {
                    listOf(mediaState.artist, mediaState.sourceApp)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                } else {
                    "Play Spotify, YouTube Music, or any player to sync song info to your cluster"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = onPrev,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("media_prev_button")
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track")
                }

                FilledIconButton(
                    onClick = onPlayPause,
                    modifier = Modifier
                        .size(58.dp)
                        .testTag("media_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (mediaState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (mediaState.isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(28.dp)
                    )
                }

                FilledTonalIconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("media_next_button")
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next track")
                }
            }
        }
    }
}
