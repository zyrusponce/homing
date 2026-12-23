package com.homing.messenger.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.homing.messenger.model.ChatMode
import com.homing.messenger.model.ChatRoute

/** Delivery state of one message. Queued messages wait for the offline queue. */
enum class MessageStatus { QUEUED, SENT, DELIVERED, READ, FAILED }

/**
 * One message row. SMS, Homing Online, and queued messages share this table,
 * so the inbox and chat thread can load offline in one query.
 */
@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["threadId", "createdAt"]),
        Index(value = ["status"]),
        Index(value = ["recipientPhoneHash"]),
    ],
)
data class MessageEntity(
    /** Client UUID, also used as the Supabase messages.id for online messages. */
    @PrimaryKey val id: String,
    /** Stable thread key. The peer's phone hash for both incoming and outgoing Homing chats, or the SMS address. */
    val threadId: String,
    /** SHA-256 hash of the recipient's E.164 number. Null for incoming messages and SMS. */
    val recipientPhoneHash: String?,
    /** SMS destination in local format. Used only when the message goes by SMS. */
    val address: String?,
    val body: String,
    val fromMe: Boolean,
    val route: ChatRoute,
    val mode: ChatMode,
    val status: MessageStatus,
    val createdAt: Long,
    val updatedAt: Long = createdAt,
)
