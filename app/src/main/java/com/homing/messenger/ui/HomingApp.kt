package com.homing.messenger.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.homing.messenger.HomingUiState
import com.homing.messenger.HomingViewModel
import com.homing.messenger.model.OnboardingStage
import com.homing.messenger.ui.chat.ChatThreadScreen
import com.homing.messenger.ui.inbox.InboxScreen
import com.homing.messenger.ui.inbox.NewChatSheet
import com.homing.messenger.ui.onboarding.DefaultSmsRoleScreen
import com.homing.messenger.ui.onboarding.OtpScreen
import com.homing.messenger.ui.onboarding.PhoneEntryScreen
import com.homing.messenger.ui.settings.SettingsSheet
import com.homing.messenger.ui.splash.LaunchSplash
import com.homing.messenger.ui.splash.SPLASH_EXIT_MS
import com.homing.messenger.ui.theme.PureWhite
import com.homing.messenger.util.defaultSmsRequestIntent
import com.homing.messenger.util.isDefaultSmsApp

private const val TRANSITION_MS = 180

@Composable
fun HomingApp(viewModel: HomingViewModel) {
    val state = viewModel.uiState
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val roleIntent = remember(context) { defaultSmsRequestIntent(context) }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.setDefaultSmsGranted(isDefaultSmsApp(context))
    }
    val requestDefaultSms: () -> Unit = { roleIntent?.let(roleLauncher::launch) }

    // Ask for SMS fallback and notification permission once the live app opens.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { }
    var askedRuntimePermissions by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.stage, state.liveMode) {
        if (state.stage != null || !state.liveMode || askedRuntimePermissions) return@LaunchedEffect
        askedRuntimePermissions = true
        val missing = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.SEND_SMS)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (missing.isNotEmpty()) permissionLauncher.launch(missing.toTypedArray())
    }

    // The launch splash plays once per app start and is skipped after configuration changes.
    var splashVisible by rememberSaveable { mutableStateOf(true) }
    // Refresh the SMS role status whenever the user comes back to Homing.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.setDefaultSmsGranted(isDefaultSmsApp(context))
                viewModel.onAppResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.notice) {
        val notice = state.notice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(notice)
        viewModel.consumeNotice()
    }

    BackHandler(enabled = !state.showSettings && state.openChatId != null) {
        viewModel.closeChat()
    }
    BackHandler(enabled = !state.showSettings && state.stage == OnboardingStage.OTP) {
        viewModel.otpBack()
    }

    Box(modifier = Modifier.fillMaxSize().background(PureWhite)) {
        AnimatedContent(
            targetState = state.stage,
            transitionSpec = {
                fadeIn(tween(TRANSITION_MS)) togetherWith fadeOut(tween(140))
            },
            label = "OnboardingStage",
        ) { stage ->
            when (stage) {
                OnboardingStage.PHONE -> PhoneEntryScreen(
                    phoneDigits = state.phoneDigits,
                    onPhoneChange = viewModel::updatePhoneInput,
                    onSubmit = viewModel::submitPhone,
                )
                OnboardingStage.OTP -> OtpScreen(
                    phoneDigits = state.phoneDigits,
                    onVerified = viewModel::verifyOtp,
                    onChangeNumber = viewModel::otpBack,
                )
                OnboardingStage.ROLE -> DefaultSmsRoleScreen(
                    defaultSmsGranted = state.defaultSmsGranted,
                    roleAvailable = roleIntent != null,
                    onRequestDefaultSms = requestDefaultSms,
                    onContinue = viewModel::finishOnboarding,
                )
                null -> MainContent(
                    state = state,
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState,
                )
            }
        }

        if (state.showSettings) {
            SettingsSheet(
                activeSim = state.activeSim,
                internetAvailable = state.internetAvailable,
                fallbackToSms = state.fallbackToSms,
                defaultSmsGranted = state.defaultSmsGranted,
                roleAvailable = roleIntent != null,
                liveMode = state.liveMode,
                onSelectSim = viewModel::setActiveSim,
                onInternetChange = viewModel::setInternetAvailable,
                onFallbackChange = viewModel::setFallbackToSms,
                onRequestDefaultSms = requestDefaultSms,
                onDismiss = viewModel::closeSettings,
            )
        }

        if (state.showNewChat) {
            NewChatSheet(
                onStart = viewModel::startChat,
                onDismiss = viewModel::closeNewChat,
            )
        }

        AnimatedVisibility(
            visible = splashVisible,
            exit = fadeOut(animationSpec = tween(durationMillis = SPLASH_EXIT_MS)),
        ) {
            LaunchSplash(
                modifier = Modifier.pointerInput(Unit) { detectTapGestures(onTap = {}) },
                onFinished = { splashVisible = false },
            )
        }
    }
}

@Composable
private fun MainContent(
    state: HomingUiState,
    viewModel: HomingViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val openConversation = state.openChatId?.let { id ->
        state.conversations.firstOrNull { it.id == id }
    }
    AnimatedContent(
        targetState = openConversation,
        contentKey = { it?.id },
        transitionSpec = {
            val enter = slideInHorizontally(
                animationSpec = tween(TRANSITION_MS, easing = FastOutSlowInEasing),
                initialOffsetX = { width -> if (targetState != null) width / 6 else -width / 6 },
            ) + fadeIn(tween(TRANSITION_MS))
            enter togetherWith fadeOut(tween(140))
        },
        label = "InboxOrChat",
    ) { conversation ->
        if (conversation == null) {
            InboxScreen(
                conversations = state.conversations,
                internetAvailable = state.internetAvailable,
                activeSim = state.activeSim,
                snackbarHostState = snackbarHostState,
                onOpenConversation = viewModel::openChat,
                onOpenSettings = viewModel::openSettings,
                onNewChat = if (state.liveMode) viewModel::openNewChat else null,
            )
        } else {
            ChatThreadScreen(
                conversation = conversation,
                internetAvailable = state.internetAvailable,
                fallbackToSms = state.fallbackToSms,
                activeSim = state.activeSim,
                typing = state.typingConversationId == conversation.id,
                snackbarHostState = snackbarHostState,
                onBack = viewModel::closeChat,
                onModeChange = { mode -> viewModel.setChatMode(conversation.id, mode) },
                onSend = { text -> viewModel.sendMessage(conversation.id, text) },
                onSendQueuedAsSms = { messageId -> viewModel.sendQueuedAsSms(conversation.id, messageId) },
            )
        }
    }
}
