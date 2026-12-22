package com.homing.messenger

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homing.messenger.data.sampleConversations
import com.homing.messenger.model.ChatMode
import com.homing.messenger.model.ChatRoute
import com.homing.messenger.model.Conversation
import com.homing.messenger.model.Message
import com.homing.messenger.model.OnboardingStage
import com.homing.messenger.model.SimSlot
import com.homing.messenger.model.resolveRoute
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class HomingUiState(
    val stage: OnboardingStage? = OnboardingStage.PHONE,
    val phoneDigits: String = "",
    val conversations: List<Conversation> = emptyList(),
    val openChatId: String? = null,
    val showSettings: Boolean = false,
    val activeSim: SimSlot = SimSlot.SIM_1,
    val internetAvailable: Boolean = true,
    val fallbackToSms: Boolean = true,
    val defaultSmsGranted: Boolean = false,
    val typingConversationId: String? = null,
    val notice: String? = null,
)

/**
 * Front-end preview state holder. Messages and routing resolve locally; no network or SMS
 * transport is connected in this build.
 */
class HomingViewModel : ViewModel() {

    var uiState by mutableStateOf(HomingUiState(conversations = sampleConversations()))
        private set

    private var nextMessageId = 100L
    private val replyJobs = mutableMapOf<String, Job>()
    private val replyCursors = mutableMapOf<String, Int>()

    // --- Onboarding -------------------------------------------------------------

    fun updatePhoneInput(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(10)
        uiState = uiState.copy(phoneDigits = digits)
    }

    fun submitPhone() {
        if (isPhoneValid(uiState.phoneDigits)) {
            uiState = uiState.copy(stage = OnboardingStage.OTP)
        }
    }

    fun otpBack() {
        if (uiState.stage == OnboardingStage.OTP) {
            uiState = uiState.copy(stage = OnboardingStage.PHONE)
        }
    }

    /** Any 6-digit code is accepted in this preview build. */
    fun verifyOtp(code: String) {
        if (code.length == 6) {
            uiState = uiState.copy(stage = OnboardingStage.ROLE)
        }
    }

    fun finishOnboarding() {
        uiState = uiState.copy(stage = null)
    }

    // --- Connectivity and settings ---------------------------------------------

    fun setDefaultSmsGranted(granted: Boolean) {
        if (uiState.defaultSmsGranted != granted) {
            uiState = uiState.copy(defaultSmsGranted = granted)
        }
    }

    fun openSettings() {
        uiState = uiState.copy(showSettings = true)
    }

    fun closeSettings() {
        uiState = uiState.copy(showSettings = false)
    }

    fun setActiveSim(sim: SimSlot) {
        uiState = uiState.copy(activeSim = sim)
    }

    fun setInternetAvailable(available: Boolean) {
        uiState = uiState.copy(internetAvailable = available)
    }

    fun setFallbackToSms(enabled: Boolean) {
        uiState = uiState.copy(fallbackToSms = enabled)
    }

    fun consumeNotice() {
        uiState = uiState.copy(notice = null)
    }

    // --- Conversations ----------------------------------------------------------

    fun openChat(conversationId: String) {
        uiState = uiState.copy(
            openChatId = conversationId,
            conversations = uiState.conversations.map { conversation ->
                if (conversation.id == conversationId) conversation.copy(unreadCount = 0) else conversation
            },
        )
    }

    fun closeChat() {
        uiState = uiState.copy(openChatId = null)
    }

    fun setChatMode(conversationId: String, mode: ChatMode) {
        uiState = uiState.copy(
            conversations = uiState.conversations.map { conversation ->
                if (conversation.id == conversationId) conversation.copy(mode = mode) else conversation
            },
        )
    }

    fun sendMessage(conversationId: String, rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val conversation = uiState.conversations.firstOrNull { it.id == conversationId } ?: return
        val route = resolveRoute(
            mode = conversation.mode,
            contactOnline = conversation.online,
            internetAvailable = uiState.internetAvailable,
            fallbackToSms = uiState.fallbackToSms,
        )
        appendMessage(conversationId, text = text, fromMe = true, route = route)
        if (route == ChatRoute.HOMING_ONLINE && conversation.demoReplies.isNotEmpty()) {
            scheduleDemoReply(conversationId)
        }
    }

    fun sendQueuedAsSms(conversationId: String, messageId: Long) {
        val sim = uiState.activeSim
        uiState = uiState.copy(
            conversations = uiState.conversations.map { conversation ->
                if (conversation.id != conversationId) {
                    conversation
                } else {
                    conversation.copy(
                        messages = conversation.messages.map { message ->
                            if (message.id == messageId && message.route == ChatRoute.QUEUED) {
                                message.copy(route = ChatRoute.SMS, sentAt = LocalDateTime.now())
                            } else {
                                message
                            }
                        },
                    )
                }
            },
            notice = "Sent as SMS via ${sim.label} · ${sim.carrier}",
        )
    }

    private fun appendMessage(conversationId: String, text: String, fromMe: Boolean, route: ChatRoute) {
        uiState = uiState.copy(
            conversations = uiState.conversations.map { conversation ->
                if (conversation.id != conversationId) {
                    conversation
                } else {
                    conversation.copy(
                        messages = conversation.messages + Message(
                            id = nextMessageId++,
                            text = text,
                            fromMe = fromMe,
                            route = route,
                            sentAt = LocalDateTime.now(),
                        ),
                    )
                }
            },
        )
    }

    private fun scheduleDemoReply(conversationId: String) {
        replyJobs.remove(conversationId)?.cancel()
        replyJobs[conversationId] = viewModelScope.launch {
            delay(700)
            if (uiState.conversations.none { it.id == conversationId }) return@launch
            uiState = uiState.copy(typingConversationId = conversationId)
            delay(1400)
            val conversation = uiState.conversations.firstOrNull { it.id == conversationId } ?: return@launch
            val replies = conversation.demoReplies
            if (replies.isEmpty()) return@launch
            val cursor = (replyCursors[conversationId] ?: 0) % replies.size
            replyCursors[conversationId] = cursor + 1

            val reply = Message(
                id = nextMessageId++,
                text = replies[cursor],
                fromMe = false,
                route = ChatRoute.HOMING_ONLINE,
                sentAt = LocalDateTime.now(),
            )
            uiState = uiState.copy(
                typingConversationId = uiState.typingConversationId.takeUnless { it == conversationId },
                conversations = uiState.conversations.map { conv ->
                    if (conv.id != conversationId) {
                        conv
                    } else {
                        conv.copy(
                            messages = conv.messages + reply,
                            unreadCount = if (uiState.openChatId == conversationId) 0 else conv.unreadCount + 1,
                        )
                    }
                },
            )
        }
    }
}

fun isPhoneValid(digits: String): Boolean = digits.length == 10 && digits.startsWith("9")

/** Formats PH mobile digits as "917 555 0142" for display. */
fun formatPhoneDigits(digits: String): String = buildString {
    digits.forEachIndexed { index, char ->
        if (index == 3 || index == 6) append(' ')
        append(char)
    }
}
