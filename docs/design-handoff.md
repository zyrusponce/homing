# Homing: SMS & Chat — Front-End Handoff

Material 3 Jetpack Compose front-end for `com.homing.messenger`.
This document maps the design system to the code in `app/src/main/java/com/homing/messenger/`.

---

## 1. Design System Tokens

**Files:** `ui/theme/Color.kt`, `ui/theme/Type.kt`, `ui/theme/Theme.kt`

| Token | Value | Used for |
| :--- | :--- | :--- |
| `CharcoalInk` | `#192325` | Text, icons, SMS bubble outline, SMS send button |
| `EmeraldGreen` | `#01B15A` | Primary CTA, Homing Online bubbles, unread badge, online dot |
| `BrightMint` | `#3DE691` | Smart Auto indicator border, typing bubble, incoming Homing dot |
| `PureWhite` | `#FFFFFF` | Backgrounds, sheets, text on emerald, SMS bubble fill |

Derived surfaces (all from the two base inks):

| Token | Value |
| :--- | :--- |
| `IncomingBubbleBg` | `CharcoalInk @ 6%` |
| `HairlineDivider` | `CharcoalInk @ 8%` |
| `SecondaryText` | `CharcoalInk @ 65%` |
| `OfflineQueueBg` | `EmeraldGreen @ 12%` |
| `MintSoftTint` | `BrightMint @ 15%` |
| `ComposerBorder` | `CharcoalInk @ 15%` |

Typography (`HomingTypography`, system Roboto):

| Style | Size / Line | Weight | Usage |
| :--- | :--- | :--- | :--- |
| `headlineSmall` | 20 / 26 sp | 600 | Screen titles (`Homing`, onboarding, Settings) |
| `titleMedium` | 16 / 22 sp | 600 | Contact names, row titles |
| `bodyLarge` | 15 / 21 sp | 400 | Bubbles, composer, search input |
| `bodyMedium` | 13 / 18 sp | 400 | Previews, supporting copy |
| `labelLarge` | 14 / 20 sp | 600 | Buttons, pills, mode toggle, chips |
| `labelSmall` | 11 / 14 sp | 500 | Timestamps, `SMS` / `Queued` labels, captions |

`HomingTheme` is a fixed light `MaterialTheme`: `primary = EmeraldGreen`, `surface = PureWhite`, `onSurface = CharcoalInk`, sheet containers white, scrim `CharcoalInk @ 32%`.

---

## 2. Screen Layout Specifications

### Unified Inbox (`ui/inbox/InboxScreen.kt`)

```text
+------------------------------------------+  status bar inset
| Homing                              [⚙]  |  header row, 16dp start / 48dp icon button
| ● Connected · SMS via SIM 1 Smart        |  labelSmall, 6dp status dot
|------------------------------------------|
| [ 🔍 Search messages                  ]  |  48dp capsule, CharcoalInk 6% fill, 16dp side margin
| [All] [Personal] [OTPs] [Unread]         |  48dp touch row, 36dp pills, 8dp gap
|------------------------------------------|
| (JD)  Juan Dela Cruz            12:04 PM |  row min 72dp, 12dp vertical pad, 16dp sides
| ●     Send mo na lang yung PDF…     (2)  |  48dp avatar + online dot, 12dp gap
|------------------------------------------|  1dp hairline, 76dp start inset
| (MA)  Maria Santos             9:12 AM   |
|       You: Oo Ma, mga 6 PM ako…     SMS  |
+------------------------------------------+
```

- Rows sort by latest message time. Search matches name, number, and message text. Filters: All, Personal, OTPs, Unread.
- Empty states exist for search, unread, OTPs, and personal filters.
- Searching or opening Settings does not lose inbox state (`rememberSaveable`).

### Chat Thread View (`ui/chat/ChatThreadScreen.kt`)

```text
+------------------------------------------+  status bar inset
| ←  (JD) Juan Dela Cruz                   |  60dp row, 40dp avatar, 48dp back target
|         ● Online on Homing               |  labelSmall + presence dot
| [ • Smart Auto | Data Only | SMS Only ]  |  48dp capsule track, 4dp inset, 16dp sides
|------------------------------------------|  1dp hairline
|                 [ Today ]                |  centered day chip, 12dp top / 10dp bottom
|  [ Incoming • Online ]                   |  CharcoalInk 6%, 16dp radius, 4dp tail
|  12:01 PM ●                              |  mint dot = received over Homing
|              [ Outgoing • Online ]       |  EmeraldGreen, white text, 12dp/8dp pad
|              12:02 PM ✓✓                 |
|              [ Outgoing • SMS ]          |  White + 1.5dp CharcoalInk outline
|              12:03 PM SMS ✓              |
|              [ Outgoing • Queued ]       |  EmeraldGreen 12%, clock icon
|              ( Send as SMS )             |  48dp outlined capsule chip
|------------------------------------------|
| ● Homing Online · free over Wi-Fi…       |  route hint, labelSmall
| [ Homing message…            ]  ( ➤ )    |  48dp min capsule input, 48dp send button
+------------------------------------------+  navigation bar + IME insets
```

- Bubbles: 78% max width of the screen, 16dp radius with a 4dp tail on the sender's last bubble in a group.
- Grouping: 12dp before a sender switch or day chip, 4dp between bubbles from the same sender.
- `ChatModeToggle` sits in the top bar under the contact row: sliding white indicator, 180ms tween; indicator border is BrightMint (Smart Auto), EmeraldGreen (Data Only), CharcoalInk (SMS Only).
- `MessageComposer` send button: EmeraldGreen + send icon (Homing Online), CharcoalInk + send icon + tiny `SMS` badge (SMS), EmeraldGreen 12% + clock (queued), CharcoalInk 8% + 38% icon (empty input).
- The route hint line states why a message will go by Homing, SMS, or queue.

### Onboarding (`ui/onboarding/OnboardingScreens.kt`)

1. **Phone number** — brand lockup, `+63` prefix field with 10-digit validation (`9XXXXXXXXX`), disabled `Send code` until valid, error row on invalid IME action.
2. **OTP** — six 48×56dp code boxes driven by one hidden numeric field, 30-second resend timer, `Verify code` enabled at 6 digits. Any 6 digits pass in this preview.
3. **Default SMS role** — states the SMS role purpose, live role status card, `Set as default SMS app` through `RoleManager.ROLE_SMS` (API 29+) or the SMS default intent (API 26–28), `Not now` secondary action, and a device fallback when the role is unavailable.

### Launch splash (`ui/splash/LaunchSplash.kt`)

```text
+------------------------------------------+
|                                          |
|              (soft mint pulse)           |
|                 [ emblem ]               |  168dp wide, scale 0.82 → 1, alpha 0 → 1 (480ms)
|                                          |
|                 homing                   |  wordmark 112dp wide, alpha 0 → 1, rises 12dp (+240ms)
|        Every message finds its way.      |  tagline, +440ms
+------------------------------------------+
```

- Shown once when the app opens for at least 1500ms, then fades out over 260ms into onboarding or the inbox.
- Uses only alpha, scale, and a small offset on two PNG layers cut from the logo; it skips after rotation, and Compose snaps it to the end state when system animations are off.
- Onboarding keeps the full logo lockup at the top of all three steps (`BrandHeader` in `OnboardingScreens.kt`).

### Settings Sheet (`ui/settings/SettingsSheet.kt`)

- `ModalBottomSheet`, white, 24dp top corners, `CharcoalInk @ 32%` scrim, 36×4dp drag handle.
- Sections: Default SMS app status card, SIM 1 / SIM 2 radio rows (56dp), fallback switch, internet connection switch (previews offline queue behavior), version footer.

---

## 3. Reusable Compose Components

| Component | File | Signature highlight |
| :--- | :--- | :--- |
| `ConversationListItem()` | `ui/components/ConversationListItem.kt` | `(conversation, onClick, modifier, now)` |
| `MessageBubble()` | `ui/components/MessageBubble.kt` | `(message, isLastInGroup, maxBubbleWidth, onSendAsSms, modifier)` |
| `DaySeparator()` / `TypingIndicatorBubble()` | `ui/components/MessageBubble.kt` | `(label)` / `(modifier)` |
| `ChatModeToggle()` | `ui/components/ChatModeToggle.kt` | `(selected, onSelect, modifier)` |
| `MessageComposer()` | `ui/components/MessageComposer.kt` | `(value, onValueChange, route, routeHint, onSend, modifier)` |
| `InitialsAvatar()` | `ui/components/Avatars.kt` | `(initials, size, modifier, online)` |
| `PrimaryButton()`, `SecondaryButton()`, `HomingSnackbarHost()` | `ui/components/HomingControls.kt` | shared brand controls |
| `buildChatRows()` | `ui/chat/ChatThreadScreen.kt` | groups messages into day and bubble rows |

Routing is a pure function, `resolveRoute(mode, contactOnline, internetAvailable, fallbackToSms)` in `model/Models.kt`:

| Mode | Contact online + internet | Contact offline or no internet |
| :--- | :--- | :--- |
| Smart Auto | Homing Online | SMS when fallback is on, else Queued |
| Data Only | Homing Online | Queued |
| SMS Only | SMS | SMS |

---

## 4. Full Preview Screen

`ChatThreadScreen()` in `ui/chat/ChatThreadScreen.kt` assembles the top bar, `ChatModeToggle`, `LazyColumn` of `MessageBubble` / `DaySeparator` / `TypingIndicatorBubble`, and `MessageComposer`, using the Filipino sample thread from `data/SampleData.kt` (Juan Dela Cruz):

- Incoming Homing Online — "Kumusta? Nasa school ka na ba?"
- Outgoing Homing Online — "Oo, dito na ako sa room. Ikaw?"
- Outgoing SMS fallback — "Sige, ingat ka. Text mo ako pagdating mo."
- Outgoing Offline Queue — "Nawalan ako ng data kanina. Paki-check na lang yung email ko." with `Send as SMS`.

`HomingApp` (`ui/HomingApp.kt`) wires onboarding, inbox, chat, the settings sheet, the SMS role request, snackbar notices, and back handling. Back stack and surface transitions use 180ms fades/slides.

`HomingViewModel` (`HomingViewModel.kt`) holds the preview state: routing, queuing, `Send as SMS`, and a short scripted typing/reply demo for online contacts. No network or SMS transport is connected in this build.
