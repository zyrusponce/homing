package com.homing.messenger.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.homing.messenger.model.ChatMode
import com.homing.messenger.ui.theme.BrightMint
import com.homing.messenger.ui.theme.CharcoalInk
import com.homing.messenger.ui.theme.EmeraldGreen
import com.homing.messenger.ui.theme.HairlineDivider
import com.homing.messenger.ui.theme.PureWhite
import com.homing.messenger.ui.theme.SecondaryText
import com.homing.messenger.ui.theme.TrackBg

/**
 * Per-chat routing switch: Smart Auto / Data Only / SMS Only.
 * Indicator motion follows the sliding-pill pattern (damped, 180 ms) and stays under the 200 ms budget.
 */
@Composable
fun ChatModeToggle(
    selected: ChatMode,
    onSelect: (ChatMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val modes = ChatMode.entries
    val selectedIndex = modes.indexOf(selected)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(TrackBg)
            .border(1.dp, HairlineDivider, CircleShape)
            .padding(4.dp),
    ) {
        val segmentWidth = maxWidth / modes.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
            label = "modeIndicatorOffset",
        )
        val indicatorBorder by animateColorAsState(
            targetValue = when (selected) {
                ChatMode.SMART_AUTO -> BrightMint
                ChatMode.DATA_ONLY -> EmeraldGreen
                ChatMode.SMS_ONLY -> CharcoalInk
            },
            animationSpec = tween(durationMillis = 160),
            label = "modeIndicatorBorder",
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(PureWhite)
                .border(1.5.dp, indicatorBorder, CircleShape),
        )

        Row(modifier = Modifier.fillMaxSize().selectableGroup()) {
            modes.forEach { mode ->
                val isSelected = mode == selected
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { if (!isSelected) onSelect(mode) },
                        ),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (mode == ChatMode.SMART_AUTO) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) EmeraldGreen else EmeraldGreen.copy(alpha = 0.5f)),
                        )
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) CharcoalInk else SecondaryText,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/** Dot color that previews where the next message will go. */
fun routeDotColor(route: com.homing.messenger.model.ChatRoute): Color = when (route) {
    com.homing.messenger.model.ChatRoute.HOMING_ONLINE -> EmeraldGreen
    com.homing.messenger.model.ChatRoute.SMS -> CharcoalInk
    com.homing.messenger.model.ChatRoute.QUEUED -> EmeraldGreen.copy(alpha = 0.45f)
}
