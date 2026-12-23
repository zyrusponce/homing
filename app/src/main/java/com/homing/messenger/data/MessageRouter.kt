package com.homing.messenger.data

import android.content.Context
import com.homing.messenger.data.local.HomingDatabase
import com.homing.messenger.data.local.MessageEntity
import com.homing.messenger.data.local.MessageStatus
import com.homing.messenger.data.remote.ContactPresence
import com.homing.messenger.data.remote.SupabaseGateway
import com.homing.messenger.model.ChatMode
import com.homing.messenger.model.ChatRoute
import com.homing.messenger.util.SmsSender
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Homing Smart Router.
 *
 * Chooses how each outgoing message travels, writes every message to Room
 * first, and keeps unsent messages in the Offline Queue:
 *
 *  - Smart Auto: Homing Online when the recipient is registered and online.
 *    If the recipient is offline or not on Homing, send SMS when fallback is
 *    on and the SIM can send, else Queue.
 *  - Data Only: never SMS. Insert into Supabase when the recipient is
 *    registered (it waits in the server queue and wakes the device by FCM),
 *    else queue locally.
 *  - SMS Only: always SMS through the device SmsManager, else queue.
 *
 * Raw phone numbers are hashed with SHA-256 on the device. Only the hash is
 * sent to Supabase.
 */
class MessageRouter(
    private val context: Context,
    db: HomingDatabase,
    private val gateway: SupabaseGateway,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.homingDao()
    private val flushMutex = Mutex()

    /**
     * Routes and stores one outgoing message. The returned entity has the final
     * route and status (Homing Online / SMS / Queued).
     */
    suspend fun send(
        threadId: String,
        mode: ChatMode,
        rawPhone: String,
        content: String,
        internetAvailable: Boolean,
        fallbackToSms: Boolean,
        subscriptionId: Int? = null,
        recipientPhoneHash: String? = null,
    ): MessageEntity {
        val now = clock()
        // A thread keyed by the peer's phone hash can reply even without the
        // raw number (for example a message from a new Homing sender).
        val phoneHash = recipientPhoneHash ?: PhoneHash.of(rawPhone)
        val pending = MessageEntity(
            id = UUID.randomUUID().toString(),
            threadId = threadId,
            recipientPhoneHash = phoneHash,
            address = rawPhone.trim().ifBlank { null },
            body = content,
            fromMe = true,
            route = ChatRoute.QUEUED,
            mode = mode,
            status = MessageStatus.QUEUED,
            createdAt = now,
            updatedAt = now,
        )
        // Write first so the message survives a network drop or process death.
        dao.upsert(pending)

        val delivery = deliver(pending, phoneHash, internetAvailable, fallbackToSms, subscriptionId)
        val resolved = pending.copy(
            route = delivery.route,
            status = delivery.status,
            updatedAt = clock(),
        )
        dao.upsert(resolved)
        return resolved
    }

    /**
     * Retries queued messages. Call this when the network returns or the app
     * opens again; it is not a polling loop. Returns the number of messages
     * that left the queue.
     */
    suspend fun flushQueue(
        internetAvailable: Boolean,
        fallbackToSms: Boolean,
        subscriptionId: Int? = null,
    ): Int {
        if (!internetAvailable) return 0
        return flushMutex.withLock {
            var delivered = 0
            for (message in dao.queued()) {
                val phoneHash = message.recipientPhoneHash
                val presence = if (message.mode != ChatMode.SMS_ONLY && phoneHash != null && gateway.isConfigured) {
                    gateway.contactPresence(phoneHash) ?: ContactPresence(registered = false, online = false)
                } else {
                    ContactPresence(registered = false, online = false)
                }

                val canQueueOnline = message.mode == ChatMode.DATA_ONLY ||
                    (message.mode == ChatMode.SMART_AUTO && !fallbackToSms)
                val online = message.mode != ChatMode.SMS_ONLY &&
                    phoneHash != null &&
                    presence.registered &&
                    (presence.online || canQueueOnline)

                if (online &&
                    gateway.insertMessage(message.id, phoneHash, message.body, message.createdAt)
                ) {
                    dao.updateRouteAndStatus(
                        id = message.id,
                        route = if (presence.online) ChatRoute.HOMING_ONLINE else ChatRoute.QUEUED,
                        status = MessageStatus.SENT,
                        updatedAt = clock(),
                    )
                    delivered++
                    continue
                }

                val trySms = message.mode == ChatMode.SMS_ONLY ||
                    (message.mode == ChatMode.SMART_AUTO && fallbackToSms)
                val destination = message.address
                if (trySms && destination != null &&
                    SmsSender.send(context, destination, message.body, subscriptionId)
                ) {
                    dao.updateRouteAndStatus(
                        id = message.id,
                        route = ChatRoute.SMS,
                        status = MessageStatus.SENT,
                        updatedAt = clock(),
                    )
                    delivered++
                }
            }
            delivered
        }
    }

    /** Sends one queued message through the SIM ("Send as SMS" action). */
    suspend fun sendQueuedAsSms(messageId: String, subscriptionId: Int? = null): MessageEntity? {
        val message = dao.findById(messageId) ?: return null
        if (!message.fromMe || message.route != ChatRoute.QUEUED) return message
        val destination = message.address ?: return message
        if (!SmsSender.send(context, destination, message.body, subscriptionId)) return message

        val updated = message.copy(
            route = ChatRoute.SMS,
            status = MessageStatus.SENT,
            updatedAt = clock(),
        )
        dao.upsert(updated)
        return updated
    }

    // --- Delivery decisions --------------------------------------------------

    private suspend fun deliver(
        message: MessageEntity,
        phoneHash: String?,
        internetAvailable: Boolean,
        fallbackToSms: Boolean,
        subscriptionId: Int?,
    ): Delivery {
        if (message.mode == ChatMode.SMS_ONLY) {
            return deliverSms(message, subscriptionId)
        }

        // Data Only and Smart Auto without SMS fallback may wait in the server
        // queue when the recipient is registered but offline. FCM wakes the
        // recipient device, so no local polling is needed.
        val queueInSupabase = message.mode == ChatMode.DATA_ONLY || !fallbackToSms

        if (internetAvailable && gateway.isConfigured && phoneHash != null) {
            val presence = gateway.contactPresence(phoneHash)
            if (presence != null && presence.registered && (presence.online || queueInSupabase) &&
                gateway.insertMessage(message.id, phoneHash, message.body, message.createdAt)
            ) {
                val route = if (presence.online) ChatRoute.HOMING_ONLINE else ChatRoute.QUEUED
                return Delivery(route, MessageStatus.SENT)
            }
        }

        return when {
            message.mode == ChatMode.DATA_ONLY -> Delivery(ChatRoute.QUEUED, MessageStatus.QUEUED)
            fallbackToSms -> deliverSms(message, subscriptionId)
            else -> Delivery(ChatRoute.QUEUED, MessageStatus.QUEUED)
        }
    }

    private fun deliverSms(message: MessageEntity, subscriptionId: Int?): Delivery {
        val destination = message.address ?: return Delivery(ChatRoute.QUEUED, MessageStatus.QUEUED)
        return if (SmsSender.send(context, destination, message.body, subscriptionId)) {
            Delivery(ChatRoute.SMS, MessageStatus.SENT)
        } else {
            Delivery(ChatRoute.QUEUED, MessageStatus.QUEUED)
        }
    }

    private data class Delivery(val route: ChatRoute, val status: MessageStatus)
}
