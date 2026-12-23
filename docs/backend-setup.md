# Homing Backend and Sync Layer

This document covers the free-tier backend for Homing: Supabase (Postgres,
Realtime, Edge Functions) plus Firebase Cloud Messaging (FCM), and the Android
sync layer that uses Room, `SmsManager`, and the Smart Router. All SMS routes
use the device SIM. No paid SMS gateway is used.

---

## 1. `supabase/schema.sql`

Run the whole file once in the Supabase SQL editor. It creates:

- `public.users` (`id`, `phone_hash`, `fcm_token`, `last_seen`, `created_at`)
- `public.messages` (`id`, `sender_id`, `recipient_phone_hash`, `content`,
  `status` in `sent` / `delivered` / `read`, `created_at`)
- Indexes on `users.phone_hash` (unique), `messages.recipient_phone_hash`,
  `messages.sender_id`, and `messages.created_at`
- Row Level Security on both tables:
  - A user reads and updates only their own `users` row, and can change only
    `fcm_token` and `last_seen` (column grant).
  - A user inserts messages only with `sender_id = auth.uid()`.
  - A user reads or updates message status only as sender or as the recipient
    whose `phone_hash` matches `recipient_phone_hash`. Updates can change only
    `status` (column grant).
- Helper RPCs: `my_phone_hash()`, `contact_presence(phone_hash)` (returns
  booleans only), and `message_sender_phone_hash(message_id)` (participants
  only, for one local thread key).
- Realtime publication for `public.messages` with full replica identity.
- `prune_delivered_messages(retention interval)` for the free tier. Call it from
  `pg_cron` or a scheduled job. The phone keeps full history in Room.

Raw phone numbers are never stored. Only SHA-256 hashes of E.164 numbers
(`+639XXXXXXXXX`) go to Supabase.

---

## 2. `supabase/functions/push-notification/index.ts`

Deno Edge Function for FCM HTTP v1.

- Accepts a Supabase Database Webhook payload for an `INSERT` on
  `public.messages` (or a direct POST of the same shape).
- Checks `x-webhook-secret` when `PUSH_WEBHOOK_SECRET` is set.
- Uses the service role key to read the recipient's `fcm_token`.
- Signs a service-account JWT with Web Crypto, exchanges it for an OAuth token,
  and sends a high-priority data message (`message_id`, `sender_id`, `content`,
  `created_at`) to `https://fcm.googleapis.com/v1/projects/<project_id>/messages:send`.
- Clears `fcm_token` when FCM answers `UNREGISTERED`.

Required secrets:

```bash
supabase secrets set \
  FCM_SERVICE_ACCOUNT="$(cat /path/to/firebase-service-account.json)" \
  PUSH_WEBHOOK_SECRET="choose-a-long-random-string"
```

`SUPABASE_URL` and the admin key are injected by Supabase. The function reads
`SUPABASE_SECRET_KEYS` first and falls back to the legacy
`SUPABASE_SERVICE_ROLE_KEY`. Do not set the secret key by hand and never put it
in the Android app or `local.properties`.

`supabase/config.toml` sets `verify_jwt = false` for this function because the
webhook uses the shared secret header, not a user JWT.

---

## 3. `data/MessageRouter.kt`

The Homing Smart Router, in `app/src/main/java/com/homing/messenger/data/`.

- Hashes the destination with `PhoneHash` (E.164 normalize + SHA-256).
- Writes every outgoing message to Room first.
- Routing rules:

| Mode | Recipient on Homing and online | Otherwise |
| :--- | :--- | :--- |
| Smart Auto | Homing Online via Supabase insert | SMS via `SmsManager` when fallback is on, else queue |
| Data Only | Homing Online via Supabase insert | Registered but offline: insert into Supabase queue (FCM wakes the device), else queue locally. Never SMS. |
| SMS Only | SMS via `SmsManager` | Queue if the SIM cannot send |

- `flushQueue()` retries queued messages when the network returns. It is called
  on demand, not from a polling loop.
- `sendQueuedAsSms()` implements the "Send as SMS" action.
- Native SMS goes through `util/SmsSender.kt` (`SmsSender`) with the chosen SIM
  subscription. It needs the `SEND_SMS` runtime permission.

---

## 4. `HomingDao.kt` and `MessageEntity.kt`

In `app/src/main/java/com/homing/messenger/data/local/`.

- `MessageEntity` stores SMS, Homing Online, and queued messages in one Room
  table: `id`, `threadId`, `recipientPhoneHash`, `address`, `body`, `fromMe`,
  `route`, `mode`, `status`, `createdAt`, `updatedAt`.
- `HomingDao` exposes `observeAll()` and `observeThread()` as `Flow` for instant
  offline loading, plus `upsert`, `upsertAll`, `findById`, `queued`,
  `updateStatus`, and `updateRouteAndStatus`.
- `HomingDatabase` is the singleton Room database (`homing.db`).

Supporting client files:

- `data/remote/SupabaseGateway.kt`: session, register, presence, insert,
  status update, FCM token / `last_seen` update, history fetch.
- `data/remote/SupabaseRealtime.kt`: WebSocket channel for incoming messages
  and `delivered` / `read` status updates. Reconnects with backoff and sends the
  protocol heartbeat.
- `data/HomingSync.kt`: entry point that ties session, device registration,
  history, Realtime, Room, and the router together.
- `push/HomingMessagingService.kt` and `push/Fcm.kt`: FCM token handling and
  notification when a data message wakes the app.
- `data/PhoneHash.kt`: E.164 normalization and SHA-256 hashing.

---

## 5. Quick Setup Checklist

1. **Create the project.** Create a Supabase project (free tier) and a Firebase
   project (free Spark plan uses FCM at no cost).
2. **Run the SQL.** Open Supabase SQL editor and run `supabase/schema.sql`.
3. **Enable Auth.** In Supabase Auth settings, enable **Anonymous Sign-Ins**.
   The preview onboarding has no real phone OTP yet, so `SupabaseGateway`
   signs in anonymously. Swap in phone OTP later and keep the same session
   methods.
4. **Set Edge Function secrets.** Set `FCM_SERVICE_ACCOUNT` (Firebase console:
   Project settings > Service accounts > Generate new private key) and
   `PUSH_WEBHOOK_SECRET`.
5. **Deploy the function.**

   ```bash
   supabase functions deploy push-notification --project-ref <your-ref>
   ```

6. **Add the Database Webhook.** In Supabase Dashboard > Database > Webhooks,
   create a webhook: table `public.messages`, event `INSERT`, URL
   `https://<your-ref>.supabase.co/functions/v1/push-notification`, header
   `x-webhook-secret: <same secret>`.
7. **Add the Android Firebase config.** In Firebase console add an Android app
   with package `com.homing.messenger`, download `google-services.json`, and put
   it at `app/google-services.json` (ignored by git). The Gradle build applies
   the Google Services plugin only when this file exists, so CI builds without
   it.
8. **Set Supabase build settings.** Add these to `local.properties` (ignored by
   git) or as environment variables for CI:

   ```properties
   SUPABASE_URL=https://<your-ref>.supabase.co
   SUPABASE_ANON_KEY=<publishable key sb_publishable_... from Settings > API Keys>
   ```

   The publishable key replaces the legacy anon key. Copy it from the Connect
   dialog or from **Settings > API Keys**. Never put the secret key
   (`sb_secret_...`) or the service role key in the app.

   They become `BuildConfig.SUPABASE_URL` and `BuildConfig.SUPABASE_ANON_KEY`.
   When blank, the app stays in preview mode and `HomingSync.create()` returns
   `null`.
9. **Build.** `./gradlew assembleDebug` (GitHub Actions runs the same command).
10. **How the app runs now.** `HomingViewModel` uses `HomingSync` when
    `SUPABASE_URL` and `SUPABASE_ANON_KEY` are set, and keeps the demo preview
    when they are blank.

    - After onboarding, the PH mobile number becomes the account. Its E.164
      form stays in local prefs; only its SHA-256 hash goes to Supabase.
    - The inbox and threads come from Room (`sync.messages`). Realtime inserts
      incoming messages and status updates; `sync.refresh()` pulls anything
      missed when the app resumes.
    - Tap the new chat icon in the inbox (or "New chat" in the empty inbox),
      then enter a PH mobile number. The contact name and number stay on the
      phone in `ContactStore`.
    - Smart Auto sends over Homing when the recipient is registered and online,
      otherwise SMS when the fallback is on, otherwise the offline queue.
      Data Only never SMS. SMS Only always tries the SIM.

    To test online chat between two phones: install the debug build on both,
    finish onboarding with each phone's own number, add the other number with
    **New chat**, keep both apps open or resume them, and send in Data Only mode
    to force the online path. Data Only also works when the recipient is
    offline: the message waits in Supabase and is pulled when they open the app.

    If the app shows "Can't reach Homing yet", check that **Anonymous
    Sign-Ins** is on and that `schema.sql` ran. Runtime permissions
    (`SEND_SMS`, `POST_NOTIFICATIONS`) are requested when the inbox first opens.
    `HomingSync.close()` is available for a future sign-out action.
