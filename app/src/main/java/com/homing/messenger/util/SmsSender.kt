package com.homing.messenger.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat

/**
 * Native SMS fallback. Uses the device's own SIM through Android's SmsManager,
 * so there is no SMS gateway cost. No paid SMS API is used anywhere.
 */
object SmsSender {

    /** True when Homing can try to send an SMS: permission is granted and the device has telephony. */
    fun canSend(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)

    /**
     * Sends [body] to [destination] through the SIM with [subscriptionId], or
     * the default SIM when it is null. Returns false when sending is not
     * possible so the caller can queue the message instead.
     */
    fun send(
        context: Context,
        destination: String,
        body: String,
        subscriptionId: Int? = null,
    ): Boolean {
        if (destination.isBlank() || body.isBlank() || !canSend(context)) return false

        return try {
            val smsManager = smsManagerFor(context, subscriptionId) ?: return false
            val parts = smsManager.divideMessage(body)
            if (parts.size <= 1) {
                smsManager.sendTextMessage(destination, null, body, null, null)
            } else {
                smsManager.sendMultipartTextMessage(destination, null, parts, null, null)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun smsManagerFor(context: Context, subscriptionId: Int?): SmsManager? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val base = context.getSystemService(SmsManager::class.java) ?: return null
            if (subscriptionId != null) base.createForSubscriptionId(subscriptionId) else base
        } else {
            @Suppress("DEPRECATION")
            if (subscriptionId != null) {
                SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
            } else {
                SmsManager.getDefault()
            }
        }
}
