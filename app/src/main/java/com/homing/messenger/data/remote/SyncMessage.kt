package com.homing.messenger.data.remote

import org.json.JSONObject
import java.time.OffsetDateTime

/** One row from the Supabase messages table. Maps to MessageEntity in Room. */
data class SyncMessage(
    val id: String,
    val senderId: String,
    val recipientPhoneHash: String,
    val content: String,
    val status: String,
    val createdAt: Long,
)

/** Parses a PostgREST / Realtime JSON row. Returns null when the row has no id. */
fun parseSyncMessage(json: JSONObject): SyncMessage? {
    val id = json.optString("id").takeIf { it.isNotBlank() } ?: return null
    return SyncMessage(
        id = id,
        senderId = json.optString("sender_id"),
        recipientPhoneHash = json.optString("recipient_phone_hash"),
        content = json.optString("content"),
        status = json.optString("status", "sent"),
        createdAt = parseTimestamp(json.optString("created_at")),
    )
}

private fun parseTimestamp(value: String): Long =
    runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }
        .getOrDefault(System.currentTimeMillis())
