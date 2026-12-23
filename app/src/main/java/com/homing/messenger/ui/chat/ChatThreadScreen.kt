package com.homing.messenger.ui.chat

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.homing.messenger.data.sampleConversations
import com.homing.messenger.model.ChatMode
import com.homing.messenger.model.ChatRoute
import com.homing.messenger.model.Conversation
import com.homing.messenger.model.Message
import com.homing.messenger.model.Presence
import com.homing.messenger.model.SimSlot
import com.homing.messenger.model.resolveRoute
import com.homing.messenger.ui.components.DaySeparator
import com.homing.messenger.ui.components.HomingSnackbarHost
import com.homing.messenger.ui.components.InitialsAvatar
import com.homing.messenger.ui.components.MessageBubble
import com.homing.messenger.ui.components.MessageComposer
import com.homing.messenger.ui.components.TypingIndicatorBubble
import com.homing.messenger.ui.theme.CharcoalInk
import com.homing.messenger.ui.theme.EmeraldGreen
import com.homing.messenger.ui.theme.HairlineDivider
import com.homing.messenger.ui.theme.HomingTheme
import com.homing.messenger.ui.theme.PureWhite
import com.homing.messenger.ui.theme.SecondaryText
import com.homing.messenger.util.formatDayLabel
import java.time.LocalDate

/** One rendered line in the thread: a day chip or a message bubble. */
sealed interface ChatRow {
    data class Day(val label: String) : ChatRow
    data class Bubble(val message: Message, val firstInGroup: Boolean, val lastInGroup: Boolean) : ChatRow
}

fun buildChatRows(messages: List<Message>, today: LocalDate = LocalDate.now()): List<ChatRow> {
    val rows = ArrayList<ChatRow>(messages.size + 2)
    messages.forEachIndexed { index, message ->
        val previous = messages.getOrNull(index - 1)
        val next = messages.getOrNull(index + 1)
        val newDay = previous == null || previous.sentAt.toLocalDate() != message.sentAt.toLocalDate()
        if (newDay) rows += ChatRow.Day(formatDayLabel(message.sentAt.toLocalDate(), today))
        val firstInGroup = newDay || previous?.fromMe != message.fromMe
        val lastInGroup = next == null ||
            next.sentAt.toLocalDate() != message.sentAt.toLocalDate() ||
            next.fromMe != message.fromMe
        rows += ChatRow.Bubble(message = message, firstInGroup = firstInGroup, lastInGroup = lastInGroup)
    }
    return rows
}

/** Chat Thread View: top bar, grouped bubbles, and the route-aware composer with a mode dropdown. */
@Composable
fun ChatThreadScreen(
    conversation: Conversation,
    internetAvailable: Boolean,
    fallbackToSms: Boolean,
    activeSim: SimSlot,
    typing: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onModeChange: (ChatMode) -> Unit,
    onSend: (String) -> Unit,
    onSendQueuedAsSms: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draft by rememberSaveable(conversation.id) { mutableStateOf("") }
    val route = resolveRoute(
        mode = conversation.mode,
        contactOnline = conversation.online,
        internetAvailable = internetAvailable,
        fallbackToSms = fallbackToSms,
    )
    val routeHint = routeHint(conversation, route, internetAvailable, fallbackToSms, activeSim)
    val today = LocalDate.now()
    val rows = remember(conversation.messages, today) { buildChatRows(conversation.messages, today) }
    val listState = rememberLazyListState()
    val anchorIndex = rows.size + if (typing) 1 else 0

    LaunchedEffect(conversation.id, rows.size, typing) {
        if (rows.isNotEmpty()) listState.animateScrollToItem(anchorIndex)
    }

    Scaffold(
        modifier = modifier,
        containerColor = PureWhite,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ChatTopBar(
                conversation = conversation,
                onBack = onBack,
            )
        },
        bottomBar = {
            MessageComposer(
                value = draft,
                onValueChange = { draft = it },
                route = route,
                routeHint = routeHint,
                mode = conversation.mode,
                onModeChange = onModeChange,
                onSend = {
                    if (draft.isNotBlank()) {
                        onSend(draft)
                        draft = ""
                    }
                },
                modifier = Modifier.navigationBarsPadding().imePadding(),
            )
        },
        snackbarHost = { HomingSnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val bubbleMaxWidth = maxWidth * 0.78f
            if (rows.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "No messages yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = CharcoalInk,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Send a message to ${conversation.name}. It goes over Homing when they are online, or by SMS when you pick SMS.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText,
                        textAlign = TextAlign.Center,
                    )
                }
            } else LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 12.dp),
            ) {
                itemsIndexed(
                    items = rows,
                    key = { _, row ->
                        when (row) {
                            is ChatRow.Day -> "day-${row.label}"
                            is ChatRow.Bubble -> row.message.id
                        }
                    },
                ) { _, row ->
                    when (row) {
                        is ChatRow.Day -> DaySeparator(
                            label = row.label,
                            modifier = Modifier.padding(top = 12.dp, bottom = 10.dp),
                        )
                        is ChatRow.Bubble -> MessageBubble(
                            message = row.message,
                            isLastInGroup = row.lastInGroup,
                            maxBubbleWidth = bubbleMaxWidth,
                            onSendAsSms = { onSendQueuedAsSms(row.message.id) },
                            modifier = Modifier.padding(top = if (row.firstInGroup) 12.dp else 4.dp),
                        )
                    }
                }
                if (typing) {
                    item(key = "typing") {
                        TypingIndicatorBubble(modifier = Modifier.padding(top = 12.dp))
                    }
                }
                item(key = "bottom-anchor") {
                    Spacer(Modifier.height(1.dp))
                }
            }
        }
    }
}

@Composable
private fun ChatTopBar(
    conversation: Conversation,
    onBack: () -> Unit,
) {
    Surface(color = PureWhite) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(start = 4.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = CharcoalInk,
                    )
                }
                InitialsAvatar(
                    initials = conversation.initials,
                    size = 40.dp,
                    online = conversation.online,
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = conversation.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = CharcoalInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(presenceDotColor(conversation.presence)),
                        )
                        Text(
                            text = conversation.presenceDetail,
                            style = MaterialTheme.typography.labelSmall,
                            color = SecondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = HairlineDivider)
        }
    }
}

private fun presenceDotColor(presence: Presence) = when (presence) {
    Presence.ONLINE -> EmeraldGreen
    Presence.OFFLINE, Presence.SMS_ONLY -> CharcoalInk.copy(alpha = 0.35f)
}

private fun routeHint(
    conversation: Conversation,
    route: ChatRoute,
    internetAvailable: Boolean,
    fallbackToSms: Boolean,
    sim: SimSlot,
): String = when (route) {
    ChatRoute.HOMING_ONLINE -> "Homing Online · free over Wi-Fi or data"
    ChatRoute.SMS -> when {
        conversation.mode == ChatMode.SMS_ONLY -> "SMS via ${sim.label} ${sim.carrier} · SMS Only is on"
        !internetAvailable && fallbackToSms -> "No internet · falling back to SMS via ${sim.label}"
        else -> "${conversation.name} is not on Homing · sending SMS via ${sim.label}"
    }
    ChatRoute.QUEUED -> when (conversation.mode) {
        ChatMode.DATA_ONLY ->
            if (!internetAvailable) "Data Only · queued until you're back online"
            else "Data Only · queued until ${conversation.name} can receive it"
        else -> "SMS fallback is off · queued until delivery"
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF, widthDp = 360, heightDp = 780)
@Composable
private fun ChatThreadScreenPreview() {
    HomingTheme {
        ChatThreadScreen(
            conversation = remember { sampleConversations()[0] },
            internetAvailable = true,
            fallbackToSms = true,
            activeSim = SimSlot.SIM_1,
            typing = false,
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onModeChange = {},
            onSend = {},
            onSendQueuedAsSms = {},
        )
    }
}
