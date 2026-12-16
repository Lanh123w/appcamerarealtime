export class HttpError extends Error {
  constructor(status, message) { super(message); this.status = status; }
}

export function requireDeletionConfirmation(confirmation, authTime, now = Date.now()) {
  if (confirmation !== "DELETE" || !Number.isFinite(authTime) || now / 1000 - authTime > 300 || authTime > now / 1000 + 10) {
    throw new HttpError(401, "Recent authentication and explicit confirmation required");
  }
}

export function documentId(value) {
  if (typeof value !== "string" || !/^[A-Za-z0-9_-]{1,128}$/.test(value)) {
    throw new HttpError(400, "Invalid document ID");
  }
  return value;
}

export const terminalStatuses = new Set(["accepted", "ended", "cancelled", "rejected", "missed"]);

export function validateCall(call, participants, uid, now = Date.now()) {
  if (!Array.isArray(participants) || !participants.includes(uid) ||
      !participants.includes(call.callerUid) || !participants.includes(call.calleeUid) ||
      call.callerUid === call.calleeUid || ![call.callerUid, call.calleeUid].includes(uid)) {
    throw new HttpError(403, "Not a call participant");
  }
  if (call.status === "ringing") {
    if (uid !== call.callerUid) throw new HttpError(403, "Only caller can ring");
    const age = now - Date.parse(call.createdAt);
    if (!Number.isFinite(age) || age < -5000 || age >= 30000) throw new HttpError(410, "Call expired");
  } else if (!terminalStatuses.has(call.status)) {
    throw new HttpError(409, "Unsupported call status");
  }
  return call.status;
}

export function buildMessage(call, chatId, callId, token, now = Date.now()) {
  const ringing = call.status === "ringing";
  const ttl = ringing ? Math.max(1, Math.min(30, Math.ceil((Date.parse(call.createdAt) + 30000 - now) / 1000))) : 30;
  return {
    message: {
      token,
      data: {
        type: ringing ? "call" : "call_state",
        chatId, callId,
        callerUid: call.callerUid,
        calleeUid: call.calleeUid,
        callerName: call.callerName || "Người dùng",
        isVideo: String(call.isVideo === true),
        status: call.status,
        expiresAt: String(Date.parse(call.createdAt) + 30000)
      },
      android: { priority: "HIGH", ttl: `${ttl}s`, collapse_key: callId, restricted_package_name: "com.locketapp.locket_app" }
    }
  };
}

export function normalizeIceServers(input) {
  if (!Array.isArray(input) || input.length > 20) throw new HttpError(502, "Invalid TURN response");
  const servers = input.map(server => {
    const urls = Array.isArray(server.urls) ? server.urls : [server.urls];
    if (!urls.length || urls.some(url => typeof url !== "string" || !/^(stun|turn|turns):[^\s]+$/.test(url))) {
      throw new HttpError(502, "Invalid ICE URL");
    }
    if (urls.some(url => /^turns?:/.test(url)) && (!server.username || !server.credential)) {
      throw new HttpError(502, "Missing TURN credentials");
    }
    return { urls, ...(server.username ? { username: server.username, credential: server.credential } : {}) };
  });
  if (!servers.some(server => server.urls.some(url => /^turns?:/.test(url)))) {
    throw new HttpError(503, "TURN not configured");
  }
  return servers;
}
