package com.homing.messenger.ui.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homing.messenger.R
import com.homing.messenger.formatPhoneDigits
import com.homing.messenger.isPhoneValid
import com.homing.messenger.ui.components.PrimaryButton
import com.homing.messenger.ui.components.SecondaryButton
import com.homing.messenger.ui.theme.CharcoalInk
import com.homing.messenger.ui.theme.ComposerBorder
import com.homing.messenger.ui.theme.EmeraldGreen
import com.homing.messenger.ui.theme.HairlineDivider
import com.homing.messenger.ui.theme.HomingTheme
import com.homing.messenger.ui.theme.IncomingBubbleBg
import com.homing.messenger.ui.theme.PureWhite
import com.homing.messenger.ui.theme.SecondaryText
import kotlinx.coroutines.delay

private const val RESEND_SECONDS = 30

/** Formats digits as "917 555 0142" and maps a caret position counted in digits into that text. */
private fun phoneFieldValue(digits: String, digitCursor: Int): TextFieldValue {
    val formatted = formatPhoneDigits(digits)
    var digitsSeen = 0
    var index = 0
    while (index < formatted.length && digitsSeen < digitCursor) {
        if (formatted[index].isDigit()) digitsSeen++
        index++
    }
    return TextFieldValue(formatted, TextRange(index.coerceIn(0, formatted.length)))
}

@Composable
private fun BrandHeader(height: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.img_homing_brand),
        contentDescription = "Homing logo",
        modifier = modifier.height(height),
        contentScale = ContentScale.Fit,
    )
}

/** Step 1: PH mobile number entry (+63). */
@Composable
fun PhoneEntryScreen(
    phoneDigits: String,
    onPhoneChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val valid = isPhoneValid(phoneDigits)
    var showError by rememberSaveable { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val fieldShape = RoundedCornerShape(16.dp)
    // TextFieldValue keeps the caret stable while spaces are inserted between digit groups.
    var fieldValue by remember {
        val initial = formatPhoneDigits(phoneDigits)
        mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
    }
    val borderColor = when {
        focused -> EmeraldGreen
        showError && !valid -> CharcoalInk
        else -> ComposerBorder
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PureWhite)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(20.dp))
        BrandHeader(height = 132.dp)
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Enter your mobile number",
            style = MaterialTheme.typography.headlineSmall,
            color = CharcoalInk,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Homing uses this number for your account. Friends on Homing chat for free; everyone else gets your message by SMS.",
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(28.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(fieldShape)
                .background(PureWhite)
                .border(if (focused) 1.5.dp else 1.dp, borderColor, fieldShape)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "+63",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = CharcoalInk,
            )
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(HairlineDivider),
            )
            Spacer(Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (fieldValue.text.isEmpty()) {
                    Text(
                        text = "917 555 0142",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SecondaryText,
                        maxLines = 1,
                    )
                }
                BasicTextField(
                    value = fieldValue,
                    onValueChange = { newValue ->
                        val raw = newValue.text
                        val digits = raw.filter { it.isDigit() }.take(10)
                        val cursor = newValue.selection.start.coerceIn(0, raw.length)
                        val digitsBeforeCursor = raw.take(cursor).count { it.isDigit() }.coerceAtMost(digits.length)
                        fieldValue = phoneFieldValue(digits, digitsBeforeCursor)
                        onPhoneChange(digits)
                        if (showError && isPhoneValid(digits)) showError = false
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = CharcoalInk),
                    cursorBrush = SolidColor(EmeraldGreen),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (valid) {
                                keyboard?.hide()
                                onSubmit()
                            } else {
                                showError = true
                            }
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                        .semantics { contentDescription = "Mobile number" },
                )
            }
        }

        if (showError && !valid) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = CharcoalInk,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Enter a valid 10-digit number, like 917 555 0142.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CharcoalInk,
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        PrimaryButton(
            text = "Send code",
            onClick = {
                keyboard?.hide()
                onSubmit()
            },
            enabled = valid,
        )
        Spacer(Modifier.height(16.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = SecondaryText,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "We send a 6-digit code by SMS to confirm it's you.",
                style = MaterialTheme.typography.labelSmall,
                color = SecondaryText,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** Step 2: 6-digit OTP entry. Any 6 digits pass in this preview build. */
@Composable
fun OtpScreen(
    phoneDigits: String,
    onVerified: (String) -> Unit,
    onChangeNumber: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var code by rememberSaveable { mutableStateOf("") }
    var secondsLeft by rememberSaveable { mutableIntStateOf(RESEND_SECONDS) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(secondsLeft) {
        if (secondsLeft > 0) {
            delay(1000)
            secondsLeft -= 1
        }
    }
    LaunchedEffect(Unit) {
        delay(250)
        focusRequester.requestFocus()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PureWhite)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            IconButton(
                onClick = onChangeNumber,
                modifier = Modifier
                    .offset(x = (-12).dp)
                    .size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Change number",
                    tint = CharcoalInk,
                )
            }
        }
        BrandHeader(height = 92.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Verify your number",
            style = MaterialTheme.typography.headlineSmall,
            color = CharcoalInk,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Enter the 6-digit code we sent by SMS to +63 ${formatPhoneDigits(phoneDigits)}.",
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryText,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .focusRequester(focusRequester),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(6) { index ->
                    val filled = index < code.length
                    val active = index == code.length
                    val shape = RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(shape)
                            .background(if (filled) IncomingBubbleBg else PureWhite)
                            .border(
                                width = if (active) 1.5.dp else 1.dp,
                                color = when {
                                    active -> EmeraldGreen
                                    filled -> CharcoalInk.copy(alpha = 0.25f)
                                    else -> ComposerBorder
                                },
                                shape = shape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (filled) {
                            Text(
                                text = code[index].toString(),
                                style = MaterialTheme.typography.headlineSmall,
                                color = CharcoalInk,
                            )
                        }
                    }
                }
            }
            BasicTextField(
                value = code,
                onValueChange = { raw -> code = raw.filter { it.isDigit() }.take(6) },
                singleLine = true,
                textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
                cursorBrush = SolidColor(Color.Transparent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (code.length == 6) {
                            keyboard?.hide()
                            onVerified(code)
                        }
                    },
                ),
                modifier = Modifier
                    .matchParentSize()
                    .semantics { contentDescription = "6-digit verification code" },
            )
        }

        Spacer(Modifier.height(12.dp))
        Box(modifier = Modifier.height(48.dp), contentAlignment = Alignment.Center) {
            if (secondsLeft > 0) {
                Text(
                    text = "Resend code in 0:${secondsLeft.toString().padStart(2, '0')}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText,
                )
            } else {
                SecondaryButton(
                    text = "Resend code",
                    onClick = {
                        secondsLeft = RESEND_SECONDS
                        focusRequester.requestFocus()
                    },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        PrimaryButton(
            text = "Verify code",
            onClick = {
                keyboard?.hide()
                onVerified(code)
            },
            enabled = code.length == 6,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Preview build: enter any 6 digits to continue.",
            style = MaterialTheme.typography.labelSmall,
            color = SecondaryText,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
    }
}

/** Step 3: explain and request the default SMS role. */
@Composable
fun DefaultSmsRoleScreen(
    defaultSmsGranted: Boolean,
    roleAvailable: Boolean,
    onRequestDefaultSms: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PureWhite)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        BrandHeader(height = 96.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Make Homing your SMS app",
            style = MaterialTheme.typography.headlineSmall,
            color = CharcoalInk,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "OTPs, bank alerts, and load promos still arrive by SMS. As your default SMS app, Homing keeps them in one inbox and can fall back to SMS when data is not available.",
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryText,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))

        Column(
            modifier = Modifier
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
                            defaultSmsGranted -> "Homing handles your SMS."
                            !roleAvailable -> "This device does not offer the SMS role. You can continue and set it later in Settings."
                            else -> "Not set yet · OTPs and alerts stay in your other SMS app."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText,
                    )
                }
                if (defaultSmsGranted) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Default SMS app is set",
                        tint = EmeraldGreen,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        if (defaultSmsGranted || !roleAvailable) {
            PrimaryButton(
                text = "Continue to Homing",
                onClick = onContinue,
            )
        } else {
            PrimaryButton(
                text = "Set as default SMS app",
                onClick = onRequestDefaultSms,
            )
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = "Not now",
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = SecondaryText,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "Homing only reads and sends SMS through your SIM. Your messages stay on this phone.",
                style = MaterialTheme.typography.labelSmall,
                color = SecondaryText,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF, widthDp = 360, heightDp = 740)
@Composable
private fun PhoneEntryPreview() {
    HomingTheme {
        PhoneEntryScreen(phoneDigits = "9175550142", onPhoneChange = {}, onSubmit = {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF, widthDp = 360, heightDp = 740)
@Composable
private fun RoleScreenPreview() {
    HomingTheme {
        DefaultSmsRoleScreen(
            defaultSmsGranted = false,
            roleAvailable = true,
            onRequestDefaultSms = {},
            onContinue = {},
        )
    }
}
