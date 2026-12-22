package com.homing.messenger.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homing.messenger.model.ChatRoute
import com.homing.messenger.model.Message
import com.homing.messenger.ui.theme.BrightMint
import com.homing.messenger.ui.theme.CharcoalInk
import com.homing.messenger.ui.theme.ComposerBorder
import com.homing.messenger.ui.theme.EmeraldGreen
import com.homing.messenger.ui.theme.IncomingBubbleBg
import com.homing.messenger.ui.theme.MintSoftTint
import com.homing.messenger.ui.theme.OfflineQueueBg
import com.homing.messenger.ui.theme.OnEmeraldMeta
import com.homing.messenger.ui.theme.PureWhite
import com.homing.messenger.ui.theme.SecondaryText
import com.homing.messenger.util.formatMessageTime

/**
 * One chat bubble. Visual style is driven by the route:
 * Homing Online (emerald), SMS fallback (white + charcoal outline), queued (soft emerald), incoming (neutral).
 */
@Composable
fun MessageBubble(
    message: Message,
    isLastInGroup: Boolean,
    maxBubbleWidth: Dp,
    onSendAsSms: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fromMe = message.fromMe
    val isOnline = fromMe && message.route == ChatRoute.HOMING_ONLINE
    val isSms = fromMe && message.route == ChatRoute.SMS
    val isQueued = fromMe && message.route == ChatRoute.QUEUED
    val incomingOnline = !fromMe && message.route == ChatRoute.HOMING_ONLINE

    val bubbleColor = when {
        isOnline -> EmeraldGreen
        isSms -> PureWhite
        isQueued -> OfflineQueueBg
        else -> IncomingBubbleBg
    }
    val textColor = if (isOnline) PureWhite else CharcoalInk
    val metaColor = if (isOnline) OnEmeraldMeta else SecondaryText
    val shape = bubbleShape(fromMe = fromMe, isLastInGroup = isLastInGroup)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (fromMe) Alignment.End else Alignment.Start,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = maxBubbleWidth)
                .clip(shape)
                .background(bubbleColor)
                .then(if (isSms) Modifier.border(1.5.dp, CharcoalInk, shape) else Modifier)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
            )
            Row(
                modifier = Modifier.align(Alignment.End).padding(top = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = formatMessageTime(message.sentAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = metaColor,
                )
                when {
                    isOnline -> Icon(
                        imageVector = Icons.Rounded.DoneAll,
                        contentDescription = "Delivered over Homing",
                        tint = metaColor,
                        modifier = Modifier.size(15.dp),
                    )
                    isSms -> {
                        Text(
                            text = "SMS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.6.sp,
                            ),
                            color = metaColor,
                        )
                        Icon(
                            imageVector = Icons.Rounded.Done,
                            contentDescription = "Sent as SMS",
                            tint = metaColor,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    isQueued -> Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = "Queued",
                        tint = metaColor,
                        modifier = Modifier.size(13.dp),
                    )
                    incomingOnline -> Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(BrightMint)
                            .semantics { contentDescription = "Received over Homing" },
                    )
                }
            }
        }

        if (isQueued) {
            Spacer(Modifier.height(2.dp))
            SendAsSmsChip(onClick = onSendAsSms)
        }
    }
}

private fun bubbleShape(fromMe: Boolean, isLastInGroup: Boolean): RoundedCornerShape =
    if (fromMe) {
        RoundedCornerShape(
            topStart = 16.dp,
            topEnd = 16.dp,
            bottomEnd = if (isLastInGroup) 4.dp else 16.dp,
            bottomStart = 16.dp,
        )
    } else {
        RoundedCornerShape(
            topStart = 16.dp,
            topEnd = 16.dp,
            bottomEnd = 16.dp,
            bottomStart = if (isLastInGroup) 4.dp else 16.dp,
        )
    }

@Composable
private fun SendAsSmsChip(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(PureWhite)
            .border(1.dp, ComposerBorder, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Sms,
            contentDescription = null,
            tint = CharcoalInk,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = "Send as SMS",
            style = MaterialTheme.typography.labelLarge,
            color = CharcoalInk,
        )
    }
}

@Composable
fun DaySeparator(
    label: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(IncomingBubbleBg)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = SecondaryText,
            )
        }
    }
}

/** Incoming bubble with three pulsing dots, shown while a Homing contact is typing. */
@Composable
fun TypingIndicatorBubble(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "typing")
    val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 4.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(MintSoftTint)
            .border(1.dp, BrightMint, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics { contentDescription = "Typing…" },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { index ->
            val alpha by transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 520, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(index * 160),
                ),
                label = "typingDot$index",
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(CharcoalInk.copy(alpha = alpha)),
            )
        }
    }
}
