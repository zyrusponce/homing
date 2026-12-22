package com.homing.messenger.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homing.messenger.model.ChatRoute
import com.homing.messenger.model.Conversation
import com.homing.messenger.model.Presence
import com.homing.messenger.ui.theme.CharcoalInk
import com.homing.messenger.ui.theme.EmeraldGreen
import com.homing.messenger.ui.theme.PureWhite
import com.homing.messenger.ui.theme.SecondaryText
import com.homing.messenger.util.formatInboxTime
import java.time.LocalDateTime

/** One row in the Unified Inbox: avatar, name, preview, time, and unread badge or SMS tag. */
@Composable
fun ConversationListItem(
    conversation: Conversation,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    now: LocalDateTime = LocalDateTime.now(),
) {
    val last = conversation.lastMessage
    val preview = when {
        last == null -> ""
        last.fromMe -> "You: ${last.text}"
        else -> last.text
    }
    val hasUnread = conversation.unreadCount > 0
    val showSmsTag = !hasUnread && (conversation.presence == Presence.SMS_ONLY || last?.route == ChatRoute.SMS)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InitialsAvatar(
            initials = conversation.initials,
            size = 48.dp,
            online = conversation.online,
        )
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = conversation.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = CharcoalInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = last?.let { formatInboxTime(it.sentAt, now) } ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryText,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hasUnread) CharcoalInk else SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (hasUnread) {
                    Spacer(Modifier.width(8.dp))
                    UnreadBadge(count = conversation.unreadCount)
                } else if (showSmsTag) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "SMS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp,
                        ),
                        color = SecondaryText,
                    )
                }
            }
        }
    }
}

@Composable
private fun UnreadBadge(count: Int) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
            .clip(CircleShape)
            .background(EmeraldGreen)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.sp,
            ),
            color = PureWhite,
        )
    }
}
