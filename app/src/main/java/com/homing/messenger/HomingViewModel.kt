package com.homing.messenger

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.homing.messenger.data.ContactStore
import com.homing.messenger.data.HomingSync
import com.homing.messenger.data.LocalContact
import com.homing.messenger.data.PhoneHash
import com.homing.messenger.data.local.MessageEntity
import com.homing.messenger.data.local.MessageStatus
import com.homing.messenger.data.remote.ContactPresence
import com.homing.messenger.data.sampleConversations
import com.homing.messenger.model.ChatMode
import com.homing.messenger.model.ChatRoute
import com.homing.messenger.model.Conversation
import com.homing.messenger.model.ConversationKind
import com.homing.messenger.model.Message
import com.homing.messenger.model.OnboardingStage
import com.homing.messenger.model.Presence
import com.homing.messenger.model.SimSlot
import com.homing.messenger.model.resolveRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

data class HomingUiState(
    val stage: OnboardingStage? = OnboardingStage.PHONE,
    val phoneDigits: String = "",
    val conversations: List<Conversation> = emptyList(),
    val openChatId: String? = null,
    val showSettings: Boolean = false,
    val showNewChat: Boolean = false,
    val activeSim: SimSlot = SimSlot.SIM_1,
    val internetAvailable: Boolean = true,
    val fallbackToSms: Boolean = true,
    val defaultSmsGranted: Boolean = false,
    val typingConversationId: String? = null,
    val notice: String? = null,
    val liveMode: Boolean = false,
)

/**
 * State holder for Homing. When Supabase keys exist in BuildConfig it runs the
 * live sync layer (Room cache, Supabase, Realtime, Smart Router). Without keys
 * it stays in the local preview mode with sample threads and no network or SMS.
 */
class HomingViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val sync: HomingSync? = HomingSync.create(appContext)

    var uiState by mutableStateOf(
        HomingUiState(
            conversations = if (sync == null) sampleConversations() else emptyList(),
            liveMode = sync != null,
        ),
    )
        private set

    // Preview-only state.
    private var nextMessageId = 100
    private val replyJobs = mutableMapOf<String, Job>()
    private val replyCursors = mutableMapOf<String, Int>()

    // Live-only state. Contacts, modes, presence, and read marks stay in memory
    // (contacts also persist in ContactStore on this phone).
    private var homingStarted = false
    private var threadMessages: List<MessageEntity> = emptyList()
    private val contacts = mutableMapOf<String, LocalContact>()
    private val modes = mutableMapOf<String, ChatMode>()
    private val presence = mutableMapOf<String, ContactPresence>()
    private val presenceLoading = mutableSetOf<String>()
    private val lastReadAt = mutableMapOf<String, Long>()

    init {
        val live = sync
        if (live != null) {
            contacts.putAll(ContactStore.all(appContext))
            viewModelScope.launch {
                live.messages.collect { entities ->
                    threadMessages = entities
                    rebuildLiveConversations()
                }
            }
            val saved = HomingSync.savedPhone(appContext)
            if (saved != null) {
                uiState = uiState.copy(stage = null)
                viewModelScope.launch { connectLive(saved) }
            }
        }
    }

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

    /** Any 6-digit code is accepted until a real phone OTP screen exists. */
    fun verifyOtp(code: String) {
        if (code.length == 6) {
            uiState = uiState.copy(stage = OnboardingStage.ROLE)
        }
    }

    fun finishOnboarding() {
        val live = sync
        if (live == null) {
            uiState = uiState.copy(stage = null)
            return
        }
        val e164 = PhoneHash.fromOnboardingDigits(uiState.phoneDigits) ?: return
        HomingSync.savePhone(appContext, e164)
        uiState = uiState.copy(stage = null)
        viewModelScope.launch { connectLive(e164) }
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

    fun openNewChat() {
        uiState = uiState.copy(showNewChat = true)
    }

    fun closeNewChat() {
        uiState = uiState.copy(showNewChat = false)
    }

    fun setActiveSim(sim: SimSlot) {
        uiState = uiState.copy(activeSim = sim)
    }

    fun setInternetAvailable(available: Boolean) {
        if (uiState.internetAvailable == available) return
        uiState = uiState.copy(internetAvailable = available)
        val live = sync ?: return
        if (available) {
            viewModelScope.launch { flushQueue(live) }
        }
    }

    fun setFallbackToSms(enabled: Boolean) {
        uiState = uiState.copy(fallbackToSms = enabled)
    }

    fun consumeNotice() {
        uiState = uiState.copy(notice = null)
    }

    /** Called when the app comes back to the foreground. */
    fun onAppResume() {
        val live = sync ?: return
        val e164 = HomingSync.savedPhone(appContext) ?: return
        viewModelScope.launch {
            if (!homingStarted) {
                connectLive(e164)
                return@launch
            }
            safely { live.refresh() }
            flushQueue(live)
            refreshPresenceForAll(force = true)
        }
    }

    // --- Conversations ----------------------------------------------------------

    /** Creates a local thread for a PH mobile number and opens it. */
    fun startChat(rawPhone: String, rawName: String) {
        if (sync == null) return
        val e164 = PhoneHash.normalizeE164(rawPhone) ?: return
        val threadId = ContactStore.threadIdFor(e164) ?: return
        val contact = LocalContact(name = rawName.trim().ifBlank { e164 }, phone = e164)
        contacts[threadId] = contact
        ContactStore.put(appContext, threadId, contact)
        lastReadAt[threadId] = System.currentTimeMillis()
        uiState = uiState.copy(showNewChat = false, openChatId = threadId)
        rebuildLiveConversations()
        refreshPresence(threadId, force = true)
        viewModelScope.launch { safely { sync?.touchLastSeen() } }
    }

    fun openChat(conversationId: String) {
        val live = sync
        if (live != null) {
            lastReadAt[conversationId] = System.currentTimeMillis()
            uiState = uiState.copy(openChatId = conversationId)
            rebuildLiveConversations()
            refreshPresence(conversationId, force = true)
            viewModelScope.launch { safely { live.touchLastSeen() } }
            return
        }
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
        if (sync != null) {
            modes[conversationId] = mode
            rebuildLiveConversations()
            return
        }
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
        val live = sync

        if (live != null) {
            val phoneHash = conversationId.takeIf(ContactStore::isPhoneHash)
            if (phoneHash == null && conversation.phoneNumber.isBlank()) {
                uiState = uiState.copy(notice = "This contact has no phone number yet.")
                return
            }
            viewModelScope.launch {
                val entity = try {
                    live.send(
                        threadId = conversationId,
                        mode = conversation.mode,
                        rawPhone = conversation.phoneNumber,
                        content = text,
                        internetAvailable = uiState.internetAvailable,
                        fallbackToSms = uiState.fallbackToSms,
                        recipientPhoneHash = phoneHash,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                val sim = uiState.activeSim
                val notice = when {
                    entity == null -> "Message could not be saved."
                    entity.route == ChatRoute.SMS -> "Sent as SMS via ${sim.label} · ${sim.carrier}"
                    entity.route == ChatRoute.QUEUED && entity.status == MessageStatus.QUEUED ->
                        "Queued until it can be delivered."
                    else -> null
                }
                if (notice != null) uiState = uiState.copy(notice = notice)
            }
            return
        }

        // Preview mode: local only.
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

    fun sendQueuedAsSms(conversationId: String, messageId: String) {
        val sim = uiState.activeSim
        val live = sync
        if (live != null) {
            viewModelScope.launch {
                val updated = try {
                    live.router.sendQueuedAsSms(messageId)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                uiState = uiState.copy(
                    notice = if (updated?.route == ChatRoute.SMS) {
                        "Sent as SMS via ${sim.label} · ${sim.carrier}"
                    } else {
                        "Can't send SMS. Check the SMS permission and your SIM."
                    },
                )
            }
            return
        }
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

    // --- Live sync helpers -------------------------------------------------------

    private suspend fun connectLive(e164: String) {
        val live = sync ?: return
        val ok = try {
            live.start(e164)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        homingStarted = ok
        if (!ok) {
            uiState = uiState.copy(notice = "Can't reach Homing yet. Messages wait until the connection returns.")
            return
        }
        flushQueue(live)
        refreshPresenceForAll(force = true)
    }

    private suspend fun flushQueue(live: HomingSync) {
        safely { live.flushQueue(uiState.internetAvailable, uiState.fallbackToSms) }
    }

    private suspend fun safely(block: suspend () -> Unit): Boolean =
        try {
            block()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }

    private fun rebuildLiveConversations() {
        val grouped = threadMessages.groupBy { it.threadId }
        val threadIds = LinkedHashSet<String>()
        threadIds += contacts.keys
        threadIds += grouped.keys

        val conversations = threadIds.map { threadId ->
            val entities = grouped[threadId].orEmpty()
            val contact = contacts[threadId]
            val peerHash = threadId.takeIf(ContactStore::isPhoneHash)
            val known = presence[threadId]

            val presenceValue: Presence
            val detail: String
            when {
                peerHash == null -> {
                    presenceValue = Presence.SMS_ONLY
                    detail = "SMS only · replies arrive by SMS"
                }
                known == null -> {
                    presenceValue = Presence.OFFLINE
                    detail = "Checking Homing…"
                }
                known.registered && known.online -> {
                    presenceValue = Presence.ONLINE
                    detail = "Online on Homing"
                }
                known.registered -> {
                    presenceValue = Presence.OFFLINE
                    detail = "On Homing · offline"
                }
                else -> {
                    presenceValue = Presence.SMS_ONLY
                    detail = "Not on Homing · replies arrive by SMS"
                }
            }

            val lastRead = lastReadAt[threadId] ?: 0L
            val unread = if (uiState.openChatId == threadId) 0 else entities.count { !it.fromMe && it.createdAt > lastRead }

            if (peerHash != null) refreshPresence(threadId, force = false)

            Conversation(
                id = threadId,
                name = contact?.name ?: if (peerHash != null) "Homing user ${PhoneHash.fingerprint(peerHash)}" else threadId,
                phoneNumber = contact?.phone.orEmpty(),
                kind = ConversationKind.PERSONAL,
                presence = presenceValue,
                presenceDetail = detail,
                mode = modes[threadId] ?: ChatMode.SMART_AUTO,
                unreadCount = unread,
                messages = entities.map { it.toMessage() },
            )
        }
        uiState = uiState.copy(conversations = conversations)
    }

    private fun refreshPresenceForAll(force: Boolean) {
        val threadIds = LinkedHashSet<String>()
        threadIds += contacts.keys
        threadMessages.forEach { threadIds += it.threadId }
        threadIds.forEach { refreshPresence(it, force = force) }
    }

    private fun refreshPresence(threadId: String, force: Boolean) {
        if (!ContactStore.isPhoneHash(threadId)) return
        val live = sync ?: return
        if (threadId in presenceLoading) return
        if (!force && presence.containsKey(threadId)) return
        presenceLoading += threadId
        viewModelScope.launch {
            val result = try {
                live.gateway.contactPresence(threadId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            presenceLoading -= threadId
            if (result != null) {
                presence[threadId] = result
                rebuildLiveConversations()
            }
        }
    }

    private fun MessageEntity.toMessage(): Message = Message(
        id = id,
        text = body,
        fromMe = fromMe,
        route = route,
        sentAt = Instant.ofEpochMilli(createdAt).atZone(ZoneId.systemDefault()).toLocalDateTime(),
    )

    // --- Preview-only helpers ----------------------------------------------------

    private fun appendMessage(conversationId: String, text: String, fromMe: Boolean, route: ChatRoute) {
        uiState = uiState.copy(
            conversations = uiState.conversations.map { conversation ->
                if (conversation.id != conversationId) {
                    conversation
                } else {
                    conversation.copy(
                        messages = conversation.messages + Message(
                            id = "local-${nextMessageId++}",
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
                id = "local-${nextMessageId++}",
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
