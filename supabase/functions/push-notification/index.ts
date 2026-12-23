// Homing push wake-up: Supabase Edge Function (Deno)
//
// Trigger: Database Webhook on public.messages INSERT, or a manual POST with
// the same payload shape. Sends a high-priority data message through Firebase
// Cloud Messaging HTTP v1 so the recipient's device wakes up.
//
// Required secrets:
//   FCM_SERVICE_ACCOUNT  full JSON of a Firebase service account key
//   PUSH_WEBHOOK_SECRET  secret shared with the database webhook header
// SUPABASE_URL and the admin key (SUPABASE_SECRET_KEYS, or the legacy
// SUPABASE_SERVICE_ROLE_KEY) are provided by Supabase. Do not set them by hand.

type MessageRecord = {
  id: string;
  sender_id: string;
  recipient_phone_hash: string;
  content: string;
  status: string;
  created_at: string;
};

type DatabaseWebhookPayload = {
  type?: string;
  table?: string;
  record?: MessageRecord;
};

type ServiceAccount = {
  project_id: string;
  client_email: string;
  private_key: string;
  token_uri?: string;
};

const SUPABASE_URL = Deno.env.get("SUPABASE_URL") ?? "";
const FCM_SERVICE_ACCOUNT = Deno.env.get("FCM_SERVICE_ACCOUNT") ?? "";
const WEBHOOK_SECRET = Deno.env.get("PUSH_WEBHOOK_SECRET") ?? "";

// The admin key bypasses Row Level Security. Supabase injects it into every
// Edge Function as SUPABASE_SECRET_KEYS (a JSON map of named secret keys).
// Older projects also have SUPABASE_SERVICE_ROLE_KEY. Both are sent on the
// apikey header only, because the new secret keys are not JWTs.
function resolveAdminKey(): string {
  const raw = Deno.env.get("SUPABASE_SECRET_KEYS");
  if (raw) {
    try {
      const keys = JSON.parse(raw) as Record<string, string>;
      const key = keys.default ?? Object.values(keys)[0];
      if (key) return key;
    } catch {
      // Fall back to the legacy variable below.
    }
  }
  return Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
}

const SERVICE_ROLE_KEY = resolveAdminKey();

const GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token";
const FCM_SCOPE = "https://www.googleapis.com/auth/firebase.messaging";

let cachedAccessToken: { token: string; expiresAt: number } | null = null;

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function base64UrlFromBytes(bytes: Uint8Array): string {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function base64UrlFromText(text: string): string {
  return base64UrlFromBytes(new TextEncoder().encode(text));
}

function pemToDer(pem: string): Uint8Array {
  const clean = pem
    .replace(/-----BEGIN PRIVATE KEY-----/g, "")
    .replace(/-----END PRIVATE KEY-----/g, "")
    .replace(/\s+/g, "");
  const raw = atob(clean);
  const der = new Uint8Array(raw.length);
  for (let i = 0; i < raw.length; i++) {
    der[i] = raw.charCodeAt(i);
  }
  return der;
}

function loadServiceAccount(): ServiceAccount {
  if (!FCM_SERVICE_ACCOUNT.trim()) {
    throw new Error("FCM_SERVICE_ACCOUNT secret is not set");
  }
  const parsed = JSON.parse(FCM_SERVICE_ACCOUNT) as ServiceAccount;
  if (!parsed.project_id || !parsed.client_email || !parsed.private_key) {
    throw new Error("FCM_SERVICE_ACCOUNT is missing project_id, client_email, or private_key");
  }
  return parsed;
}

async function getAccessToken(account: ServiceAccount): Promise<string> {
  const nowMs = Date.now();
  if (cachedAccessToken && cachedAccessToken.expiresAt > nowMs + 60_000) {
    return cachedAccessToken.token;
  }

  const now = Math.floor(nowMs / 1000);
  const tokenUri = account.token_uri ?? GOOGLE_TOKEN_URL;
  const header = { alg: "RS256", typ: "JWT" };
  const claims = {
    iss: account.client_email,
    scope: FCM_SCOPE,
    aud: tokenUri,
    iat: now,
    exp: now + 3600,
  };

  const unsigned = `${base64UrlFromText(JSON.stringify(header))}.${base64UrlFromText(JSON.stringify(claims))}`;
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToDer(account.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const signature = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    key,
    new TextEncoder().encode(unsigned),
  );
  const assertion = `${unsigned}.${base64UrlFromBytes(new Uint8Array(signature))}`;

  const response = await fetch(tokenUri, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });

  if (!response.ok) {
    throw new Error(`Google token exchange failed (${response.status}): ${await response.text()}`);
  }

  const data = await response.json() as { access_token: string; expires_in: number };
  cachedAccessToken = {
    token: data.access_token,
    expiresAt: nowMs + (data.expires_in ?? 3600) * 1000,
  };
  return data.access_token;
}

async function fetchRecipientToken(phoneHash: string): Promise<string | null> {
  const url = `${SUPABASE_URL}/rest/v1/users?phone_hash=eq.${encodeURIComponent(phoneHash)}&select=fcm_token&limit=1`;
  const response = await fetch(url, {
    headers: {
      apikey: SERVICE_ROLE_KEY,
    },
  });
  if (!response.ok) {
    throw new Error(`User lookup failed (${response.status}): ${await response.text()}`);
  }
  const rows = await response.json() as Array<{ fcm_token: string | null }>;
  return rows.length > 0 ? rows[0].fcm_token ?? null : null;
}

async function clearStaleToken(phoneHash: string): Promise<void> {
  const url = `${SUPABASE_URL}/rest/v1/users?phone_hash=eq.${encodeURIComponent(phoneHash)}`;
  await fetch(url, {
    method: "PATCH",
    headers: {
      apikey: SERVICE_ROLE_KEY,
      "Content-Type": "application/json",
      Prefer: "return=minimal",
    },
    body: JSON.stringify({ fcm_token: null }),
  });
}

async function sendPush(
  account: ServiceAccount,
  accessToken: string,
  fcmToken: string,
  record: MessageRecord,
): Promise<Response> {
  const body = {
    message: {
      token: fcmToken,
      data: {
        type: "message",
        message_id: record.id,
        sender_id: record.sender_id,
        content: record.content,
        created_at: record.created_at,
      },
      android: {
        priority: "high",
        ttl: "600s",
      },
    },
  };

  return await fetch(
    `https://fcm.googleapis.com/v1/projects/${account.project_id}/messages:send`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify(body),
    },
  );
}

Deno.serve(async (request: Request): Promise<Response> => {
  if (request.method !== "POST") {
    return jsonResponse({ error: "Method not allowed" }, 405);
  }

  if (!SUPABASE_URL || !SERVICE_ROLE_KEY) {
    return jsonResponse({ error: "Supabase environment is not configured" }, 500);
  }

  if (WEBHOOK_SECRET) {
    const provided = request.headers.get("x-webhook-secret") ?? "";
    if (provided !== WEBHOOK_SECRET) {
      return jsonResponse({ error: "Invalid webhook secret" }, 401);
    }
  }

  let payload: DatabaseWebhookPayload & Partial<MessageRecord>;
  try {
    payload = await request.json();
  } catch {
    return jsonResponse({ error: "Invalid JSON body" }, 400);
  }

  if (payload.type && payload.type !== "INSERT") {
    return jsonResponse({ skipped: true, reason: "not an INSERT event" });
  }

  const record: MessageRecord | undefined = payload.record ??
    (payload.id && payload.sender_id && payload.recipient_phone_hash && payload.content
      ? payload as MessageRecord
      : undefined);

  if (!record || !record.recipient_phone_hash) {
    return jsonResponse({ error: "Missing message record" }, 400);
  }

  try {
    const fcmToken = await fetchRecipientToken(record.recipient_phone_hash);
    if (!fcmToken) {
      return jsonResponse({ skipped: true, reason: "recipient has no fcm_token" });
    }

    const account = loadServiceAccount();
    const accessToken = await getAccessToken(account);
    const fcmResponse = await sendPush(account, accessToken, fcmToken, record);

    if (fcmResponse.ok) {
      return jsonResponse({ delivered: true, message_id: record.id });
    }

    const errorText = await fcmResponse.text();
    // Token is no longer valid (app uninstalled or token rotated). Remove it.
    if (fcmResponse.status === 404 && errorText.includes("UNREGISTERED")) {
      await clearStaleToken(record.recipient_phone_hash);
      return jsonResponse({ skipped: true, reason: "stale fcm_token removed" });
    }

    return jsonResponse(
      { error: "FCM send failed", status: fcmResponse.status, details: errorText },
      502,
    );
  } catch (error) {
    return jsonResponse(
      { error: error instanceof Error ? error.message : String(error) },
      500,
    );
  }
});
