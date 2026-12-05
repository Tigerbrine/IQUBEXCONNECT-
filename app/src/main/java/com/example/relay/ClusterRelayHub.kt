package com.example.relay

import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.example.model.CallStatus
import com.example.model.CallSyncState
import com.example.model.ClusterAlertItem
import com.example.model.GpsSpeedState
import com.example.model.MediaPlaybackState
import com.example.model.NavigationState
import com.example.model.RelayAppCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-process reactive bridge connecting NotificationListenerService, TelephonyManager,
 * MediaSessionManager, and GPS Location updates with ScooterBleManager and Compose UI.
 */
object ClusterRelayHub {

    private const val MAX_ALERT_HISTORY = 25

    private val _callState = MutableStateFlow(CallSyncState())
    val callState: StateFlow<CallSyncState> = _callState.asStateFlow()

    private val _recentAlerts = MutableStateFlow<List<ClusterAlertItem>>(emptyList())
    val recentAlerts: StateFlow<List<ClusterAlertItem>> = _recentAlerts.asStateFlow()

    private val _navigationState = MutableStateFlow(NavigationState())
    val navigationState: StateFlow<NavigationState> = _navigationState.asStateFlow()

    private val _mediaState = MutableStateFlow(MediaPlaybackState())
    val mediaState: StateFlow<MediaPlaybackState> = _mediaState.asStateFlow()

    private val _gpsSpeedState = MutableStateFlow(GpsSpeedState())
    val gpsSpeedState: StateFlow<GpsSpeedState> = _gpsSpeedState.asStateFlow()

    private val _isNotificationListenerBound = MutableStateFlow(false)
    val isNotificationListenerBound: StateFlow<Boolean> = _isNotificationListenerBound.asStateFlow()

    @Volatile
    var enabledPackages: Set<String> = RelayAppCatalog.defaultEnabledPackages

    @Volatile
    var quickReplyMessage: String = "Riding my iQube right now, will call you back shortly."

    @Volatile
    var autoQuickReplyEnabled: Boolean = true

    private data class InlineReplyHandle(
        val pendingIntent: PendingIntent,
        val remoteInput: RemoteInput
    )

    @Volatile
    private var latestInlineReply: InlineReplyHandle? = null

    fun setNotificationListenerBound(bound: Boolean) {
        _isNotificationListenerBound.value = bound
    }

    fun updateCallState(
        status: CallStatus,
        callerName: String? = null,
        callerNumber: String? = null,
        joystickAction: String? = null
    ) {
        _callState.update { current ->
            CallSyncState(
                status = status,
                callerName = callerName ?: if (status == CallStatus.IDLE) current.callerName else current.callerName,
                callerNumber = callerNumber ?: if (status == CallStatus.IDLE) current.callerNumber else current.callerNumber,
                lastUpdatedMs = System.currentTimeMillis(),
                lastJoystickAction = joystickAction ?: current.lastJoystickAction,
                hasInlineReplyAction = latestInlineReply != null
            )
        }
    }

    fun registerInlineReplyAction(pendingIntent: PendingIntent, remoteInput: RemoteInput) {
        latestInlineReply = InlineReplyHandle(pendingIntent, remoteInput)
        _callState.update { it.copy(hasInlineReplyAction = true) }
    }

    fun sendInlineQuickReply(context: Context, replyText: String = quickReplyMessage): Boolean {
        val handle = latestInlineReply ?: return false
        return runCatching {
            val fillIn = Intent()
            val bundle = Bundle().apply {
                putCharSequence(handle.remoteInput.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(arrayOf(handle.remoteInput), fillIn, bundle)
            handle.pendingIntent.send(context, 0, fillIn)
            true
        }.getOrDefault(false)
    }

    fun addAlertItem(item: ClusterAlertItem) {
        _recentAlerts.update { current ->
            (listOf(item) + current).take(MAX_ALERT_HISTORY)
        }
    }

    fun clearAlerts() {
        _recentAlerts.value = emptyList()
    }

    fun updateNavigation(state: NavigationState) {
        _navigationState.value = state
    }

    fun updateMedia(state: MediaPlaybackState) {
        _mediaState.value = state
    }

    fun updateGpsSpeed(state: GpsSpeedState) {
        _gpsSpeedState.value = state
    }

    fun resetPeakSpeed() {
        _gpsSpeedState.update { it.copy(peakSpeedKmh = it.speedKmh) }
    }
}
