// Supabase Edge Function: verify-admin-pin
// Pengganti Cloud Function verifyAdminMasterPin tanpa Firebase Blaze.
// Runtime: Deno native + WebCrypto (tanpa dependency npm eksternal).

const DEFAULT_PROJECT_ID = "jazzakallah";
const DEFAULT_DATABASE_ID =
  "ai-studio-android-cuacamuk-a1e6cb6f-11e7-41ba-90f4-82c9adb67961";
const GOOGLE_JWKS_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token";
const FIRESTORE_SCOPE = "https://www.googleapis.com/auth/datastore";

const FETCH_TIMEOUT_MS = 10_000;
const JWKS_FALLBACK_TTL_MS = 3_600_000;
const MAX_FAILED_ATTEMPTS = 5;
const RATE_WINDOW_MS = 15 * 60 * 1000;
const LOCK_DURATION_MS = 15 * 60 * 1000;
const TOKEN_TTL_SECONDS = 600;
const TOKEN_TTL_MS = TOKEN_TTL_SECONDS * 1000;
const SAFE_ID_REGEX = /^[a-zA-Z0-9_-]{1,128}$/;

const textEncoder = new TextEncoder();
const textDecoder = new TextDecoder();

interface JwksCache {
  keysByKid: Map<string, CryptoKey>;
  expiresAtMs: number;
}

interface GcpAccessTokenCache {
  accessToken: string;
  expiresAtMs: number;
}

interface ServiceAccountJson {
  client_email: string;
  private_key: string;
  project_id?: string;
}

interface GlobalCaches {
  __sipagarJwksCache?: JwksCache;
  __sipagarGcpTokenCache?: GcpAccessTokenCache;
}

const caches = globalThis as unknown as GlobalCaches;

function jsonResponse(body: Record<string, unknown>, status: number): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
    },
  });
}

function constantTimeEqualBytes(a: Uint8Array, b: Uint8Array): boolean {
  if (a.length !== b.length || a.length === 0) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a[i] ^ b[i];
  }
  return diff === 0;
}

async function constantTimeEqualStrings(a: string, b: string): Promise<boolean> {
  if (!a || !b) return false;
  const [hashA, hashB] = await Promise.all([
    crypto.subtle.digest("SHA-256", textEncoder.encode(a)),
    crypto.subtle.digest("SHA-256", textEncoder.encode(b)),
  ]);
  return constantTimeEqualBytes(new Uint8Array(hashA), new Uint8Array(hashB));
}

function bytesToHex(bytes: Uint8Array): string {
  let hex = "";
  for (let i = 0; i < bytes.length; i++) {
    hex += bytes[i].toString(16).padStart(2, "0");
  }
  return hex;
}

function decodeHexToBytes(hex: string): Uint8Array | null {
  const clean = hex.trim().toLowerCase();
  if (!/^[0-9a-f]+$/.test(clean) || clean.length % 2 !== 0) return null;
  const out = new Uint8Array(clean.length / 2);
  for (let i = 0; i < out.length; i++) {
    out[i] = parseInt(clean.slice(i * 2, i * 2 + 2), 16);
  }
  return out;
}

function decodeBase64ToBytes(b64: string): Uint8Array {
  const normalized = b64.replace(/-/g, "+").replace(/_/g, "/");
  const pad = normalized.length % 4 === 0 ? "" : "=".repeat(4 - (normalized.length % 4));
  const binary = atob(normalized + pad);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function encodeBase64Url(bytes: Uint8Array): string {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function decodeStoredDigest(raw: string): Uint8Array | null {
  const clean = raw.trim();
  if (!clean) return null;
  const hexBytes = decodeHexToBytes(clean);
  if (hexBytes) return hexBytes;
  try {
    const b64Bytes = decodeBase64ToBytes(clean);
    return b64Bytes.length > 0 ? b64Bytes : null;
  } catch {
    return null;
  }
}

function parseMaxAgeMs(cacheControlHeader: string | null): number {
  if (!cacheControlHeader) return JWKS_FALLBACK_TTL_MS;
  const match = cacheControlHeader.match(/max-age=(\d+)/i);
  if (!match) return JWKS_FALLBACK_TTL_MS;
  const sec = Number(match[1]);
  if (!Number.isFinite(sec) || sec <= 0) return JWKS_FALLBACK_TTL_MS;
  return Math.min(sec * 1000, 24 * 3_600_000);
}

async function getGoogleJwksKeys(forceRefresh = false): Promise<Map<string, CryptoKey>> {
  const now = Date.now();
  const cached = caches.__sipagarJwksCache;
  if (!forceRefresh && cached && cached.expiresAtMs > now && cached.keysByKid.size > 0) {
    return cached.keysByKid;
  }

  const resp = await fetch(GOOGLE_JWKS_URL, {
    method: "GET",
    signal: AbortSignal.timeout(FETCH_TIMEOUT_MS),
  });
  if (!resp.ok) {
    throw new Error(`JWKS_HTTP_${resp.status}`);
  }
  const jwks = (await resp.json()) as { keys?: Array<JsonWebKey & { kid?: string; alg?: string }> };
  const keysList = Array.isArray(jwks.keys) ? jwks.keys : [];
  const nextMap = new Map<string, CryptoKey>();

  for (const jwk of keysList) {
    if (!jwk.kid) continue;
    try {
      const imported = await crypto.subtle.importKey(
        "jwk",
        jwk,
        { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
        false,
        ["verify"]
      );
      nextMap.set(jwk.kid, imported);
    } catch {
      // Skip unsupported JWK entries
    }
  }

  const ttlMs = parseMaxAgeMs(resp.headers.get("cache-control"));
  caches.__sipagarJwksCache = {
    keysByKid: nextMap,
    expiresAtMs: now + ttlMs,
  };
  return nextMap;
}

async function verifyFirebaseIdToken(
  idToken: string,
  expectedProjectId: string
): Promise<{ uid: string; roleClaim?: string } | null> {
  const parts = idToken.trim().split(".");
  if (parts.length !== 3) return null;

  const [headerB64, payloadB64, sigB64] = parts;
  let header: { alg?: string; kid?: string };
  let payload: Record<string, unknown>;
  let sigBytes: Uint8Array;

  try {
    header = JSON.parse(textDecoder.decode(decodeBase64ToBytes(headerB64)));
    payload = JSON.parse(textDecoder.decode(decodeBase64ToBytes(payloadB64)));
    sigBytes = decodeBase64ToBytes(sigB64);
  } catch {
    return null;
  }

  if (header.alg !== "RS256" || typeof header.kid !== "string" || !header.kid) {
    return null;
  }

  let keysMap = await getGoogleJwksKeys(false);
  let cryptoKey = keysMap.get(header.kid);
  if (!cryptoKey) {
    const cached = caches.__sipagarJwksCache;
    if (!cached || cached.expiresAtMs <= Date.now()) {
      keysMap = await getGoogleJwksKeys(true);
      cryptoKey = keysMap.get(header.kid);
    }
  }
  if (!cryptoKey) return null;

  const signingInput = textEncoder.encode(`${headerB64}.${payloadB64}`);
  const validSig = await crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5",
    cryptoKey,
    sigBytes,
    signingInput
  );
  if (!validSig) return null;

  const nowSec = Math.floor(Date.now() / 1000);
  const expectedIss = `https://securetoken.google.com/${expectedProjectId}`;
  const exp = typeof payload.exp === "number" ? payload.exp : 0;
  const iat = typeof payload.iat === "number" ? payload.iat : Number.MAX_SAFE_INTEGER;
  const authTime = typeof payload.auth_time === "number" ? payload.auth_time : 0;
  const sub = typeof payload.sub === "string" ? payload.sub.trim() : "";

  if (payload.iss !== expectedIss || payload.aud !== expectedProjectId) {
    return null;
  }
  if (exp <= nowSec || iat > nowSec + 300 || authTime > nowSec + 300) {
    return null;
  }
  if (!SAFE_ID_REGEX.test(sub)) {
    return null;
  }

  const roleClaim = typeof payload.role === "string" ? payload.role.trim() : undefined;
  return { uid: sub, roleClaim };
}

function parseServiceAccount(): ServiceAccountJson {
  const b64 = (Deno.env.get("FIREBASE_SA_B64") || "").trim();
  if (!b64) {
    throw new Error("FIREBASE_SA_B64_MISSING");
  }
  const jsonText = textDecoder.decode(decodeBase64ToBytes(b64));
  const sa = JSON.parse(jsonText) as ServiceAccountJson;
  if (!sa.client_email || !sa.private_key) {
    throw new Error("FIREBASE_SA_INVALID");
  }
  return sa;
}

function pemToPkcs8Bytes(pem: string): Uint8Array {
  const cleanPem = pem
    .replace(/\\n/g, "\n")
    .replace(/-----BEGIN PRIVATE KEY-----/g, "")
    .replace(/-----END PRIVATE KEY-----/g, "")
    .replace(/\s+/g, "");
  return decodeBase64ToBytes(cleanPem);
}

async function getServiceAccountAccessToken(sa: ServiceAccountJson): Promise<string> {
  const now = Date.now();
  const cached = caches.__sipagarGcpTokenCache;
  if (cached && cached.expiresAtMs - 60_000 > now) {
    return cached.accessToken;
  }

  const nowSec = Math.floor(now / 1000);
  const headerJson = JSON.stringify({ alg: "RS256", typ: "JWT" });
  const claimJson = JSON.stringify({
    iss: sa.client_email,
    scope: FIRESTORE_SCOPE,
    aud: GOOGLE_TOKEN_URL,
    iat: nowSec,
    exp: nowSec + 3600,
  });

  const unsignedJwt =
    `${encodeBase64Url(textEncoder.encode(headerJson))}.${encodeBase64Url(textEncoder.encode(claimJson))}`;

  const privateKey = await crypto.subtle.importKey(
    "pkcs8",
    pemToPkcs8Bytes(sa.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"]
  );

  const signature = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    privateKey,
    textEncoder.encode(unsignedJwt)
  );
  const signedJwt = `${unsignedJwt}.${encodeBase64Url(new Uint8Array(signature))}`;

  const tokenResp = await fetch(GOOGLE_TOKEN_URL, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: signedJwt,
    }),
    signal: AbortSignal.timeout(FETCH_TIMEOUT_MS),
  });
  if (!tokenResp.ok) {
    throw new Error(`OAUTH_HTTP_${tokenResp.status}`);
  }
  const tokenJson = (await tokenResp.json()) as { access_token?: string; expires_in?: number };
  if (!tokenJson.access_token) {
    throw new Error("OAUTH_NO_ACCESS_TOKEN");
  }

  const expiresInMs = Math.max(60, Number(tokenJson.expires_in || 3600)) * 1000;
  caches.__sipagarGcpTokenCache = {
    accessToken: tokenJson.access_token,
    expiresAtMs: now + expiresInMs,
  };
  return tokenJson.access_token;
}

type FirestoreFieldValue =
  | { stringValue: string }
  | { integerValue: string }
  | { booleanValue: boolean }
  | { nullValue: null };

function readFsString(fields: Record<string, Record<string, unknown>>, key: string): string {
  const f = fields[key];
  if (!f) return "";
  if (typeof f.stringValue === "string") return f.stringValue.trim();
  return "";
}

function readFsInt(fields: Record<string, Record<string, unknown>>, key: string, fallback = 0): number {
  const f = fields[key];
  if (!f) return fallback;
  if (typeof f.integerValue === "string" || typeof f.integerValue === "number") {
    const parsed = Number(f.integerValue);
    return Number.isFinite(parsed) ? parsed : fallback;
  }
  if (typeof f.doubleValue === "number" && Number.isFinite(f.doubleValue)) {
    return Math.trunc(f.doubleValue);
  }
  return fallback;
}

function fsBaseUrl(projectId: string, databaseId: string): string {
  return `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/databases/${encodeURIComponent(databaseId)}/documents`;
}

async function firestoreGetDoc(
  baseUrl: string,
  accessToken: string,
  docPath: string
): Promise<Record<string, Record<string, unknown>> | null> {
  const resp = await fetch(`${baseUrl}/${docPath}`, {
    method: "GET",
    headers: { Authorization: `Bearer ${accessToken}` },
    signal: AbortSignal.timeout(FETCH_TIMEOUT_MS),
  });
  if (resp.status === 404) return null;
  if (!resp.ok) {
    throw new Error(`FIRESTORE_GET_${resp.status}`);
  }
  const doc = (await resp.json()) as { fields?: Record<string, Record<string, unknown>> };
  return doc.fields || {};
}

async function firestoreSetDoc(
  baseUrl: string,
  accessToken: string,
  docPath: string,
  fields: Record<string, FirestoreFieldValue>
): Promise<void> {
  const resp = await fetch(`${baseUrl}/${docPath}`, {
    method: "PATCH",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json; charset=utf-8",
    },
    body: JSON.stringify({ fields }),
    signal: AbortSignal.timeout(FETCH_TIMEOUT_MS),
  });
  if (!resp.ok) {
    throw new Error(`FIRESTORE_PATCH_${resp.status}`);
  }
}

async function firestoreCreateAutoId(
  baseUrl: string,
  accessToken: string,
  collectionName: string,
  fields: Record<string, FirestoreFieldValue>
): Promise<void> {
  const resp = await fetch(`${baseUrl}/${collectionName}`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json; charset=utf-8",
    },
    body: JSON.stringify({ fields }),
    signal: AbortSignal.timeout(FETCH_TIMEOUT_MS),
  });
  if (!resp.ok) {
    throw new Error(`FIRESTORE_POST_${resp.status}`);
  }
}

async function verifyAdminPinAgainstConfig(
  candidatePin: string,
  configFields: Record<string, Record<string, unknown>>
): Promise<{ configured: boolean; matched: boolean }> {
  const storedHash =
    readFsString(configFields, "pinHash") ||
    readFsString(configFields, "masterPinHash");
  const salt =
    readFsString(configFields, "salt") ||
    readFsString(configFields, "masterPinSalt");
  const algorithmRaw = (
    readFsString(configFields, "algorithm") ||
    readFsString(configFields, "masterPinAlgorithm") ||
    readFsString(configFields, "hashAlgorithm")
  ).toUpperCase();

  if (!storedHash) {
    return { configured: false, matched: false };
  }

  const isPbkdf2Format =
    storedHash.toLowerCase().startsWith("pbkdf2$") ||
    algorithmRaw.includes("PBKDF2");

  if (isPbkdf2Format) {
    if (!salt) {
      return { configured: false, matched: false };
    }
    let iterations = readFsInt(configFields, "iterations", 10_000);
    let expectedDigestRaw = storedHash;
    if (storedHash.toLowerCase().startsWith("pbkdf2$")) {
      const segments = storedHash.split("$");
      if (segments.length !== 3) {
        return { configured: false, matched: false };
      }
      const parsedIter = Number(segments[1]);
      if (Number.isFinite(parsedIter) && parsedIter >= 1_000 && parsedIter <= 300_000) {
        iterations = parsedIter;
      }
      expectedDigestRaw = segments[2];
    } else {
      iterations = Math.min(Math.max(iterations, 1_000), 300_000);
    }

    const expectedBytes = decodeStoredDigest(expectedDigestRaw);
    if (!expectedBytes) {
      return { configured: false, matched: false };
    }

    const keyMaterial = await crypto.subtle.importKey(
      "raw",
      textEncoder.encode(candidatePin),
      { name: "PBKDF2" },
      false,
      ["deriveBits"]
    );
    const derivedDirect = new Uint8Array(
      await crypto.subtle.deriveBits(
        {
          name: "PBKDF2",
          salt: textEncoder.encode(salt),
          iterations,
          hash: "SHA-256",
        },
        keyMaterial,
        expectedBytes.length * 8
      )
    );
    const directMatch = constantTimeEqualBytes(derivedDirect, expectedBytes);

    // Kompatibilitas opsional untuk format PBKDF2 Sipagar dengan domain suffix internal
    const derivedDomain = new Uint8Array(
      await crypto.subtle.deriveBits(
        {
          name: "PBKDF2",
          salt: textEncoder.encode(`${salt}:mukomuko_bpbd_2026`),
          iterations,
          hash: "SHA-256",
        },
        keyMaterial,
        expectedBytes.length * 8
      )
    );
    const domainMatch = constantTimeEqualBytes(derivedDomain, expectedBytes);

    return { configured: true, matched: directMatch || domainMatch };
  }

  // SHA-256(salt + pin)
  const expectedBytes = decodeStoredDigest(storedHash);
  if (!expectedBytes || expectedBytes.length !== 32) {
    return { configured: false, matched: false };
  }
  const digest = new Uint8Array(
    await crypto.subtle.digest("SHA-256", textEncoder.encode(`${salt}${candidatePin}`))
  );
  return {
    configured: true,
    matched: constantTimeEqualBytes(digest, expectedBytes),
  };
}

function clampString(val: unknown, maxLen: number, fallback: string): string {
  if (typeof val !== "string") return fallback;
  const trimmed = val.trim().slice(0, maxLen);
  return trimmed || fallback;
}

Deno.serve(async (req: Request): Promise<Response> => {
  if (req.method !== "POST") {
    return jsonResponse({ ok: false, error: "METHOD_NOT_ALLOWED" }, 405);
  }

  const expectedSecret = (
    Deno.env.get("VERIFY_PIN_SHARED_SECRET") ||
    Deno.env.get("EDGE_FCM_SHARED_SECRET") ||
    ""
  ).trim();
  if (!expectedSecret) {
    console.error("verify-admin-pin: secret env not configured");
    return jsonResponse({ ok: false, error: "KONFIGURASI_SERVER_BELUM_LENGKAP" }, 500);
  }

  const providedSecret = (req.headers.get("x-sipagar-secret") || "").trim();
  if (!(await constantTimeEqualStrings(providedSecret, expectedSecret))) {
    return jsonResponse({ ok: false, error: "UNAUTHORIZED" }, 401);
  }

  const authHeader = (req.headers.get("authorization") || "").trim();
  if (!authHeader.toLowerCase().startsWith("bearer ")) {
    return jsonResponse({ ok: false, error: "TOKEN_FIREBASE_TIDAK_VALID" }, 401);
  }
  const idToken = authHeader.slice(7).trim();
  const projectId = (Deno.env.get("FIREBASE_PROJECT_ID") || DEFAULT_PROJECT_ID).trim();

  let verifiedUser: { uid: string; roleClaim?: string } | null = null;
  try {
    verifiedUser = await verifyFirebaseIdToken(idToken, projectId);
  } catch (err) {
    console.warn("verify-admin-pin: Firebase token check failed:", (err as Error)?.message || "unknown");
    return jsonResponse({ ok: false, error: "TOKEN_FIREBASE_TIDAK_VALID" }, 401);
  }
  if (!verifiedUser) {
    return jsonResponse({ ok: false, error: "TOKEN_FIREBASE_TIDAK_VALID" }, 401);
  }

  let body: Record<string, unknown>;
  try {
    const rawText = await req.text();
    if (!rawText || rawText.length > 16_384) {
      return jsonResponse({ ok: false, error: "PAYLOAD_TIDAK_VALID" }, 400);
    }
    const parsed = JSON.parse(rawText);
    if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
      return jsonResponse({ ok: false, error: "PAYLOAD_TIDAK_VALID" }, 400);
    }
    body = parsed as Record<string, unknown>;
  } catch {
    return jsonResponse({ ok: false, error: "JSON_TIDAK_VALID" }, 400);
  }

  const candidatePin = typeof body.pin === "string" ? body.pin.trim() : "";
  if (!candidatePin || candidatePin.length > 128) {
    return jsonResponse({ ok: false, error: "PIN_WAJIB_DIISI" }, 400);
  }

  const officerNip = clampString(body.officerNip, 64, "UNKNOWN_NIP");
  const officerName = clampString(body.officerName, 150, "Petugas Pusdalops");
  const officerRole = clampString(
    body.officerRole,
    80,
    verifiedUser.roleClaim || "Petugas"
  );
  const actionTitle = clampString(body.actionTitle, 160, "Otorisasi Administrator");
  const deviceModel = clampString(body.deviceModel, 120, "Android Mobile");
  const appVersionCode =
    typeof body.appVersionCode === "number" && Number.isFinite(body.appVersionCode)
      ? Math.trunc(body.appVersionCode)
      : 37;
  const appVersionName = clampString(body.appVersionName, 40, "2.3.0");

  try {
    const sa = parseServiceAccount();
    const effectiveProjectId = (projectId || sa.project_id || DEFAULT_PROJECT_ID).trim();
    const databaseId = (Deno.env.get("FIREBASE_DATABASE_ID") || DEFAULT_DATABASE_ID).trim();
    const baseUrl = fsBaseUrl(effectiveProjectId, databaseId);
    const accessToken = await getServiceAccountAccessToken(sa);
    const uid = verifiedUser.uid;
    const now = Date.now();

    const writeAuditLog = async (
      actionCode: string,
      success: boolean,
      detail: string
    ) => {
      await firestoreCreateAutoId(baseUrl, accessToken, "admin_access_audit_logs", {
        officerNip: { stringValue: officerNip },
        officerName: { stringValue: officerName },
        officerRole: { stringValue: officerRole },
        actionCode: { stringValue: actionCode },
        actionTitle: { stringValue: actionTitle },
        success: { booleanValue: success },
        detail: { stringValue: detail.slice(0, 500) },
        timestamp: { integerValue: String(now) },
        deviceModel: { stringValue: deviceModel },
        source: { stringValue: "supabase_verify_admin_pin" },
        appVersionCode: { integerValue: String(appVersionCode) },
        appVersionName: { stringValue: appVersionName },
      }).catch((e) => {
        console.warn("verify-admin-pin: audit write failed:", (e as Error)?.message || "unknown");
      });
    };

    // 1. Cek rate limit per UID
    const rateDocPath = `admin_pin_rate_limits/${encodeURIComponent(uid)}`;
    const rateFields = (await firestoreGetDoc(baseUrl, accessToken, rateDocPath)) || {};
    let failedCount = readFsInt(rateFields, "failedCount", 0);
    let firstFailedAt = readFsInt(rateFields, "firstFailedAt", 0);
    const lockedUntil = readFsInt(rateFields, "lockedUntil", 0);

    if (lockedUntil > now) {
      await writeAuditLog(
        "ADMIN_PIN_RATE_LIMITED",
        false,
        `Akses PIN ditolak karena rate limit aktif untuk UID ${uid.slice(0, 10)}...`
      );
      return jsonResponse(
        {
          ok: false,
          error: "TERLALU_BANYAK_PERCOBAAN",
          lockedUntil,
        },
        429
      );
    }

    if (firstFailedAt > 0 && now - firstFailedAt > RATE_WINDOW_MS) {
      failedCount = 0;
      firstFailedAt = 0;
    }

    // 2. Baca app_settings/admin_config dan verifikasi PIN constant-time
    const adminConfigFields = await firestoreGetDoc(baseUrl, accessToken, "app_settings/admin_config");
    if (!adminConfigFields) {
      return jsonResponse(
        { ok: false, error: "Konfigurasi admin_config belum lengkap di server." },
        500
      );
    }

    const verifyRes = await verifyAdminPinAgainstConfig(candidatePin, adminConfigFields);
    if (!verifyRes.configured) {
      return jsonResponse(
        { ok: false, error: "Konfigurasi admin_config belum lengkap di server." },
        500
      );
    }

    if (!verifyRes.matched) {
      const nextFailedCount = failedCount + 1;
      const nextFirstFailedAt = failedCount === 0 || firstFailedAt <= 0 ? now : firstFailedAt;
      if (nextFailedCount >= MAX_FAILED_ATTEMPTS) {
        const nextLockedUntil = now + LOCK_DURATION_MS;
        await firestoreSetDoc(baseUrl, accessToken, rateDocPath, {
          failedCount: { integerValue: String(nextFailedCount) },
          firstFailedAt: { integerValue: String(nextFirstFailedAt) },
          lockedUntil: { integerValue: String(nextLockedUntil) },
          updatedAt: { integerValue: String(now) },
        });
        await writeAuditLog(
          "ADMIN_PIN_RATE_LIMITED",
          false,
          `Batas ${MAX_FAILED_ATTEMPTS} percobaan PIN salah terlampaui; terkunci 15 menit.`
        );
        return jsonResponse(
          {
            ok: false,
            error: "TERLALU_BANYAK_PERCOBAAN",
            lockedUntil: nextLockedUntil,
          },
          429
        );
      }

      await firestoreSetDoc(baseUrl, accessToken, rateDocPath, {
        failedCount: { integerValue: String(nextFailedCount) },
        firstFailedAt: { integerValue: String(nextFirstFailedAt) },
        lockedUntil: { integerValue: "0" },
        updatedAt: { integerValue: String(now) },
      });
      const attemptsRemaining = Math.max(0, MAX_FAILED_ATTEMPTS - nextFailedCount);
      await writeAuditLog(
        "ADMIN_PIN_FAILED",
        false,
        `PIN Master Admin salah (sisa percobaan: ${attemptsRemaining}).`
      );
      return jsonResponse(
        {
          ok: false,
          error: "PIN_SALAH",
          attemptsRemaining,
        },
        401
      );
    }

    // 3. Sukses: reset rate limit, terbitkan token acak, simpan hash ke admin_access_tokens/{uid}, catat audit
    await firestoreSetDoc(baseUrl, accessToken, rateDocPath, {
      failedCount: { integerValue: "0" },
      firstFailedAt: { integerValue: "0" },
      lockedUntil: { integerValue: "0" },
      updatedAt: { integerValue: String(now) },
    });

    const randomBytes = new Uint8Array(32);
    crypto.getRandomValues(randomBytes);
    const plainToken = `tmp_sb_${bytesToHex(randomBytes)}`;
    const tokenHash = bytesToHex(
      new Uint8Array(await crypto.subtle.digest("SHA-256", textEncoder.encode(plainToken)))
    );
    const expiresAt = now + TOKEN_TTL_MS;

    await firestoreSetDoc(baseUrl, accessToken, `admin_access_tokens/${encodeURIComponent(uid)}`, {
      tokenHash: { stringValue: tokenHash },
      issuedAt: { integerValue: String(now) },
      expiresAt: { integerValue: String(expiresAt) },
      officerNip: { stringValue: officerNip },
      role: { stringValue: officerRole },
      deviceModel: { stringValue: deviceModel },
      appVersionCode: { integerValue: String(appVersionCode) },
      appVersionName: { stringValue: appVersionName },
    });

    await writeAuditLog(
      "ADMIN_ACCESS_TOKEN_ISSUED",
      true,
      `Verifikasi PIN Master Admin via Supabase Edge Function berhasil • TTL ${TOKEN_TTL_SECONDS / 60} menit`
    );

    return jsonResponse(
      {
        ok: true,
        token: plainToken,
        expiresAt,
        ttlSeconds: TOKEN_TTL_SECONDS,
      },
      200
    );
  } catch (err) {
    console.error("verify-admin-pin internal failure:", (err as Error)?.message || "unknown");
    return jsonResponse(
      { ok: false, error: "GAGAL_MEMVERIFIKASI_ADMIN" },
      500
    );
  }
});
