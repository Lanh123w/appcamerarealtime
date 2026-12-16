import { createRemoteJWKSet, jwtVerify, importPKCS8, SignJWT } from "jose";
import { HttpError, documentId, validateCall, buildMessage, normalizeIceServers, requireDeletionConfirmation } from "./policy.js";

const jwks = createRemoteJWKSet(new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"));
let oauthCache;
let iceCache;

function decodeValue(value) {
  if (!value) return null;
  if ("stringValue" in value) return value.stringValue;
  if ("timestampValue" in value) return value.timestampValue;
  if ("booleanValue" in value) return value.booleanValue;
  if (value.arrayValue) return (value.arrayValue.values || []).map(decodeValue);
  if (value.mapValue) return decodeFields(value.mapValue.fields);
  return null;
}
function decodeFields(fields = {}) {
  return Object.fromEntries(Object.entries(fields).map(([key, value]) => [key, decodeValue(value)]));
}
function baseUrl(env) {
  return `https://firestore.googleapis.com/v1/projects/${env.FIREBASE_PROJECT_ID}/databases/(default)/documents`;
}
async function googleRequest(url, token, options = {}) {
  return fetch(url, { ...options, headers: { "Authorization": `Bearer ${token}`, "Content-Type": "application/json" } });
}
async function getDocument(env, path, token) {
  const response = await googleRequest(`${baseUrl(env)}/${path}`, token);
  if (response.status === 404) throw new HttpError(404, "Document not found");
  if (response.status === 403) throw new HttpError(403, "Permission denied");
  if (!response.ok) throw new HttpError(502, "Firestore unavailable");
  const doc = await response.json();
  return { ...decodeFields(doc.fields), _updateTime: doc.updateTime };
}

async function accessToken(env) {
  if (oauthCache?.source === env.GOOGLE_SERVICE_ACCOUNT && oauthCache.expires > Date.now()) return oauthCache.token;
  if (!env.GOOGLE_SERVICE_ACCOUNT) throw new HttpError(503, "FCM server credentials not configured");
  const account = JSON.parse(env.GOOGLE_SERVICE_ACCOUNT);
  if (account.project_id !== env.FIREBASE_PROJECT_ID) throw new HttpError(503, "Service account project mismatch");
  const key = await importPKCS8(account.private_key, "RS256");
  const assertion = await new SignJWT({ scope: "https://www.googleapis.com/auth/firebase.messaging https://www.googleapis.com/auth/datastore" })
    .setProtectedHeader({ alg: "RS256" }).setIssuer(account.client_email)
    .setAudience("https://oauth2.googleapis.com/token").setIssuedAt().setExpirationTime("1h").sign(key);
  const response = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST", headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion })
  });
  if (!response.ok) throw new HttpError(502, "Google authorization failed");
  const result = await response.json();
  oauthCache = { source: env.GOOGLE_SERVICE_ACCOUNT, token: result.access_token, expires: Date.now() + (result.expires_in - 60) * 1000 };
  return result.access_token;
}

async function turnServers(env) {
  const source = env.TURN_CREDENTIALS_URL || env.TURN_ICE_SERVERS;
  if (iceCache?.source === source && iceCache.expires > Date.now()) return iceCache.servers;
  let raw;
  if (env.TURN_CREDENTIALS_URL) {
    const url = new URL(env.TURN_CREDENTIALS_URL);
    if (url.protocol !== "https:" || !url.hostname.endsWith(".metered.live")) throw new HttpError(503, "Invalid Metered endpoint");
    const response = await fetch(url, { signal: AbortSignal.timeout(5000) });
    if (!response.ok) throw new HttpError(502, "TURN provider unavailable");
    raw = await response.json();
  } else if (env.TURN_ICE_SERVERS) {
    raw = JSON.parse(env.TURN_ICE_SERVERS);
  } else {
    throw new HttpError(503, "Configure TURN_CREDENTIALS_URL or TURN_ICE_SERVERS");
  }
  const servers = normalizeIceServers(raw);
  iceCache = { source, servers, expires: Date.now() + 60000 };
  return servers;
}

async function deviceTokens(env, uid, token) {
  const response = await googleRequest(`${baseUrl(env)}/users/${encodeURIComponent(uid)}/callDevices?pageSize=100`, token);
  if (!response.ok) throw new HttpError(502, "Cannot read recipient devices");
  const data = await response.json();
  return (data.documents || []).map(doc => ({ ...decodeFields(doc.fields), name: doc.name }))
    .filter(doc => typeof doc.token === "string" && Date.now() - Date.parse(doc.updatedAt) < 30 * 86400000)
    .sort((a, b) => Date.parse(b.updatedAt) - Date.parse(a.updatedAt)).slice(0, 10);
}

async function patchCall(env, path, token, updateTime, fields) {
  const query = new URLSearchParams();
  for (const name of Object.keys(fields)) query.append("updateMask.fieldPaths", name);
  query.set("currentDocument.updateTime", updateTime);
  const response = await googleRequest(`${baseUrl(env)}/${path}?${query}`, token, { method: "PATCH", body: JSON.stringify({ fields }) });
  if (response.status === 409 || response.status === 412 || response.status === 400) throw new HttpError(503, "Call changed; retry");
  if (!response.ok) throw new HttpError(502, "Cannot update push state");
  return response.json();
}

async function notifyCall(env, chatId, callId, uid, userToken) {
  const path = `chats/${chatId}/calls/${callId}`;
  const [chat, call] = await Promise.all([getDocument(env, `chats/${chatId}`, userToken), getDocument(env, path, userToken)]);
  const status = validateCall(call, chat.participants, uid);
  if (call.pushStatus === status) return { alreadySent: true };
  if (call.pushLeaseStatus === status && Date.now() - Date.parse(call.pushLeaseAt) < 5000) throw new HttpError(503, "Push in progress; retry");
  const token = await accessToken(env);
  const leaseAt = new Date().toISOString();
  let current = call;
  for (let attempt = 0; attempt < 4; attempt++) {
    if (current.status !== status || current.pushStatus === status) return { skipped: true };
    if (current.pushLeaseStatus === status && Date.now() - Date.parse(current.pushLeaseAt) < 5000) throw new HttpError(503, "Push in progress; retry");
    try {
      await patchCall(env, path, token, current._updateTime, {
        pushLeaseStatus: { stringValue: status }, pushLeaseAt: { timestampValue: leaseAt }
      });
      break;
    } catch (error) {
      if (error.status !== 503 || attempt === 3) throw error;
      // SDP/ICE signaling can change the document while OAuth/network calls run.
      // Retry the claim immediately instead of delaying an incoming ring by a full retry interval.
      current = await getDocument(env, path, token);
    }
  }
  const recipients = status === "ringing" ? [call.calleeUid] : [call.callerUid, call.calleeUid];
  const devices = (await Promise.all(recipients.map(id => deviceTokens(env, id, token)))).flat();
  // Recheck after network operations so accepted/cancelled calls cannot be rung from a stale request.
  const latest = await getDocument(env, path, token);
  if (latest.status !== status) return { skipped: true };
  validateCall(latest, chat.participants, uid);
  const results = await Promise.all(devices.map(async device => {
    const response = await googleRequest(`https://fcm.googleapis.com/v1/projects/${env.FIREBASE_PROJECT_ID}/messages:send`, token,
      { method: "POST", body: JSON.stringify(buildMessage(latest, chatId, callId, device.token)) });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      const code = error.error?.details?.find(detail => detail.errorCode)?.errorCode;
      if (code === "UNREGISTERED") {
        await googleRequest(`https://firestore.googleapis.com/v1/${device.name}`, token, { method: "DELETE" });
        return false;
      }
      if (response.status === 429 || response.status >= 500) throw new HttpError(503, "FCM temporarily unavailable");
      throw new HttpError(502, "FCM rejected delivery; check API and IAM configuration");
    }
    return true;
  }));
  for (let attempt = 0; attempt < 3; attempt++) {
    const fresh = await getDocument(env, path, token);
    if (fresh.status !== status || fresh.pushLeaseAt !== leaseAt || fresh.pushLeaseStatus !== status) break;
    try {
      await patchCall(env, path, token, fresh._updateTime, { pushStatus: { stringValue: status } });
      break;
    } catch (error) {
      if (error.status !== 503) throw error;
      // A concurrent SDP write must not turn a successful delivery into a client retry.
      if (attempt === 2) console.warn("Push sent but receipt update raced with signaling");
    }
  }
  return { sent: results.filter(Boolean).length, devices: devices.length };
}

export function createWorker(overrides = {}) {
  return {
    async fetch(request, env) {
      try {
        const url = new URL(request.url);
        if (url.pathname === "/health" && request.method === "GET") return Response.json({ ok: true });
        if (request.method !== "POST" || !["/ice", "/calls/notify", "/account/delete"].includes(url.pathname)) throw new HttpError(404, "Not found");
        if (Number(request.headers.get("Content-Length")) > 4096) throw new HttpError(413, "Request too large");
        const authorization = request.headers.get("Authorization") || "";
        if (!authorization.startsWith("Bearer ")) throw new HttpError(401, "Sign in required");
        const userToken = authorization.slice(7);
        let uid;
        let authTime = 0;
        try {
          if (overrides.verify) uid = await overrides.verify(userToken, env);
          else {
            const { payload } = await jwtVerify(userToken, jwks, {
              algorithms: ["RS256"], audience: env.FIREBASE_PROJECT_ID,
              issuer: `https://securetoken.google.com/${env.FIREBASE_PROJECT_ID}`
            });
            if (!payload.sub || payload.sub.length > 128) throw new Error("Invalid subject");
            uid = payload.sub;
            authTime = payload.auth_time;
          }
        } catch { throw new HttpError(401, "Invalid Firebase token"); }
        const raw = await request.text();
        if (raw.length > 4096) throw new HttpError(413, "Request too large");
        let body;
        try { body = JSON.parse(raw); } catch { throw new HttpError(400, "Invalid JSON"); }
        if (url.pathname === "/account/delete") {
          requireDeletionConfirmation(body?.confirmation, authTime);
          const result = await deleteAccountData(env, uid, userToken);
          return Response.json(result, { headers: { "Cache-Control": "no-store" } });
        }
        const chatId = documentId(body?.chatId);
        let result;
        if (url.pathname === "/ice") {
          const chat = await (overrides.getDocument || getDocument)(env, `chats/${chatId}`, userToken);
          if (!chat.participants?.includes(uid)) throw new HttpError(403, "Not a chat participant");
          result = { iceServers: await (overrides.turnServers || turnServers)(env) };
        } else {
          result = await (overrides.notifyCall || notifyCall)(env, chatId, documentId(body?.callId), uid, userToken);
        }
        return Response.json(result, { headers: { "Cache-Control": "no-store" } });
      } catch (error) {
        const status = error instanceof HttpError ? error.status : 500;
        console.error("call-server", status, error instanceof HttpError ? error.message : "Internal error");
        return Response.json({ error: status === 500 ? "Internal server error" : error.message },
          { status, headers: { "Cache-Control": "no-store" } });
      }
    }
  };
}
export default createWorker();

export async function deleteAccountData(env, uid, userToken) {
  if (!env.FIREBASE_WEB_API_KEY) throw new HttpError(503, "Account deletion is not configured");
  const token = await accessToken(env);
  const writes = [];
  let more = false;
  const query = async (collectionId, field, op) => {
    const response = await googleRequest(`${baseUrl(env)}:runQuery`, token, {
      method: "POST", body: JSON.stringify({ structuredQuery: {
        from: [{ collectionId }], where: { fieldFilter: { field: { fieldPath: field }, op, value: { stringValue: uid } } }, limit: 100
      } })
    });
    if (!response.ok) throw new HttpError(502, "Cannot enumerate account data");
    const docs = (await response.json()).filter(row => row.document).map(row => row.document);
    if (docs.length === 100) more = true;
    return docs;
  };
  // Shared messages and chats belong to all participants and are intentionally retained.
  for (const collection of ["feed", "stories", "highlights", "activities", "notes", "notifications"]) {
    for (const doc of await query(collection, "userId", "EQUAL")) writes.push({ delete: doc.name });
  }
  const related = new Set();
  const relationships = ["friends", "followers", "following", "friendRequestsSent", "rejectedRequests", "blockedUsers"];
  for (const field of relationships) {
    for (const doc of await query("users", field, "ARRAY_CONTAINS")) if (!doc.name.endsWith(`/users/${uid}`)) related.add(doc.name);
  }
  for (const name of related) writes.push({ transform: { document: name, fieldTransforms: relationships.map(fieldPath => ({
    fieldPath, removeAllFromArray: { values: [{ stringValue: uid }] }
  })) } });
  const devices = await googleRequest(`${baseUrl(env)}/users/${encodeURIComponent(uid)}/callDevices?pageSize=100`, token);
  if (!devices.ok) throw new HttpError(502, "Cannot enumerate registered devices");
  const deviceList = (await devices.json()).documents || [];
  if (deviceList.length === 100) more = true;
  for (const doc of deviceList) writes.push({ delete: doc.name });
  for (let i = 0; i < writes.length; i += 400) {
    const response = await googleRequest(`${baseUrl(env)}:commit`, token, { method: "POST", body: JSON.stringify({ writes: writes.slice(i, i + 400) }) });
    if (!response.ok) throw new HttpError(502, "Account cleanup interrupted; retry deletion");
  }
  if (more) return { done: false };
  const profile = await googleRequest(`${baseUrl(env)}/users/${encodeURIComponent(uid)}`, token, { method: "DELETE" });
  if (!profile.ok && profile.status !== 404) throw new HttpError(502, "Profile cleanup interrupted; retry deletion");
  const deleted = await fetch(`https://identitytoolkit.googleapis.com/v1/accounts:delete?key=${encodeURIComponent(env.FIREBASE_WEB_API_KEY)}`, {
    method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ idToken: userToken })
  });
  if (!deleted.ok) {
    const failure = await deleted.json();
    if (failure.error?.message !== "USER_NOT_FOUND") throw new HttpError(401, "Please authenticate again to finish account deletion");
  }
  return { done: true };
}
