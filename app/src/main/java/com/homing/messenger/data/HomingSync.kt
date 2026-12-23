package com.homing.messenger.data

import android.content.Context
import com.homing.messenger.BuildConfig
import com.homing.messenger.data.local.HomingDatabase
import com.homing.messenger.data.local.MessageEntity
import com.homing.messenger.data.local.MessageStatus
import com.homing.messenger.data.remote.RealtimeEvent
import com.homing.messenger.data.remote.SupabaseGateway
import com.homing.messenger.data.remote.SupabaseRealtime
import com.homing.messenger.data.remote.SyncMessage
import com.homing.messenger.model.ChatMode
import com.homing.messenger.model.ChatRoute
import com.homing.messenger.push.Fcm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Client sync layer for Homing: Supabase session and device row, Realtime
 * messages, Room cache, and the Smart Router in one place.
 *
 * Typical use from the app:
 *   val sync = HomingSync.create(context) ?: return   // null when preview build
 *   sync.start("+639175550142")                        // after onboarding
 *   sync.send(threadId, mode, phone, text, internet, fallback)
 *   sync.flushQueue(internet, fallback)                // when network returns
 */
class HomingSync(
    context: Context,
    val gateway: SupabaseGateway,
) {
    private val appContext = context.applicationContext
    private val db = HomingDatabase.get(appContext)
    private val dao = db.homingDao()
    private val pushPrefs = appContext.getSharedPreferences("homing_push", Context.MODE_PRIVATE)

    /** Outgoing and incoming messages, ready for a local-first thread list. */
    val messages: Flow<List<MessageEntity>> = dao.observeAll()

    /** Smart Router for sending, "Send as SMS", and Offline Queue flush. */
    val router = MessageRouter(appContext, db, gateway)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var realtime: SupabaseRealtime? = null
    private var myUserId: String? = null

    /**
     * Signs in, registers this device's phone hash, pulls message history into
     * Room, and opens the Realtime channel. [e164Phone] must be E.164
     * (+639XXXXXXXXX). Returns true when the device row is ready.
     */
    suspend fun start(e164Phone: String, fcmToken: String? = null): Boolean {
        if (!gateway.isConfigured) return false
        val phoneHash = PhoneHash.sha256Hex(e164Phone)
        val activeSession = gateway.ensureSession() ?: return false
        val token = fcmToken
            ?: if (BuildConfig.FCM_ENABLED) Fcm.token()?.also(::rememberFcmToken) else null
            ?: pushPrefs.getString(KEY_FCM_TOKEN, null)
        if (!gateway.registerUser(phoneHash, token)) return false
        runCatching { gateway.touchLastSeen() }

        myUserId = activeSession.userId
        savePhone(appContext, e164Phone)

        runCatching { pullHistory(activeSession) }
        openRealtime(phoneHash, activeSession)
        return true
    }

    /**
     * Refreshes presence and pulls messages that arrived while Realtime was
     * down (for example while the app was in the background). Call on resume.
     */
    suspend fun refresh() {
        if (!gateway.isConfigured) return
        val activeSession = gateway.ensureSession() ?: return
        runCatching { gateway.touchLastSeen() }
        runCatching { pullHistory(activeSession) }
    }

    /** Marks this device as recently active so peers see it as online. */
    suspend fun touchLastSeen(): Boolean = gateway.touchLastSeen()

    /** Closes the Realtime channel. Call when the user signs out or the process ends. */
    fun close() {
        realtime?.close()
        realtime = null
    }

    suspend fun send(
        threadId: String,
        mode: ChatMode,
        rawPhone: String,
        content: String,
        internetAvailable: Boolean,
        fallbackToSms: Boolean,
        subscriptionId: Int? = null,
        recipientPhoneHash: String? = null,
    ): MessageEntity = router.send(
        threadId = threadId,
        mode = mode,
        rawPhone = rawPhone,
        content = content,
        internetAvailable = internetAvailable,
        fallbackToSms = fallbackToSms,
        subscriptionId = subscriptionId,
        recipientPhoneHash = recipientPhoneHash,
    )

    suspend fun flushQueue(
        internetAvailable: Boolean,
        fallbackToSms: Boolean,
        subscriptionId: Int? = null,
    ): Int = router.flushQueue(internetAvailable, fallbackToSms, subscriptionId)

    /** Saves a new FCM token and pushes it to the user's row when a session exists. */
    suspend fun updatePushToken(token: String) {
        rememberFcmToken(token)
        if (gateway.isConfigured && gateway.ensureSession() != null) {
            runCatching { gateway.updateFcmToken(token) }
        }
    }

    // --- Realtime and history ------------------------------------------------

    private fun openRealtime(phoneHash: String, activeSession: SupabaseGateway.Session) {
        realtime?.close()
        realtime = gateway.realtime(phoneHash, activeSession) { event ->
            scope.launch { runCatching { handleEvent(event) } }
        }
    }

    private suspend fun pullHistory(activeSession: SupabaseGateway.Session) {
        val rows = gateway.fetchMessages()
        if (rows.isEmpty()) return
        val entities = rows.map { row ->
            val fromMe = row.senderId == activeSession.userId
            val peerHash = if (fromMe) {
                row.recipientPhoneHash
            } else {
                gateway.senderPhoneHash(row.id) ?: row.senderId
            }
            row.toEntity(threadId = peerHash, fromMe = fromMe)
        }
        dao.upsertAll(entities)

        // Tell senders that their messages reached this device.
        for (row in rows) {
            if (row.senderId != activeSession.userId && row.status == "sent") {
                runCatching { gateway.updateMessageStatus(row.id, "delivered") }
            }
        }
    }

    private suspend fun handleEvent(event: RealtimeEvent) {
        val me = myUserId ?: return
        when (event) {
            is RealtimeEvent.Inserted -> {
                val row = event.message
                if (row.senderId == me) return
                val peerHash = gateway.senderPhoneHash(row.id) ?: row.senderId
                dao.upsert(row.toEntity(threadId = peerHash, fromMe = false))
                // Tell the sender the message reached this device.
                runCatching { gateway.updateMessageStatus(row.id, "delivered") }
            }

            is RealtimeEvent.Updated -> {
                val row = event.message
                if (row.senderId != me) return
                val status = when (row.status) {
                    "read" -> MessageStatus.READ
                    "delivered" -> MessageStatus.DELIVERED
                    else -> MessageStatus.SENT
                }
                dao.updateRouteAndStatus(
                    id = row.id,
                    route = ChatRoute.HOMING_ONLINE,
                    status = status,
                    updatedAt = System.currentTimeMillis(),
                )
            }
        }
    }

    private fun SyncMessage.toEntity(threadId: String, fromMe: Boolean): MessageEntity {
        val mappedStatus = when (status) {
            "read" -> MessageStatus.READ
            "delivered" -> MessageStatus.DELIVERED
            else -> if (fromMe) MessageStatus.SENT else MessageStatus.DELIVERED
        }
        return MessageEntity(
            id = id,
            threadId = threadId,
            recipientPhoneHash = if (fromMe) recipientPhoneHash else null,
            address = null,
            body = content,
            fromMe = fromMe,
            route = ChatRoute.HOMING_ONLINE,
            mode = ChatMode.SMART_AUTO,
            status = mappedStatus,
            createdAt = createdAt,
            updatedAt = System.currentTimeMillis(),
        )
    }

    private fun rememberFcmToken(token: String) {
        pushPrefs.edit().putString(KEY_FCM_TOKEN, token).apply()
    }

    companion object {
        private const val KEY_FCM_TOKEN = "fcm_token"
        private const val KEY_E164_PHONE = "e164_phone"
        private const val PUSH_PREFS = "homing_push"

        /** Returns a sync layer when Supabase settings exist in BuildConfig, else null. */
        fun create(context: Context): HomingSync? {
            val url = BuildConfig.SUPABASE_URL
            val key = BuildConfig.SUPABASE_ANON_KEY
            if (url.isBlank() || key.isBlank()) return null
            return HomingSync(context, SupabaseGateway(context, url, key))
        }

        /** The number this phone finished onboarding with, or null before onboarding. */
        fun savedPhone(context: Context): String? = pushPrefs(context).getString(KEY_E164_PHONE, null)

        /** Remembers the number so FCM token refreshes and app restarts can find it. */
        fun savePhone(context: Context, e164Phone: String) {
            pushPrefs(context).edit().putString(KEY_E164_PHONE, e164Phone).apply()
        }

        private fun pushPrefs(context: Context) =
            context.applicationContext.getSharedPreferences(PUSH_PREFS, Context.MODE_PRIVATE)
    }
}
