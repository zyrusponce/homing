package com.homing.messenger.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.selection.toggleable
import com.homing.messenger.model.SimSlot
import com.homing.messenger.ui.components.PrimaryButton
import com.homing.messenger.ui.components.homingSwitchColors
import com.homing.messenger.ui.theme.CharcoalInk
import com.homing.messenger.ui.theme.EmeraldGreen
import com.homing.messenger.ui.theme.HairlineDivider
import com.homing.messenger.ui.theme.IncomingBubbleBg
import com.homing.messenger.ui.theme.PureWhite
import com.homing.messenger.ui.theme.Scrim
import com.homing.messenger.ui.theme.SecondaryText

/** Settings / SIM info bottom sheet: default SMS app, SIM choice, and fallback preferences. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    activeSim: SimSlot,
    internetAvailable: Boolean,
    fallbackToSms: Boolean,
    defaultSmsGranted: Boolean,
    roleAvailable: Boolean,
    liveMode: Boolean = false,
    onSelectSim: (SimSlot) -> Unit,
    onInternetChange: (Boolean) -> Unit,
    onFallbackChange: (Boolean) -> Unit,
    onRequestDefaultSms: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureWhite,
        contentColor = CharcoalInk,
        scrimColor = Scrim,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(CharcoalInk.copy(alpha = 0.22f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineSmall,
                        color = CharcoalInk,
                    )
                    Text(
                        text = "SIM, fallback, and default SMS app",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close settings",
                        tint = CharcoalInk,
                    )
                }
            }

            SectionTitle("Default SMS app")
            DefaultSmsCard(
                granted = defaultSmsGranted,
                roleAvailable = roleAvailable,
                onRequestDefaultSms = onRequestDefaultSms,
            )

            SectionTitle("Send SMS from")
            SimSlot.entries.forEach { sim ->
                SimOptionRow(
                    sim = sim,
                    selected = sim == activeSim,
                    onSelect = { onSelectSim(sim) },
                )
            }

            SectionTitle("Fallback")
            ToggleRow(
                title = "Fall back to SMS automatically",
                description = "When a Homing contact is offline, send the message by SMS instead of waiting.",
                checked = fallbackToSms,
                onCheckedChange = onFallbackChange,
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 20.dp),
                thickness = 1.dp,
                color = HairlineDivider,
            )
            ToggleRow(
                title = "Internet connection",
                description = "Turn this off to simulate being offline and see how Homing queues messages.",
                checked = internetAvailable,
                onCheckedChange = onInternetChange,
            )

            Spacer(Modifier.height(20.dp))
            Text(
                text = if (liveMode) {
                    "Homing 0.1.0 · com.homing.messenger\nOnline messages go through Homing. SMS fallback uses your SIM."
                } else {
                    "Homing 0.1.0 · com.homing.messenger\nFront-end preview: messages stay on this screen and no SMS is sent."
                },
                style = MaterialTheme.typography.labelSmall,
                color = SecondaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
        ),
        color = SecondaryText,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun DefaultSmsCard(
    granted: Boolean,
    roleAvailable: Boolean,
    onRequestDefaultSms: () -> Unit,
) {
    Column(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(IncomingBubbleBg)
            .padding(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(PureWhite),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sms,
                    contentDescription = null,
                    tint = CharcoalInk,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Default SMS app",
                    style = MaterialTheme.typography.titleMedium,
                    color = CharcoalInk,
                )
                Text(
                    text = when {
                        granted -> "Homing handles your SMS."
                        !roleAvailable -> "Not available on this device."
                        else -> "OTPs and alerts stay in your other SMS app until you switch."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText,
                )
            }
            if (granted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Default SMS app is set",
                    tint = EmeraldGreen,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        if (!granted && roleAvailable) {
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = "Set Homing as default",
                onClick = onRequestDefaultSms,
            )
        }
    }
}

@Composable
private fun SimOptionRow(
    sim: SimSlot,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = EmeraldGreen,
                unselectedColor = CharcoalInk.copy(alpha = 0.35f),
            ),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "${sim.label} · ${sim.carrier}",
            style = MaterialTheme.typography.titleMedium,
            color = CharcoalInk,
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = CharcoalInk,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = SecondaryText,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = homingSwitchColors(),
            modifier = Modifier.semantics { contentDescription = title },
        )
    }
}
