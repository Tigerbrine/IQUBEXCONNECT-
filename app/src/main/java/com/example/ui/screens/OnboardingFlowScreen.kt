package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ElectricScooter
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BleConnectionState
import com.example.model.ScannedScooterDevice
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EvEmerald
import com.example.ui.theme.MonoTelemetryFontFamily
import com.example.viewmodel.PermissionStatusSnapshot
import kotlinx.coroutines.delay

enum class LaunchStep {
    SPLASH,
    THEME_CHOICE,
    PERMISSIONS,
    CONNECT_VEHICLE
}

@Composable
fun TigerbrineSplashScreen(
    onSplashComplete: () -> Unit
) {
    val logoScale = remember { Animatable(0.82f) }
    val contentAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        logoScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        )
    }

    LaunchedEffect(Unit) {
        contentAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
        )
        delay(1600L)
        onSplashComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0E2A3A),
                        Color(0xFF090D14),
                        Color(0xFF05070B)
                    )
                )
            )
            .clickable { onSplashComplete() }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("tigerbrine_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .alpha(contentAlpha.value)
        ) {
            Box(
                modifier = Modifier
                    .scale(logoScale.value)
                    .size(116.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(Color(0xFF101926)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_art_1796408172707),
                    contentDescription = "Xconnect Emblem",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(26.dp))

            Text(
                text = "XCONNECT",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 36.sp,
                letterSpacing = 6.sp,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .width(72.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(ElectricCyan, EvEmerald)
                        )
                    )
            )

            Spacer(modifier = Modifier.height(18.dp))

            Surface(
                color = Color.White.copy(alpha = 0.06f),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(99.dp)
            ) {
                Text(
                    text = stringResource(R.string.studio_credit).uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    letterSpacing = 2.4.sp,
                    color = ElectricCyan,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Universal Smart Vehicle & BLE Cluster Companion",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF94A3B8),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun OnboardingWizardScreen(
    currentStep: LaunchStep,
    darkThemeEnabled: Boolean,
    permissions: PermissionStatusSnapshot,
    connectionState: BleConnectionState,
    scannedDevices: List<ScannedScooterDevice>,
    bluetoothError: String?,
    onSelectTheme: (Boolean) -> Unit,
    onContinueFromTheme: () -> Unit,
    onRequestAllPermissions: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onContinueFromPermissions: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectDeviceAndFinish: (address: String, name: String) -> Unit,
    onFinishOnboarding: () -> Unit
) {
    val stepIndex = when (currentStep) {
        LaunchStep.THEME_CHOICE -> 1
        LaunchStep.PERMISSIONS -> 2
        LaunchStep.CONNECT_VEHICLE -> 3
        LaunchStep.SPLASH -> 0
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                // Top Brand & Progress Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Xconnect",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.studio_credit),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(99.dp)
                    ) {
                        Text(
                            text = "Step $stepIndex of 3",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 3-step segmented indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(3) { idx ->
                        val active = idx < stepIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                    label = "onboarding_step",
                    modifier = Modifier.weight(1f)
                ) { step ->
                    when (step) {
                        LaunchStep.THEME_CHOICE -> ThemeSelectionStep(
                            darkThemeEnabled = darkThemeEnabled,
                            onSelectTheme = onSelectTheme,
                            onContinue = onContinueFromTheme
                        )
                        LaunchStep.PERMISSIONS -> PermissionsSetupStep(
                            permissions = permissions,
                            onRequestAllPermissions = onRequestAllPermissions,
                            onOpenNotificationAccess = onOpenNotificationAccess,
                            onContinue = onContinueFromPermissions
                        )
                        LaunchStep.CONNECT_VEHICLE -> ConnectVehicleStep(
                            permissions = permissions,
                            connectionState = connectionState,
                            scannedDevices = scannedDevices,
                            bluetoothError = bluetoothError,
                            onStartScan = onStartScan,
                            onStopScan = onStopScan,
                            onConnectDevice = onConnectDeviceAndFinish,
                            onSkipToDashboard = onFinishOnboarding
                        )
                        LaunchStep.SPLASH -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSelectionStep(
    darkThemeEnabled: Boolean,
    onSelectTheme: (Boolean) -> Unit,
    onContinue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "Choose Your Cockpit Mode",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Select Light Mode for bright daylight visibility or Dark Mode for an OLED night cockpit. You can switch anytime.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ThemePreviewCard(
                    title = "Dark Mode",
                    subtitle = "OLED Night Cockpit",
                    icon = Icons.Rounded.DarkMode,
                    isSelected = darkThemeEnabled,
                    previewBg = Color(0xFF0A0F18),
                    previewCard = Color(0xFF151E2E),
                    previewAccent = ElectricCyan,
                    previewText = Color.White,
                    onClick = { onSelectTheme(true) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("onboarding_dark_mode_card")
                )
                ThemePreviewCard(
                    title = "Light Mode",
                    subtitle = "Crisp Daylight View",
                    icon = Icons.Rounded.LightMode,
                    isSelected = !darkThemeEnabled,
                    previewBg = Color(0xFFF3F6FA),
                    previewCard = Color.White,
                    previewAccent = Color(0xFF006780),
                    previewText = Color(0xFF0D141F),
                    onClick = { onSelectTheme(false) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("onboarding_light_mode_card")
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("onboarding_theme_continue"),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Continue", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
        }
    }
}

@Composable
private fun ThemePreviewCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isSelected: Boolean,
    previewBg: Color,
    previewCard: Color,
    previewAccent: Color,
    previewText: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (isSelected) 2.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Mini cockpit UI preview
            Surface(
                color = previewBg,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 36.dp, height = 8.dp)
                                .clip(CircleShape)
                                .background(previewAccent)
                        )
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = previewAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Surface(
                        color = previewCard,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "48",
                                fontFamily = MonoTelemetryFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = previewText,
                                fontSize = 20.sp
                            )
                            Box(
                                modifier = Modifier
                                    .size(width = 38.dp, height = 10.dp)
                                    .clip(CircleShape)
                                    .background(EvEmerald.copy(alpha = 0.85f))
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionsSetupStep(
    permissions: PermissionStatusSnapshot,
    onRequestAllPermissions: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onContinue: () -> Unit
) {
    val allRuntimeGranted = permissions.hasBlePermissions &&
        permissions.hasLocationPermission &&
        permissions.hasPhonePermissions

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "Allow Permissions Upfront",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Grant Bluetooth, GPS, Call, and Notification permissions once so Xconnect syncs your vehicle, speed, calls, and maps seamlessly.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(18.dp))

            PermissionChecklistRow(
                icon = Icons.Rounded.Bluetooth,
                title = "Bluetooth (BLE Scan & Connect)",
                subtitle = "Connect & verify TVS, petrol bikes, cars & BLE devices",
                granted = permissions.hasBlePermissions
            )
            Spacer(modifier = Modifier.height(10.dp))
            PermissionChecklistRow(
                icon = Icons.Rounded.MyLocation,
                title = "GPS Location",
                subtitle = "Live real-time speedometer (km/h) & peak speed",
                granted = permissions.hasLocationPermission
            )
            Spacer(modifier = Modifier.height(10.dp))
            PermissionChecklistRow(
                icon = Icons.Rounded.Call,
                title = "Phone & Call Controls",
                subtitle = "Caller ID on dashboard & joystick call reject",
                granted = permissions.hasPhonePermissions
            )
            Spacer(modifier = Modifier.height(10.dp))
            PermissionChecklistRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "Notification Relay Access",
                subtitle = "WhatsApp, SMS, Google Maps turns & media sync",
                granted = permissions.isNotificationAccessGranted,
                trailingActionLabel = if (!permissions.isNotificationAccessGranted) "Enable" else null,
                onTrailingAction = onOpenNotificationAccess
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onRequestAllPermissions,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("onboarding_grant_all_permissions"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (allRuntimeGranted) "Re-Check Permissions" else "Grant All Permissions",
                    style = MaterialTheme.typography.titleSmall
                )
            }

            FilledTonalButton(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("onboarding_permissions_continue"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(if (allRuntimeGranted) "Next: Connect Bluetooth" else "Continue to Bluetooth")
                Spacer(modifier = Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
            }
        }
    }
}

@Composable
private fun PermissionChecklistRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    trailingActionLabel: String? = null,
    onTrailingAction: (() -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (granted) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (granted) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (granted) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (granted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Granted",
                    tint = MaterialTheme.colorScheme.secondary
                )
            } else if (trailingActionLabel != null && onTrailingAction != null) {
                OutlinedButton(
                    onClick = onTrailingAction,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(trailingActionLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ConnectVehicleStep(
    permissions: PermissionStatusSnapshot,
    connectionState: BleConnectionState,
    scannedDevices: List<ScannedScooterDevice>,
    bluetoothError: String?,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectDevice: (address: String, name: String) -> Unit,
    onSkipToDashboard: () -> Unit
) {
    LaunchedEffect(permissions.hasBlePermissions, permissions.isBluetoothEnabled) {
        if (permissions.hasBlePermissions && permissions.isBluetoothEnabled) {
            onStartScan()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Connect Your Vehicle",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tap any TVS (iQube, Jupiter, NTorq, Apache), other bike/car, or Bluetooth device. Xconnect auto-verifies it and loads photo, color & full details.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (connectionState == BleConnectionState.SCANNING) {
                Spacer(modifier = Modifier.width(12.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.5.dp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (!permissions.isBluetoothEnabled) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Bluetooth is OFF. Turn on Bluetooth in Quick Settings to discover nearby vehicles and devices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (!bluetoothError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = bluetoothError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Button(
            onClick = {
                if (connectionState == BleConnectionState.SCANNING) onStopScan() else onStartScan()
            },
            enabled = permissions.hasBlePermissions && permissions.isBluetoothEnabled,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("onboarding_ble_scan_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(
                imageVector = if (connectionState == BleConnectionState.SCANNING) {
                    Icons.Rounded.BluetoothSearching
                } else {
                    Icons.Rounded.Refresh
                },
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                if (connectionState == BleConnectionState.SCANNING) "Stop Scanning" else "Scan Nearby Bluetooth"
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (scannedDevices.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BluetoothSearching,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (connectionState == BleConnectionState.SCANNING) {
                            "Searching for nearby vehicles & BLE devices…"
                        } else {
                            "Turn on your scooter/bike ignition or Bluetooth device and tap Scan."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(scannedDevices, key = { it.address }) { device ->
                    Surface(
                        color = if (device.isLikelyIqube) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            1.dp,
                            if (device.isLikelyIqube) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onConnectDevice(device.address, device.name) }
                            .testTag("onboarding_device_${device.address}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (device.isLikelyIqube) {
                                    Icons.Rounded.ElectricScooter
                                } else {
                                    Icons.Rounded.Bluetooth
                                },
                                contentDescription = null,
                                tint = if (device.isLikelyIqube) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = device.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (device.deviceBadge.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            color = if (device.isLikelyIqube) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = device.deviceBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (device.isLikelyIqube) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (device.isBonded) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "PAIRED",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = device.address,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = MonoTelemetryFontFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.SignalCellularAlt,
                                    contentDescription = "Signal",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${device.rssi}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = MonoTelemetryFontFamily
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(8.dp))

        TextButton(
            onClick = {
                onStopScan()
                onSkipToDashboard()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("onboarding_skip_to_dashboard")
        ) {
            Text("Continue to Xconnect Dashboard")
            Spacer(modifier = Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
        }
    }
}
