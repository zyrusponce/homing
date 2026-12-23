package com.homing.messenger.model

import java.time.LocalDateTime

/** Per-chat routing preference. */
enum class ChatMode(val label: String) {
    SMART_AUTO("Smart Auto"),
    DATA_ONLY("Data Only"),
    SMS_ONLY("SMS Only"),
}

/** How a single message travels: free internet, cellular SMS, or waiting in the queue. */
enum class ChatRoute { HOMING_ONLINE, SMS, QUEUED }

enum class Filter(val label: String) {
    ALL("All"),
    PERSONAL("Personal"),
    OTPS("OTPs"),
    UNREAD("Unread"),
}

enum class Presence { ONLINE, OFFLINE, SMS_ONLY }

enum class ConversationKind { PERSONAL, OTP }

enum class OnboardingStage { PHONE, OTP, ROLE }

enum class SimSlot(val label: String, val carrier: String) {
    SIM_1("SIM 1", "Smart"),
    SIM_2("SIM 2", "Globe"),
}

data class Message(
    val id: String,
    val text: String,
    val fromMe: Boolean,
    val route: ChatRoute,
    val sentAt: LocalDateTime,
)

data class Conversation(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val kind: ConversationKind,
    val presence: Presence,
    val presenceDetail: String,
    val mode: ChatMode,
    val unreadCount: Int,
    val messages: List<Message>,
    // Demo-only canned replies so the preview can show typing and incoming states.
    val demoReplies: List<String> = emptyList(),
) {
    val lastMessage: Message? get() = messages.lastOrNull()
    val online: Boolean get() = presence == Presence.ONLINE

    val initials: String
        get() {
            val words = name.trim().split(" ").filter { it.isNotEmpty() }
            return when {
                words.isEmpty() -> "?"
                words.size == 1 -> words[0].take(2).uppercase()
                else -> (words[0].take(1) + words[1].take(1)).uppercase()
            }
        }
}

/** Decides the next outgoing route from the chat mode and current connectivity. */
fun resolveRoute(
    mode: ChatMode,
    contactOnline: Boolean,
    internetAvailable: Boolean,
    fallbackToSms: Boolean,
): ChatRoute = when (mode) {
    ChatMode.SMS_ONLY -> ChatRoute.SMS
    ChatMode.DATA_ONLY ->
        if (contactOnline && internetAvailable) ChatRoute.HOMING_ONLINE else ChatRoute.QUEUED
    ChatMode.SMART_AUTO -> when {
        internetAvailable && contactOnline -> ChatRoute.HOMING_ONLINE
        fallbackToSms -> ChatRoute.SMS
        else -> ChatRoute.QUEUED
    }
}
