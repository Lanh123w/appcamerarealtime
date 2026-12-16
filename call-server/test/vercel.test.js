import test from "node:test";
import assert from "node:assert/strict";
import health from "../api/health.js";
import ice from "../api/ice.js";
import notify from "../api/calls/notify.js";
import deleteAccount from "../api/account/delete.js";

test("Vercel health entry point works after a rewrite", async () => {
  const response = await health.fetch(new Request("https://example.test/api/health"));
  assert.equal(response.status, 200);
  assert.deepEqual(await response.json(), { ok: true });
});

test("Vercel entry points retain authentication and method checks", async () => {
  for (const [handler, path] of [[ice, "ice"], [notify, "calls/notify"], [deleteAccount, "account/delete"]]) {
    const unauthenticated = await handler.fetch(new Request(`https://example.test/api/${path}`, {
      method: "POST", body: "{}"
    }));
    assert.equal(unauthenticated.status, 401);
    assert.equal(unauthenticated.headers.get("cache-control"), "no-store");
    const wrongMethod = await handler.fetch(new Request(`https://example.test/api/${path}`));
    assert.equal(wrongMethod.status, 404);
  }
});

test("Vercel entry point forwards the authorization header", async () => {
  const response = await ice.fetch(new Request("https://example.test/api/ice", {
    method: "POST", headers: { Authorization: "Bearer invalid-token" }, body: "{}"
  }));
  assert.equal(response.status, 401);
  assert.deepEqual(await response.json(), { error: "Invalid Firebase token" });
});
