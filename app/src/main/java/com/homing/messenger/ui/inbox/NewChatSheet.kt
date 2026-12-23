package com.homing.messenger.ui.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.homing.messenger.data.PhoneHash
import com.homing.messenger.ui.components.PrimaryButton
import com.homing.messenger.ui.theme.CharcoalInk
import com.homing.messenger.ui.theme.ComposerBorder
import com.homing.messenger.ui.theme.EmeraldGreen
import com.homing.messenger.ui.theme.PureWhite
import com.homing.messenger.ui.theme.Scrim
import com.homing.messenger.ui.theme.SecondaryText

/** Bottom sheet to start a chat with a PH mobile number. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatSheet(
    onStart: (phone: String, name: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var phone by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var showError by rememberSaveable { mutableStateOf(false) }
    val valid = PhoneHash.normalizeE164(phone) != null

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
                .imePadding()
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
                        text = "New chat",
                        style = MaterialTheme.typography.headlineSmall,
                        color = CharcoalInk,
                    )
                    Text(
                        text = "Send to a PH mobile number on Homing or by SMS.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close new chat",
                        tint = CharcoalInk,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            SheetField(
                value = phone,
                onValueChange = { raw ->
                    phone = raw
                    if (showError && PhoneHash.normalizeE164(raw) != null) showError = false
                },
                label = "Mobile number",
                placeholder = "0917 555 0142",
                description = "Mobile number",
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            if (showError && !valid) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = CharcoalInk,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = "Enter a PH mobile number, like 0917 555 0142.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CharcoalInk,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            SheetField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = "Name (optional)",
                placeholder = "Juan Dela Cruz",
                description = "Contact name",
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
                modifier = Modifier.padding(horizontal = 20.dp),
                onDone = { if (valid) onStart(phone, name) else showError = true },
            )

            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                text = "Start chat",
                onClick = {
                    if (valid) onStart(phone, name) else showError = true
                },
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
    }
}

@Composable
private fun SheetField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    description: String,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
    onDone: () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = CharcoalInk,
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(shape)
                .background(PureWhite)
                .border(if (focused) 1.5.dp else 1.dp, if (focused) EmeraldGreen else ComposerBorder, shape)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = SecondaryText,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = CharcoalInk),
                cursorBrush = SolidColor(EmeraldGreen),
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboardType,
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = imeAction,
                ),
                keyboardActions = KeyboardActions(onDone = { onDone() }, onNext = { onDone() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = description },
            )
        }
    }
}
