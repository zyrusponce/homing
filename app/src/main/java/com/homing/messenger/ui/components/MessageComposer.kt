package com.homing.messenger.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homing.messenger.model.ChatMode
import com.homing.messenger.model.ChatRoute
import com.homing.messenger.ui.theme.CharcoalInk
import com.homing.messenger.ui.theme.ComposerBorder
import com.homing.messenger.ui.theme.DisabledContent
import com.homing.messenger.ui.theme.DisabledFill
import com.homing.messenger.ui.theme.EmeraldGreen
import com.homing.messenger.ui.theme.HairlineDivider
import com.homing.messenger.ui.theme.OfflineQueueBg
import com.homing.messenger.ui.theme.PureWhite
import com.homing.messenger.ui.theme.SecondaryText

/**
 * Message input bar with a route-aware send button and a mode dropdown inside the text field.
 * The [route] is the route the next message will take; [routeHint] explains it in one line.
 */
@Composable
fun MessageComposer(
    value: String,
    onValueChange: (String) -> Unit,
    route: ChatRoute,
    routeHint: String,
    mode: ChatMode,
    onModeChange: (ChatMode) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val placeholder = when (route) {
        ChatRoute.SMS -> "Text message (SMS)…"
        ChatRoute.HOMING_ONLINE, ChatRoute.QUEUED -> "Homing message…"
    }

    Surface(color = PureWhite, modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = HairlineDivider)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(routeDotColor(route)),
                )
                Text(
                    text = routeHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                ComposerTextField(
                    value = value,
                    onValueChange = onValueChange,
                    placeholder = placeholder,
                    mode = mode,
                    onModeChange = onModeChange,
                    onSend = onSend,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                SendButton(
                    route = route,
                    enabled = value.isNotBlank(),
                    onClick = onSend,
                )
            }
        }
    }
}

@Composable
private fun ComposerTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    mode: ChatMode,
    onModeChange: (ChatMode) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(24.dp)
    val borderColor = if (focused) EmeraldGreen else ComposerBorder
    val borderWidth = if (focused) 1.5.dp else 1.dp

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.onFocusChanged { focused = it.isFocused },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = CharcoalInk),
        cursorBrush = SolidColor(EmeraldGreen),
        maxLines = 5,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Send,
        ),
        keyboardActions = KeyboardActions(onSend = { if (value.isNotBlank()) onSend() }),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .background(PureWhite)
                    .border(borderWidth, borderColor, shape)
                    .padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModeDropdown(mode = mode, onModeChange = onModeChange)
                Box(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .width(1.dp)
                        .height(20.dp)
                        .background(HairlineDivider),
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = SecondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            }
        },
    )
}

@Composable
private fun ModeDropdown(
    mode: ChatMode,
    onModeChange: (ChatMode) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(role = Role.DropdownList, onClickLabel = "Change message mode") { expanded = true }
                .semantics { contentDescription = "Message mode: ${mode.label}" }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = mode.label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, lineHeight = 16.sp),
                color = CharcoalInk,
                maxLines = 1,
                softWrap = false,
            )
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = SecondaryText,
                modifier = Modifier.size(18.dp),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = PureWhite,
            shape = RoundedCornerShape(12.dp),
            shadowElevation = 4.dp,
        ) {
            ChatMode.entries.forEach { option ->
                val isSelected = option == mode
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = CharcoalInk,
                            )
                            Text(
                                text = modeDescription(option),
                                style = MaterialTheme.typography.labelSmall,
                                color = SecondaryText,
                            )
                        }
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = EmeraldGreen,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        if (!isSelected) onModeChange(option)
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

private fun modeDescription(mode: ChatMode): String = when (mode) {
    ChatMode.SMART_AUTO -> "Homing first, SMS as fallback"
    ChatMode.DATA_ONLY -> "Homing only, queue when offline"
    ChatMode.SMS_ONLY -> "Always send as SMS"
}

/** Dot color that previews where the next message will go. */
fun routeDotColor(route: ChatRoute): Color = when (route) {
    ChatRoute.HOMING_ONLINE -> EmeraldGreen
    ChatRoute.SMS -> CharcoalInk
    ChatRoute.QUEUED -> EmeraldGreen.copy(alpha = 0.45f)
}

@Composable
private fun SendButton(
    route: ChatRoute,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val background = when {
        !enabled -> DisabledFill
        route == ChatRoute.HOMING_ONLINE -> EmeraldGreen
        route == ChatRoute.SMS -> CharcoalInk
        else -> OfflineQueueBg
    }
    val iconTint: Color = when {
        !enabled -> DisabledContent
        route == ChatRoute.QUEUED -> CharcoalInk
        else -> PureWhite
    }
    val description = when (route) {
        ChatRoute.HOMING_ONLINE -> "Send over Homing"
        ChatRoute.SMS -> "Send as SMS"
        ChatRoute.QUEUED -> "Queue message"
    }

    Box(modifier = Modifier.size(48.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(CircleShape)
                .background(background)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (route == ChatRoute.QUEUED) Icons.Rounded.Schedule else Icons.AutoMirrored.Rounded.Send,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp),
            )
        }
        if (enabled && route == ChatRoute.SMS) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-3).dp)
                    .clip(CircleShape)
                    .background(PureWhite)
                    .border(1.dp, CharcoalInk, CircleShape)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(
                    text = "SMS",
                    style = TextStyle(
                        fontSize = 8.sp,
                        lineHeight = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp,
                    ),
                    color = CharcoalInk,
                )
            }
        }
    }
}
