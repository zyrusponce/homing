package com.homing.messenger.data.remote

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.concurrent.TimeUnit

/** Result of the contact_presence RPC. */
data class ContactPresence(val registered: Boolean, val online: Boolean)

/**
 * Small Supabase REST client for Homing. Uses only the publishable (anon) key
 * plus the signed-in user's access token; every query is filtered by Row Level
 * Security on the server.
 *
 * The preview build has no phone OTP screen wired to GoTrue yet, so the first
 * call signs in anonymously (enable Anonymous Sign-Ins in Supabase Auth).
 * When phone OTP is added, keep the same session methods and store the phone
 * session tokens in place of the anonymous ones.
 */
class SupabaseGateway(
    context: Context,
    baseUrl: String,
    private val anonKey: String,
) {
    private val baseUrl: String = baseUrl.trim().trimEnd('/')
    private val prefs = context.applicationContext
        .getSharedPreferences("homing_session", Context.MODE_PRIVATE)
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val sessionMutex = Mutex()

    /** True when both Supabase settings are present in the build. */
    val isConfigured: Boolean get() = baseUrl.isNotBlank() && anonKey.isNotBlank()

    data class Session(
        val userId: String,
        val accessToken: String,
        val refreshToken: String?,
        val expiresAt: Long,
    )

    // --- Session -------------------------------------------------------------

    /** Returns a valid session, refreshing or creating an anonymous one if needed. */
    suspend fun ensureSession(): Session? = sessionMutex.withLock {
        if (!isConfigured) return@withLock null
        val stored = storedSession()
        if (stored != null && stored.expiresAt > System.currentTimeMillis() + 30_000) {
            return@withLock stored
        }
        val refreshed = stored?.refreshToken?.let { refreshSession(it) }
        if (refreshed != null) return@withLock refreshed
        anonymousSignIn()
    }

    private fun storedSession(): Session? {
        val token = prefs.getString(KEY_ACCESS, null) ?: return null
        val userId = prefs.getString(KEY_USER, null) ?: return null
        return Session(
            userId = userId,
            accessToken = token,
            refreshToken = prefs.getString(KEY_REFRESH, null),
            expiresAt = prefs.getLong(KEY_EXPIRES, 0L),
        )
    }

    private fun saveSession(session: Session) {
        prefs.edit()
            .putString(KEY_ACCESS, session.accessToken)
            .putString(KEY_REFRESH, session.refreshToken)
            .putString(KEY_USER, session.userId)
            .putLong(KEY_EXPIRES, session.expiresAt)
            .apply()
    }

    private suspend fun anonymousSignIn(): Session? {
        // The publishable key goes on apikey only. It is not a JWT, so sending
        // it as a Bearer token makes GoTrue reject the request with "Invalid JWT".
        val request = Request.Builder()
            .url("$baseUrl/auth/v1/signup")
            .header("apikey", anonKey)
            .post(JSONObject().toString().toRequestBody(JSON_MEDIA))
            .build()
        val (code, text) = execute(request)
        if (code !in 200..299) return null
        return parseSession(text)
    }

    private suspend fun refreshSession(refreshToken: String): Session? {
        val body = JSONObject().put("refresh_token", refreshToken).toString()
        val request = Request.Builder()
            .url("$baseUrl/auth/v1/token?grant_type=refresh_token")
            .header("apikey", anonKey)
            .post(body.toRequestBody(JSON_MEDIA))
            .build()
        val (code, text) = execute(request)
        if (code !in 200..299) return null
        return parseSession(text, fallbackRefresh = refreshToken)
    }

    private fun parseSession(text: String, fallbackRefresh: String? = null): Session? {
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return null
        val access = json.optString("access_token").takeIf { it.isNotBlank() } ?: return null
        val userId = json.optJSONObject("user")?.optString("id")?.takeIf { it.isNotBlank() }
            ?: prefs.getString(KEY_USER, null)
            ?: return null
        val session = Session(
            userId = userId,
            accessToken = access,
            refreshToken = json.optString("refresh_token").takeIf { it.isNotBlank() } ?: fallbackRefresh,
            expiresAt = System.currentTimeMillis() + json.optLong("expires_in", 3600L) * 1000,
        )
        saveSession(session)
        return session
    }

    // --- REST calls ----------------------------------------------------------

    /**
     * Creates the signed-in user's row, or refreshes it when it exists.
     * Returns false on any failure.
     */
    suspend fun registerUser(phoneHash: String, fcmToken: String? = null): Boolean {
        val session = ensureSession() ?: return false
        val now = Instant.now().toString()
        val payload = JSONObject()
            .put("id", session.userId)
            .put("phone_hash", phoneHash)
            .put("last_seen", now)
        if (fcmToken != null) payload.put("fcm_token", fcmToken)
        // Insert only. An existing row is left alone because the column grant
        // does not allow the client to update phone_hash.
        val (insertCode, _) = rest(
            method = "POST",
            path = "users?on_conflict=id",
            body = payload,
            prefer = "resolution=ignore-duplicates,return=minimal",
        )
        if (insertCode !in 200..299) return false

        // Update only the grantable columns on every start.
        val update = JSONObject().put("last_seen", now)
        if (fcmToken != null) update.put("fcm_token", fcmToken)
        val (updateCode, _) = rest(
            method = "PATCH",
            path = "users?id=eq.${session.userId}",
            body = update,
            prefer = "return=minimal",
        )
        return updateCode in 200..299
    }

    /**
     * True when the number is on Homing and its device was seen in the last two
     * minutes. Returns null when the lookup fails, so callers can tell a failed
     * check from a number that is not registered.
     */
    suspend fun contactPresence(phoneHash: String): ContactPresence? {
        val (code, text) = rest(
            method = "POST",
            path = "rpc/contact_presence",
            body = JSONObject().put("target_phone_hash", phoneHash),
        )
        if (code !in 200..299) return null
        val row = runCatching { JSONArray(text).optJSONObject(0) }.getOrNull() ?: return null
        return ContactPresence(
            registered = row.optBoolean("registered", false),
            online = row.optBoolean("online", false),
        )
    }

    /** Inserts one online message. The client UUID is reused as the server row id. */
    suspend fun insertMessage(
        id: String,
        recipientPhoneHash: String,
        content: String,
        createdAt: Long,
    ): Boolean {
        val session = ensureSession() ?: return false
        val payload = JSONObject()
            .put("id", id)
            .put("sender_id", session.userId)
            .put("recipient_phone_hash", recipientPhoneHash)
            .put("content", content)
            .put("status", "sent")
            .put("created_at", Instant.ofEpochMilli(createdAt).toString())
        val (code, _) = rest(
            method = "POST",
            path = "messages",
            body = payload,
            prefer = "return=minimal",
        )
        return code in 200..299
    }

    /** Updates delivered / read status. RLS allows only the message participants. */
    suspend fun updateMessageStatus(messageId: String, status: String): Boolean {
        if (status !in ALLOWED_STATUSES) return false
        val (code, _) = rest(
            method = "PATCH",
            path = "messages?id=eq.${encode(messageId)}",
            body = JSONObject().put("status", status),
            prefer = "return=minimal",
        )
        return code in 200..299
    }

    suspend fun updateFcmToken(fcmToken: String): Boolean {
        val session = ensureSession() ?: return false
        val (code, _) = rest(
            method = "PATCH",
            path = "users?id=eq.${session.userId}",
            body = JSONObject()
                .put("fcm_token", fcmToken)
                .put("last_seen", Instant.now().toString()),
            prefer = "return=minimal",
        )
        return code in 200..299
    }

    /** Marks the device as active so other users see it as online. */
    suspend fun touchLastSeen(): Boolean {
        val session = ensureSession() ?: return false
        val (code, _) = rest(
            method = "PATCH",
            path = "users?id=eq.${session.userId}",
            body = JSONObject().put("last_seen", Instant.now().toString()),
            prefer = "return=minimal",
        )
        return code in 200..299
    }

    /** All messages the signed-in user may read (RLS filters the rows). */
    suspend fun fetchMessages(): List<SyncMessage> {
        val (code, text) = rest(
            method = "GET",
            path = "messages?select=*&order=created_at.asc&limit=500",
        )
        if (code !in 200..299) return emptyList()
        val array = runCatching { JSONArray(text) }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                array.optJSONObject(index)?.let(::parseSyncMessage)?.let(::add)
            }
        }
    }

    /** Resolves the phone hash of the sender of a message received by this user. */
    suspend fun senderPhoneHash(messageId: String): String? {
        val (code, text) = rest(
            method = "POST",
            path = "rpc/message_sender_phone_hash",
            body = JSONObject().put("target_message_id", messageId),
        )
        if (code !in 200..299) return null
        return text.trim().trim('"').takeIf { it.isNotBlank() && it != "null" }
    }

    // --- Realtime ------------------------------------------------------------

    /** Opens the Realtime messages channel for this user. Call close() on the result when done. */
    fun realtime(
        phoneHash: String,
        session: Session,
        onEvent: (RealtimeEvent) -> Unit,
    ): SupabaseRealtime = SupabaseRealtime(
        baseUrl = baseUrl,
        anonKey = anonKey,
        accessToken = session.accessToken,
        phoneHash = phoneHash,
        userId = session.userId,
        onEvent = onEvent,
    ).also { it.connect() }

    // --- HTTP plumbing -------------------------------------------------------

    private suspend fun rest(
        method: String,
        path: String,
        body: JSONObject? = null,
        prefer: String? = null,
    ): Pair<Int, String> {
        val session = ensureSession() ?: return 401 to ""
        val builder = Request.Builder()
            .url("$baseUrl/rest/v1/$path")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer ${session.accessToken}")
            .header("Content-Type", "application/json")
        if (prefer != null) builder.header("Prefer", prefer)

        val bodyText = (body ?: JSONObject()).toString()
        val request = when (method) {
            "GET" -> builder.get().build()
            "POST" -> builder.post(bodyText.toRequestBody(JSON_MEDIA)).build()
            "PATCH" -> builder.patch(bodyText.toRequestBody(JSON_MEDIA)).build()
            else -> error("Unsupported method $method")
        }
        return execute(request)
    }

    private suspend fun execute(request: Request): Pair<Int, String> =
        withContext(Dispatchers.IO) {
            http.newCall(request).execute().use { response ->
                response.code to (response.body?.string() ?: "")
            }
        }

    private fun encode(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8")

    private companion object {
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        val ALLOWED_STATUSES = setOf("sent", "delivered", "read")
        const val KEY_ACCESS = "access_token"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_USER = "user_id"
        const val KEY_EXPIRES = "expires_at"
    }
}
