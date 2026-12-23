package com.homing.messenger.ui.inbox

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.homing.messenger.R
import com.homing.messenger.data.sampleConversations
import com.homing.messenger.model.Conversation
import com.homing.messenger.model.ConversationKind
import com.homing.messenger.model.Filter
import com.homing.messenger.model.SimSlot
import com.homing.messenger.ui.components.ConversationListItem
import com.homing.messenger.ui.components.HomingSnackbarHost
import com.homing.messenger.ui.components.PrimaryButton
import com.homing.messenger.ui.theme.CharcoalInk
import com.homing.messenger.ui.theme.EmeraldGreen
import com.homing.messenger.ui.theme.HairlineDivider
import com.homing.messenger.ui.theme.HomingTheme
import com.homing.messenger.ui.theme.MintSoftTint
import com.homing.messenger.ui.theme.PureWhite
import com.homing.messenger.ui.theme.SecondaryText
import com.homing.messenger.ui.theme.TrackBg
import java.time.LocalDateTime

/** Unified Inbox: search, category filters, and the conversation list. */
@Composable
fun InboxScreen(
    conversations: List<Conversation>,
    internetAvailable: Boolean,
    activeSim: SimSlot,
    snackbarHostState: SnackbarHostState,
    onOpenConversation: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onNewChat: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }

    val sorted = remember(conversations) {
        conversations.sortedByDescending { it.lastMessage?.sentAt ?: LocalDateTime.MIN }
    }
    val visible = remember(sorted, filter, query) {
        val q = query.trim().lowercase()
        sorted.filter { conversation ->
            val matchesFilter = when (filter) {
                Filter.ALL -> true
                Filter.PERSONAL -> conversation.kind == ConversationKind.PERSONAL
                Filter.OTPS -> conversation.kind == ConversationKind.OTP
                Filter.UNREAD -> conversation.unreadCount > 0
            }
            matchesFilter && (
                q.isEmpty() ||
                    conversation.name.lowercase().contains(q) ||
                    conversation.phoneNumber.contains(q) ||
                    conversation.messages.any { it.text.lowercase().contains(q) }
                )
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = PureWhite,
        snackbarHost = { HomingSnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
        ) {
            InboxHeader(
                internetAvailable = internetAvailable,
                activeSim = activeSim,
                onOpenSettings = onOpenSettings,
                onNewChat = onNewChat,
            )
            SearchField(
                query = query,
                onQueryChange = { query = it },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 2.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Filter.entries.forEach { item ->
                    FilterPill(
                        label = item.label,
                        selected = item == filter,
                        onClick = { filter = item },
                    )
                }
            }

            if (visible.isEmpty()) {
                EmptyInbox(
                    filter = filter,
                    query = query,
                    onNewChat = onNewChat,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                ) {
                    itemsIndexed(visible, key = { _, item -> item.id }) { index, conversation ->
                        ConversationListItem(
                            conversation = conversation,
                            onClick = { onOpenConversation(conversation.id) },
                        )
                        if (index < visible.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 76.dp, end = 16.dp),
                                thickness = 1.dp,
                                color = HairlineDivider,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxHeader(
    internetAvailable: Boolean,
    activeSim: SimSlot,
    onOpenSettings: () -> Unit,
    onNewChat: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.img_homing_emblem),
            contentDescription = "Homing logo",
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Homing",
                style = MaterialTheme.typography.headlineSmall,
                color = CharcoalInk,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (internetAvailable) EmeraldGreen else CharcoalInk.copy(alpha = 0.35f)),
                )
                Text(
                    text = "${if (internetAvailable) "Connected" else "Offline"} · SMS via ${activeSim.label} ${activeSim.carrier}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onNewChat != null) {
            IconButton(onClick = onNewChat, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Rounded.AddComment,
                    contentDescription = "New chat",
                    tint = CharcoalInk,
                )
            }
        }
        IconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Settings",
                tint = CharcoalInk,
            )
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(TrackBg)
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = SecondaryText,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = "Search messages",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SecondaryText,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = CharcoalInk),
                cursorBrush = SolidColor(EmeraldGreen),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Search messages" },
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = SecondaryText,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height(36.dp)
                .clip(CircleShape)
                .background(if (selected) MintSoftTint else PureWhite)
                .border(1.dp, if (selected) EmeraldGreen else HairlineDivider, CircleShape)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) CharcoalInk else SecondaryText,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun EmptyInbox(
    filter: Filter,
    query: String,
    onNewChat: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val icon: ImageVector
    val title: String
    val body: String
    when {
        query.isNotBlank() -> {
            icon = Icons.Rounded.SearchOff
            title = "No messages found"
            body = "Try a different name, number, or keyword."
        }
        filter == Filter.UNREAD -> {
            icon = Icons.Rounded.DoneAll
            title = "You're all caught up"
            body = "No unread conversations right now."
        }
        filter == Filter.OTPS -> {
            icon = Icons.Rounded.Sms
            title = "No OTP messages yet"
            body = "Verification codes from banks and apps will appear here."
        }
        filter == Filter.PERSONAL -> {
            icon = Icons.Rounded.ChatBubbleOutline
            title = "No personal chats yet"
            body = "Messages with friends and family will appear here."
        }
        else -> {
            icon = Icons.Rounded.ChatBubbleOutline
            title = "No messages yet"
            body = "Start a conversation and it will show up here."
        }
    }
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CharcoalInk.copy(alpha = 0.28f),
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = CharcoalInk,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryText,
            textAlign = TextAlign.Center,
        )
        if (onNewChat != null && filter == Filter.ALL && query.isBlank()) {
            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                text = "New chat",
                onClick = onNewChat,
                modifier = Modifier.widthIn(max = 220.dp),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF, widthDp = 360, heightDp = 740)
@Composable
private fun InboxScreenPreview() {
    HomingTheme {
        InboxScreen(
            conversations = remember { sampleConversations() },
            internetAvailable = true,
            activeSim = SimSlot.SIM_1,
            snackbarHostState = remember { SnackbarHostState() },
            onOpenConversation = {},
            onOpenSettings = {},
        )
    }
}
