package com.example.relay

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.example.ble.ScooterBleManager
import com.example.model.CallStatus

/**
 * Monitors real Android telephony call state transitions (Ringing, Active, Disconnected, Missed)
 * and executes cluster joystick call-reject + quick-reply actions.
 */
class CallStateMonitor(
    private val context: Context,
    private val bleManager: ScooterBleManager
) {

    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    private val telecomManager =
        context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager

    private var previousRawState: Int = TelephonyManager.CALL_STATE_IDLE
    private var isRegistered = false
    private var telephonyCallback: Any? = null

    @Suppress("DEPRECATION")
    private var legacyListener: PhoneStateListener? = null

    fun hasReadPhoneStatePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED

    fun hasAnswerCallsPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    @SuppressLint("MissingPermission")
    fun start() {
        if (isRegistered || !hasReadPhoneStatePermission()) return
        val tm = telephonyManager ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val cb = createApi31Callback()
            telephonyCallback = cb
            runCatching {
                tm.registerTelephonyCallback(context.mainExecutor, cb)
                isRegistered = true
            }
        } else {
            @Suppress("DEPRECATION")
            val listener = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    handleCallStateChanged(state, phoneNumber)
                }
            }
            legacyListener = listener
            @Suppress("DEPRECATION")
            runCatching {
                tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
                isRegistered = true
            }
        }
    }

    fun stop() {
        if (!isRegistered) return
        val tm = telephonyManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (telephonyCallback as? TelephonyCallback)?.let {
                runCatching { tm.unregisterTelephonyCallback(it) }
            }
            telephonyCallback = null
        } else {
            @Suppress("DEPRECATION")
            legacyListener?.let {
                runCatching { tm.listen(it, PhoneStateListener.LISTEN_NONE) }
            }
            legacyListener = null
        }
        isRegistered = false
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun createApi31Callback(): TelephonyCallback {
        return object : TelephonyCallback(), TelephonyCallback.CallStateListener {
            override fun onCallStateChanged(state: Int) {
                handleCallStateChanged(state, null)
            }
        }
    }

    private fun handleCallStateChanged(newState: Int, number: String?) {
        val currentCall = ClusterRelayHub.callState.value
        val callerName = currentCall.callerName
        val callerNumber = number?.takeIf { it.isNotBlank() } ?: currentCall.callerNumber

        val mappedStatus = when (newState) {
            TelephonyManager.CALL_STATE_RINGING -> CallStatus.RINGING
            TelephonyManager.CALL_STATE_OFFHOOK -> CallStatus.ACTIVE
            TelephonyManager.CALL_STATE_IDLE -> {
                if (previousRawState == TelephonyManager.CALL_STATE_RINGING) {
                    CallStatus.MISSED
                } else {
                    CallStatus.IDLE
                }
            }
            else -> CallStatus.IDLE
        }

        previousRawState = newState
        ClusterRelayHub.updateCallState(
            status = mappedStatus,
            callerName = callerName,
            callerNumber = callerNumber
        )
        bleManager.sendCallAlert(mappedStatus, callerName, callerNumber)
    }

    /**
     * Rejects an active ringing call triggered by the scooter cluster joystick button,
     * and optionally dispatches an inline quick-reply if available.
     */
    @SuppressLint("MissingPermission")
    fun rejectCallFromCluster(): String {
        var resultNote = "Joystick Reject"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && hasAnswerCallsPermission()) {
            @Suppress("DEPRECATION")
            val ended = runCatching { telecomManager?.endCall() == true }.getOrDefault(false)
            resultNote = if (ended) "Call rejected from cluster" else "No ringing call to reject"
        } else {
            resultNote = "Grant Answer Calls permission to reject calls"
        }

        if (ClusterRelayHub.autoQuickReplyEnabled) {
            val inlineSent = ClusterRelayHub.sendInlineQuickReply(context)
            if (inlineSent) {
                resultNote += " + Quick Reply sent"
            }
        }

        val current = ClusterRelayHub.callState.value
        ClusterRelayHub.updateCallState(
            status = CallStatus.IDLE,
            callerName = current.callerName,
            callerNumber = current.callerNumber,
            joystickAction = resultNote
        )
        bleManager.sendCallAlert(CallStatus.IDLE, current.callerName, current.callerNumber)
        return resultNote
    }

    /** Opens SMS compose with the configured Quick Reply template for a specific number. */
    fun openQuickReplySmsComposer(number: String?, message: String) {
        val target = number?.takeIf { it.isNotBlank() } ?: ""
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:$target")
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
