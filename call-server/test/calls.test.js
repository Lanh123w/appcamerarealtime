import test from "node:test";
import assert from "node:assert/strict";
import { generateKeyPair, exportPKCS8 } from "jose";
import { buildMessage, documentId, validateCall, normalizeIceServers } from "../src/policy.js";
import { createWorker } from "../src/worker.js";

const now = Date.now();
const call = { callerUid: "alice", calleeUid: "bob", callerName: "Alice", isVideo: true, status: "ringing", createdAt: new Date(now - 2000).toISOString() };
const members = ["alice", "bob"];

test("only the genuine caller can ring a fresh call between chat participants", () => {
  assert.equal(validateCall(call, members, "alice", now), "ringing");
  assert.throws(() => validateCall(call, members, "bob", now), /Only caller/);
  assert.throws(() => validateCall(call, members, "mallory", now), /participant/);
  assert.throws(() => validateCall({ ...call, calleeUid: "eve" }, members, "alice", now), /participant/);
  assert.throws(() => validateCall(call, members, "alice", now + 30000), /expired/);
  assert.throws(() => validateCall({ ...call, createdAt: "bad" }, members, "alice", now), /expired/);
});

test("call messages wake the app, expire with the ring window, and contain no notification payload", () => {
  const message = buildMessage(call, "chat-1", "call-1", "device-token", now).message;
  assert.equal(message.android.priority, "HIGH");
  assert.equal(message.android.ttl, "28s");
  assert.equal(message.data.calleeUid, "bob");
  assert.equal(message.data.isVideo, "true");
  assert.equal(message.notification, undefined);
  assert.equal(buildMessage({ ...call, status: "cancelled" }, "c", "d", "t", now).message.data.type, "call_state");
});

test("TURN responses require relay URLs and usable credentials", () => {
  const input = [{ urls: ["turn:standard.relay.metered.ca:80", "turns:standard.relay.metered.ca:443?transport=tcp"], username: "u", credential: "p" }];
  assert.equal(normalizeIceServers(input).length, 1);
  assert.throws(() => normalizeIceServers([{ urls: "stun:example.org:3478" }]), /not configured/);
  assert.throws(() => normalizeIceServers([{ urls: "turn:example.org:3478" }]), /credentials/);
  assert.throws(() => normalizeIceServers([{ urls: "https://evil.example", username: "u", credential: "p" }]), /URL/);
  assert.throws(() => documentId("../users/alice"), /Invalid/);
});

const env = { FIREBASE_PROJECT_ID: "cmrrealtime" };
const request = (path, body = {}, auth = "Bearer valid") => new Request(`https://calls.example${path}`, {
  method: "POST", headers: auth ? { Authorization: auth } : {}, body: JSON.stringify(body)
});

test("endpoints reject anonymous, invalid tokens, invalid IDs, and unrelated chat members", async () => {
  const worker = createWorker({ verify: async () => "eve", getDocument: async () => ({ participants: members }), turnServers: async () => { throw Error("must not fetch secrets"); } });
  assert.equal((await worker.fetch(request("/ice", { chatId: "c" }, ""), env)).status, 401);
  assert.equal((await createWorker().fetch(request("/ice", { chatId: "c" }, "Bearer invalid"), env)).status, 401);
  assert.equal((await worker.fetch(request("/ice", { chatId: "../x" }), env)).status, 400);
  assert.equal((await worker.fetch(request("/ice", { chatId: "c" }), env)).status, 403);
});

test("authenticated chat member can fetch ICE and responses cannot be cached publicly", async () => {
  const ice = [{ urls: ["turn:relay.example:3478"], username: "u", credential: "p" }];
  const worker = createWorker({ verify: async () => "alice", getDocument: async () => ({ participants: members }), turnServers: async () => ice });
  const response = await worker.fetch(request("/ice", { chatId: "c" }), env);
  assert.equal(response.status, 200);
  assert.equal(response.headers.get("Cache-Control"), "no-store");
  assert.deepEqual(await response.json(), { iceServers: ice });
});

test("push integration derives recipient from Firestore, suppresses duplicate sends, and sends cancellation", async () => {
  const originalFetch = globalThis.fetch;
  const { privateKey } = await generateKeyPair("RS256", { extractable: true });
  const testEnv = { ...env, GOOGLE_SERVICE_ACCOUNT: JSON.stringify({ project_id: "cmrrealtime", client_email: "test@cmrrealtime.iam.gserviceaccount.com", private_key: await exportPKCS8(privateKey) }) };
  let revision = 1;
  let raceFirstClaim = true;
  let record = { ...call, createdAt: new Date().toISOString() };
  const deliveries = [];
  const field = value => typeof value === "boolean" ? { booleanValue: value }
    : Array.isArray(value) ? { arrayValue: { values: value.map(field) } } : { stringValue: value };
  const doc = data => ({ fields: Object.fromEntries(Object.entries(data).map(([key, value]) => [key, field(value)])), updateTime: String(revision) });
  globalThis.fetch = async (input, options = {}) => {
    const url = new URL(input);
    if (url.hostname === "oauth2.googleapis.com") return Response.json({ access_token: "server-oauth", expires_in: 3600 });
    if (url.hostname === "fcm.googleapis.com") {
      deliveries.push(JSON.parse(options.body));
      return Response.json({ name: "sent" });
    }
    assert.equal(url.hostname, "firestore.googleapis.com");
    const path = url.pathname.split("/documents/")[1];
    if (path === "chats/chat-1") return Response.json(doc({ participants: members }));
    if (path === "chats/chat-1/calls/call-1") {
      if (options.method === "PATCH") {
        if (raceFirstClaim) {
          raceFirstClaim = false;
          record.offerSdp = "concurrent signaling write";
          revision++;
          return Response.json({}, { status: 412 });
        }
        if (url.searchParams.get("currentDocument.updateTime") !== String(revision)) return Response.json({}, { status: 412 });
        for (const [key, value] of Object.entries(JSON.parse(options.body).fields)) record[key] = value.stringValue || value.timestampValue;
        revision++;
      }
      return Response.json(doc(record));
    }
    if (path.endsWith("/callDevices")) {
      const uid = path.split("/")[1];
      return Response.json({ documents: [{ ...doc({ token: `${uid}-device`, updatedAt: new Date().toISOString() }), name: `projects/cmrrealtime/databases/(default)/documents/${path}/device-1` }] });
    }
    throw new Error(`Unexpected request ${path}`);
  };
  try {
    const worker = createWorker({ verify: async () => "alice" });
    const send = () => worker.fetch(request("/calls/notify", { chatId: "chat-1", callId: "call-1", calleeUid: "eve", token: "attacker-token" }), testEnv);
    const first = await send();
    assert.equal(first.status, 200, JSON.stringify(await first.clone().json()));
    assert.equal(deliveries.length, 1);
    assert.equal(raceFirstClaim, false);
    assert.equal(deliveries[0].message.token, "bob-device");
    assert.equal(deliveries[0].message.android.priority, "HIGH");
    assert.equal((await send()).status, 200);
    assert.equal(deliveries.length, 1);
    record.status = "cancelled";
    revision++;
    assert.equal((await send()).status, 200);
    assert.equal(deliveries.length, 3);
    assert.equal(deliveries[1].message.data.type, "call_state");
  } finally { globalThis.fetch = originalFetch; }
});
