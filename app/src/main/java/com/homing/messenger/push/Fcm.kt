package com.homing.messenger.push

import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Reads the current FCM registration token. Safe to call only when FCM_ENABLED is true. */
object Fcm {
    suspend fun token(): String? = suspendCancellableCoroutine { continuation ->
        runCatching {
            FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                continuation.resume(task.takeIf { it.isSuccessful }?.result)
            }
        }.onFailure {
            continuation.resume(null)
        }
    }
}
