package com.homing.messenger.data

import com.homing.messenger.model.ChatMode
import com.homing.messenger.model.ChatRoute
import com.homing.messenger.model.Conversation
import com.homing.messenger.model.ConversationKind
import com.homing.messenger.model.Message
import com.homing.messenger.model.Presence
import java.time.LocalDateTime

/** Realistic Filipino sample threads for the front-end preview. */
fun sampleConversations(now: LocalDateTime = LocalDateTime.now()): List<Conversation> {
    val yesterday = now.minusDays(1)
    return listOf(
        Conversation(
            id = "juan",
            name = "Juan Dela Cruz",
            phoneNumber = "+63 917 555 0142",
            kind = ConversationKind.PERSONAL,
            presence = Presence.ONLINE,
            presenceDetail = "Online on Homing",
            mode = ChatMode.SMART_AUTO,
            unreadCount = 2,
            messages = listOf(
                Message(
                    id = "juan-1",
                    text = "Wala akong signal sa boarding house kagabi. Bukas na lang tayo mag-usap.",
                    fromMe = false,
                    route = ChatRoute.SMS,
                    sentAt = yesterday.withHour(19).withMinute(15),
                ),
                Message(
                    id = "juan-2",
                    text = "Sige, ingat ka. Text mo ako pagdating mo.",
                    fromMe = true,
                    route = ChatRoute.SMS,
                    sentAt = yesterday.withHour(19).withMinute(16),
                ),
                Message(
                    id = "juan-3",
                    text = "Nawalan ako ng data kanina. Paki-check na lang yung email ko.",
                    fromMe = true,
                    route = ChatRoute.QUEUED,
                    sentAt = now.minusMinutes(26),
                ),
                Message(
                    id = "juan-4",
                    text = "Kumusta? Nasa school ka na ba?",
                    fromMe = false,
                    route = ChatRoute.HOMING_ONLINE,
                    sentAt = now.minusMinutes(25),
                ),
                Message(
                    id = "juan-5",
                    text = "Oo, dito na ako sa room. Ikaw?",
                    fromMe = true,
                    route = ChatRoute.HOMING_ONLINE,
                    sentAt = now.minusMinutes(24),
                ),
                Message(
                    id = "juan-6",
                    text = "Papasok pa lang ako. Traffic sa Magsaysay.",
                    fromMe = false,
                    route = ChatRoute.HOMING_ONLINE,
                    sentAt = now.minusMinutes(23),
                ),
                Message(
                    id = "juan-7",
                    text = "Send mo na lang yung PDF pagkatapos ng klase ha.",
                    fromMe = false,
                    route = ChatRoute.HOMING_ONLINE,
                    sentAt = now.minusMinutes(22),
                ),
            ),
            demoReplies = listOf(
                "Sige, kita tayo sa canteen mamaya.",
                "Ayos! Salamat ha.",
                "Ingat ka pauwi.",
            ),
        ),
        Conversation(
            id = "maria",
            name = "Maria Santos",
            phoneNumber = "+63 917 555 0183",
            kind = ConversationKind.PERSONAL,
            presence = Presence.OFFLINE,
            presenceDetail = "Last seen 3 hours ago",
            mode = ChatMode.SMART_AUTO,
            unreadCount = 0,
            messages = listOf(
                Message(
                    id = "maria-11",
                    text = "Anak, may ulam ako dito. Uwi ka ba ng hapon?",
                    fromMe = false,
                    route = ChatRoute.SMS,
                    sentAt = now.minusHours(3).withMinute(10),
                ),
                Message(
                    id = "maria-12",
                    text = "Oo Ma, mga 6 PM ako darating.",
                    fromMe = true,
                    route = ChatRoute.SMS,
                    sentAt = now.minusHours(3).withMinute(12),
                ),
            ),
        ),
        Conversation(
            id = "gcash",
            name = "GCash",
            phoneNumber = "2882",
            kind = ConversationKind.OTP,
            presence = Presence.SMS_ONLY,
            presenceDetail = "Not on Homing · replies arrive by SMS",
            mode = ChatMode.SMS_ONLY,
            unreadCount = 1,
            messages = listOf(
                Message(
                    id = "gcash-21",
                    text = "Your GCash OTP is 482910. Never share this code. Valid for 5 minutes.",
                    fromMe = false,
                    route = ChatRoute.SMS,
                    sentAt = now.minusHours(4).withMinute(15),
                ),
            ),
        ),
        Conversation(
            id = "rome",
            name = "Kuya Rome",
            phoneNumber = "+63 918 555 0177",
            kind = ConversationKind.PERSONAL,
            presence = Presence.ONLINE,
            presenceDetail = "Online on Homing",
            mode = ChatMode.SMART_AUTO,
            unreadCount = 0,
            messages = listOf(
                Message(
                    id = "rome-31",
                    text = "Nasa bahay ka ba bukas ng umaga? Dadalhan kita ng prutas galing probinsya.",
                    fromMe = false,
                    route = ChatRoute.HOMING_ONLINE,
                    sentAt = yesterday.withHour(18).withMinute(20),
                ),
                Message(
                    id = "rome-32",
                    text = "Oo Kuya, nandito lang ako. Salamat!",
                    fromMe = true,
                    route = ChatRoute.HOMING_ONLINE,
                    sentAt = yesterday.withHour(18).withMinute(24),
                ),
                Message(
                    id = "rome-33",
                    text = "Sige, bukas ng 9 AM ako magpupunta diyan.",
                    fromMe = false,
                    route = ChatRoute.HOMING_ONLINE,
                    sentAt = yesterday.withHour(18).withMinute(25),
                ),
            ),
            demoReplies = listOf(
                "Sige, kita tayo bukas.",
                "Ayos, salamat!",
            ),
        ),
    )
}
