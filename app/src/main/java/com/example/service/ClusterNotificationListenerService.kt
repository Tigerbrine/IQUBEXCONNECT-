package com.example.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.ble.ScooterBleManager
import com.example.model.CallStatus
import com.example.model.ClusterAlertItem
import com.example.model.NavigationState
import com.example.model.TurnManeuver
import com.example.relay.ClusterRelayHub
import com.example.relay.MediaRelayController

/**
 * Real Android NotificationListenerService that bridges:
 * 1. Incoming Call / Missed Call caller name & number alerts + inline quick-reply actions
 * 2. Turn-by-Turn Navigation cues from Google Maps and OsmAnd
 * 3. WhatsApp, SMS, Telegram, and user-selected app notifications
 * 4. Active Media Session track refresh triggers
 */
class ClusterNotificationListenerService : NotificationListenerService() {

    companion object {
        private val NAV_PACKAGES = setOf(
            "com.google.android.apps.maps",
            "net.osmand",
            "net.osmand.plus"
        )
        private val DIALER_KEYWORDS = listOf("dialer", "telecom", "incallui", "phone", "call")
    }

    private lateinit var bleManager: ScooterBleManager
    private lateinit var mediaController: MediaRelayController

    override fun onCreate() {
        super.onCreate()
        bleManager = ScooterBleManager.getInstance(applicationContext)
        mediaController = MediaRelayController(applicationContext, bleManager)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        ClusterRelayHub.setNotificationListenerBound(true)
        mediaController.refreshActiveSession()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        ClusterRelayHub.setNotificationListenerBound(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()

        // Capture any RemoteInput inline quick-reply action if offered by the notification
        notification.actions?.forEach { action ->
            val remoteInput = action.remoteInputs?.firstOrNull()
            if (remoteInput != null && action.actionIntent != null) {
                ClusterRelayHub.registerInlineReplyAction(action.actionIntent, remoteInput)
            }
        }

        // 1. Refresh media session if media style notification arrived
        if (notification.category == Notification.CATEGORY_TRANSPORT ||
            extras.containsKey(Notification.EXTRA_MEDIA_SESSION)
        ) {
            mediaController.refreshActiveSession()
            return
        }

        // 2. Turn-by-Turn Navigation (Google Maps / OsmAnd)
        if (pkg in NAV_PACKAGES && (title.isNotBlank() || text.isNotBlank())) {
            val navState = parseNavigationNotification(pkg, title, text, subText)
            if (navState != null) {
                ClusterRelayHub.updateNavigation(navState)
                bleManager.sendNavigationUpdate(navState)
                return
            }
        }

        // 3. Incoming / Ongoing / Missed Call notifications
        val isCallCategory = notification.category == Notification.CATEGORY_CALL ||
            notification.category == Notification.CATEGORY_MISSED_CALL ||
            DIALER_KEYWORDS.any { pkg.contains(it, ignoreCase = true) }

        if (isCallCategory && (title.isNotBlank() || text.isNotBlank())) {
            handleCallNotification(notification.category, title, text)
            return
        }

        // 4. WhatsApp, SMS & User-Selected App Notifications
        if (pkg in ClusterRelayHub.enabledPackages && (title.isNotBlank() || text.isNotBlank())) {
            val appName = friendlyAppName(pkg)
            val sentOverBle = bleManager.sendAppNotification(appName, title, text)
            ClusterRelayHub.addAlertItem(
                ClusterAlertItem(
                    id = "${sbn.key}_${sbn.postTime}",
                    appName = appName,
                    packageName = pkg,
                    title = title.ifBlank { appName },
                    text = text,
                    timestampMs = sbn.postTime,
                    sentToCluster = sentOverBle
                )
            )
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        if (pkg in NAV_PACKAGES) {
            val cleared = NavigationState(isActive = false)
            ClusterRelayHub.updateNavigation(cleared)
            bleManager.sendNavigationUpdate(cleared)
        }
    }

    private fun handleCallNotification(category: String?, title: String, text: String) {
        val combined = "$title $text"
        val isMissed = category == Notification.CATEGORY_MISSED_CALL ||
            combined.contains("missed call", ignoreCase = true)
        val isIncoming = combined.contains("incoming", ignoreCase = true) ||
            combined.contains("ringing", ignoreCase = true)
        val isOngoing = combined.contains("ongoing", ignoreCase = true) ||
            combined.contains("active", ignoreCase = true)

        val status = when {
            isMissed -> CallStatus.MISSED
            isIncoming -> CallStatus.RINGING
            isOngoing -> CallStatus.ACTIVE
            else -> ClusterRelayHub.callState.value.status.takeIf { it != CallStatus.IDLE }
                ?: CallStatus.RINGING
        }

        // Extract probable phone number if present in title or text
        val numberRegex = Regex("[+]?[0-9][0-9\\s-]{6,15}")
        val extractedNumber = numberRegex.find(text)?.value?.trim()
            ?: numberRegex.find(title)?.value?.trim()
        val callerName = when {
            title.contains("missed call", ignoreCase = true) && text.isNotBlank() -> text
            title.isNotBlank() -> title
            else -> extractedNumber ?: "Incoming Call"
        }

        ClusterRelayHub.updateCallState(
            status = status,
            callerName = callerName,
            callerNumber = extractedNumber
        )
        bleManager.sendCallAlert(status, callerName, extractedNumber)
    }

    private fun parseNavigationNotification(
        pkg: String,
        title: String,
        text: String,
        subText: String
    ): NavigationState? {
        val combined = "$title $text"
        val distanceRegex = Regex("(\\d+(?:[.,]\\d+)?\\s?(?:m|km|ft|mi))", RegexOption.IGNORE_CASE)
        val distance = distanceRegex.find(title)?.value
            ?: distanceRegex.find(text)?.value
            ?: ""

        // Ignore generic non-turn Maps notifications (like "Saved places" or "Explore")
        val hasDirectionCue = distance.isNotBlank() ||
            listOf("left", "right", "straight", "head", "u-turn", "roundabout", "exit", "arrive", "min", "eta")
                .any { combined.contains(it, ignoreCase = true) }
        if (!hasDirectionCue) return null

        val maneuver = when {
            combined.contains("u-turn", ignoreCase = true) ||
                combined.contains("u turn", ignoreCase = true) -> TurnManeuver.U_TURN
            combined.contains("roundabout", ignoreCase = true) -> TurnManeuver.ROUNDABOUT
            combined.contains("sharp left", ignoreCase = true) -> TurnManeuver.SHARP_LEFT
            combined.contains("slight left", ignoreCase = true) ||
                combined.contains("keep left", ignoreCase = true) -> TurnManeuver.SLIGHT_LEFT
            combined.contains("left", ignoreCase = true) -> TurnManeuver.LEFT
            combined.contains("sharp right", ignoreCase = true) -> TurnManeuver.SHARP_RIGHT
            combined.contains("slight right", ignoreCase = true) ||
                combined.contains("keep right", ignoreCase = true) -> TurnManeuver.SLIGHT_RIGHT
            combined.contains("right", ignoreCase = true) -> TurnManeuver.RIGHT
            combined.contains("arrive", ignoreCase = true) ||
                combined.contains("destination", ignoreCase = true) -> TurnManeuver.DESTINATION
            else -> TurnManeuver.STRAIGHT
        }

        val source = if (pkg.contains("osmand")) "OsmAnd" else "Google Maps"
        val instruction = text.ifBlank { title }
        return NavigationState(
            isActive = true,
            maneuver = maneuver,
            distanceText = distance.ifBlank { "Now" },
            instruction = instruction,
            etaText = subText,
            sourceApp = source
        )
    }

    private fun friendlyAppName(pkg: String): String = when (pkg) {
        "com.whatsapp" -> "WhatsApp"
        "com.whatsapp.w4b" -> "WhatsApp Business"
        "com.google.android.apps.messaging", "com.samsung.android.messaging" -> "SMS"
        "org.telegram.messenger" -> "Telegram"
        "com.google.android.dialer" -> "Phone"
        "com.instagram.android" -> "Instagram"
        "com.google.android.gm" -> "Gmail"
        else -> pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
    }
}
