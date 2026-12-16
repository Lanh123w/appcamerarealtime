import test from "node:test";
import assert from "node:assert/strict";
import { requireDeletionConfirmation } from "../src/policy.js";
import { createWorker, deleteAccountData } from "../src/worker.js";
import { generateKeyPair, exportPKCS8 } from "jose";

test("account deletion requires an explicit action and recent, non-future authentication", () => {
  const now = Date.now();
  assert.doesNotThrow(() => requireDeletionConfirmation("DELETE", now / 1000, now));
  for (const authTime of [undefined, NaN, now / 1000 - 301, now / 1000 + 100]) {
    assert.throws(() => requireDeletionConfirmation("DELETE", authTime, now));
  }
  assert.throws(() => requireDeletionConfirmation("delete", now / 1000, now));
});

test("verified identity alone cannot bypass the deletion reauthentication requirement", async () => {
  const response = await createWorker({ verify: async () => "alice" }).fetch(new Request("https://calls.example/account/delete", {
    method: "POST", headers: { Authorization: "Bearer test" }, body: JSON.stringify({ confirmation: "DELETE", uid: "someone-else" })
  }), { FIREBASE_PROJECT_ID: "cmrrealtime" });
  assert.equal(response.status, 401);
});

test("cleanup removes owned content and device registrations, keeps shared chats, and deletes auth last", async () => {
  const originalFetch = globalThis.fetch;
  const { privateKey } = await generateKeyPair("RS256", { extractable: true });
  const env = { FIREBASE_PROJECT_ID: "test-project", FIREBASE_WEB_API_KEY: "test-key", GOOGLE_SERVICE_ACCOUNT: JSON.stringify({
    project_id: "test-project", client_email: "service@test-project.iam.gserviceaccount.com", private_key: await exportPKCS8(privateKey)
  }) };
  const prefix = "projects/test-project/databases/(default)/documents/";
  const operations = [];
  globalThis.fetch = async (input, options = {}) => {
    const url = new URL(input);
    if (url.hostname === "oauth2.googleapis.com") return Response.json({ access_token: "oauth", expires_in: 3600 });
    if (url.hostname === "identitytoolkit.googleapis.com") {
      operations.push("auth-delete");
      assert.deepEqual(JSON.parse(options.body), { idToken: "alice-id-token" });
      return Response.json({});
    }
    const body = options.body ? JSON.parse(options.body) : {};
    if (url.pathname.endsWith(":runQuery")) {
      const query = body.structuredQuery;
      assert.equal(query.where.fieldFilter.value.stringValue, "alice");
      if (query.from[0].collectionId === "feed") return Response.json([{ document: { name: prefix + "feed/alice-post" } }]);
      if (query.from[0].collectionId === "users" && query.where.fieldFilter.field.fieldPath === "friends") return Response.json([{ document: { name: prefix + "users/bob" } }]);
      return Response.json([]);
    }
    if (url.pathname.includes("/callDevices")) return Response.json({ documents: [{ name: prefix + "users/alice/callDevices/device1" }] });
    if (url.pathname.endsWith(":commit")) {
      operations.push("cleanup");
      assert(body.writes.some(write => write.delete === prefix + "feed/alice-post"));
      assert(body.writes.some(write => write.delete === prefix + "users/alice/callDevices/device1"));
      assert(body.writes.some(write => write.transform?.document === prefix + "users/bob"));
      assert(!body.writes.some(write => write.delete?.includes("/chats/")));
      return Response.json({});
    }
    if (options.method === "DELETE" && url.pathname.endsWith("/users/alice")) { operations.push("profile-delete"); return Response.json({}); }
    throw Error("Unexpected cleanup operation");
  };
  try {
    assert.deepEqual(await deleteAccountData(env, "alice", "alice-id-token"), { done: true });
    assert.deepEqual(operations, ["cleanup", "profile-delete", "auth-delete"]);
  } finally { globalThis.fetch = originalFetch; }
});
