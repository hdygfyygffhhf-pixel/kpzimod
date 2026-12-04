import http from "node:http";
import { createHash, randomBytes, randomInt, scrypt, timingSafeEqual } from "node:crypto";
import { mkdir, readdir, unlink, writeFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import { join, resolve } from "node:path";
import { promisify } from "node:util";
import { attachTransport, hostOnline, inGame } from "./transport.mjs";

import { parseRequiredMods, matchesRequiredMods } from "./required-mods.mjs";

const VERSION = "1.7.2";
const FRIEND_GRANT_TTL_MS = 600_000;
const grantKey = (value) => createHash("sha256").update(value).digest("hex");
const MOD_REQUEST_LIMIT = 256 * 1024;
const MAX_PLAYERS = 16;
const ROOM_LIMIT = 400;
const MEMBER_STALE = 35_000;
const HOST_STALE = 120_000;
const CLOSED_KEEP = 7_200_000;
const DAY = 86_400_000;
const TAGS = new Set(["coop", "chill", "coop_en", "decor", "chat", "quest"]);
const FARMS = new Set(["standard", "riverland", "forest", "hilltop", "wilderness", "four_corners", "beach", "meadowlands"]);
const SIX_DIGITS = /^\d{6}$/;
const segmenter = new Intl.Segmenter("th", { granularity: "grapheme" });
const hash = promisify(scrypt);
const finiteVersion = (value) => typeof value === "string" && /^[0-9][0-9A-Za-z.+-]{0,23}$/.test(value);

function cleanName(value, max) {
  if (typeof value !== "string") return "";
  const normalized = value.normalize("NFC").replace(/[\u0000-\u001f\u007f-\u009f\u200b\u200c\u200e\u200f\u202a-\u202e<>"'\\]/g, "").replace(/\s+/g, " ").trim();
  return Array.from(segmenter.segment(normalized), ({ segment }) => segment).slice(0, max).join("").slice(0, max * 8).trimEnd();
}

class RateLimit {
  entries = new Map();

  allow(scope, key, count, within = 60_000, { countRequest = true } = {}) {
    const id = `${scope}:${key}`;
    const now = Date.now();
    const live = (this.entries.get(id)?.values ?? []).filter((at) => now - at < within);
    if (live.length >= count) return false;
    if (countRequest) {
      live.push(now);
      this.entries.set(id, { values: live, expires: now + within });
    }
    return true;
  }

  sweep(now) {
    for (const [id, entry] of this.entries) if (entry.expires <= now) this.entries.delete(id);
  }
}

class RequestError extends Error {
  constructor(status, code) {
    super(code);
    this.status = status;
  }
}

function json(res, status, data) {
  res.writeHead(status, { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" });
  res.end(JSON.stringify(data));
}

async function body(req, limit = 4096) {
  if (Number(req.headers["content-length"] ?? 0) > limit) throw new RequestError(413, "body_too_large");
  const chunks = [];
  let size = 0;
  for await (const part of req) {
    size += part.length;
    if (size > limit) throw new RequestError(413, "body_too_large");
    chunks.push(part);
  }
  if (!size) return {};
  try {
    const data = JSON.parse(Buffer.concat(chunks).toString("utf8"));
    if (!data || typeof data !== "object" || Array.isArray(data)) throw new Error();
    return data;
  } catch {
    throw new RequestError(400, "invalid_json");
  }
}

function roomPage(res, room, code) {
  const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
  })[c]);
  const nonce = randomBytes(18).toString("base64");
  res.writeHead(room && !room.closed ? 200 : 404, {
    "Content-Type": "text/html; charset=utf-8",
    "Cache-Control": "no-store",
    "Content-Security-Policy": `default-src 'none'; style-src 'unsafe-inline'; script-src 'nonce-${nonce}'`,
  });
  const title = room?.closed || !room ? "ห้องนี้ปิดแล้ว" : room.roomName;
  res.end(`<!doctype html><html lang="th"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>เล่นด้วยกัน · Kpzi</title>
<style>body{font:16px system-ui;margin:0;background:#f7f4eb;color:#252f27}main{max-width:450px;margin:12vh auto;padding:24px}strong{font-size:40px;letter-spacing:.1em}button{padding:12px 16px;border:0;border-radius:10px;background:#315b49;color:white;font:inherit;cursor:pointer}</style>
<main><h1>${esc(title)}</h1><p>เปิด Kpzi Mod Manager แล้วใส่รหัสห้อง</p><p><strong id="code">${esc(code)}</strong></p><button id="copy">คัดลอกรหัส</button><p id="status" role="status"></p></main>
<script nonce="${nonce}">document.getElementById('copy').onclick=async()=>{try{await navigator.clipboard.writeText(document.getElementById('code').textContent);document.getElementById('status').textContent='คัดลอกแล้ว'}catch{document.getElementById('status').textContent='แตะค้างที่รหัสเพื่อคัดลอก'}}</script></html>`);
}

export async function createRelay({
  httpHost = "127.0.0.1",
  httpPort = 4110,
  udpHost = "0.0.0.0",
  udpPort = 24650,
  publicHost,
  publicWs,
  trustProxy = false,
  logDir = "./uploaded-logs",
} = {}) {
  if (typeof publicHost !== "string" || !/^(?:[a-zA-Z0-9-]+\.)*[a-zA-Z0-9-]+$/.test(publicHost)) {
    throw new Error("Set COOP_PUBLIC_HOST to the public IPv4 address or hostname.");
  }
  const ws = new URL(publicWs ?? `wss://${publicHost}/api/coop/ws`);
  if (!["ws:", "wss:"].includes(ws.protocol) || ws.username || ws.password) throw new Error("Invalid COOP_PUBLIC_WS.");
  const relay = { host: publicHost, port: udpPort, ws: ws.href };
  const limits = new RateLimit();
  const rooms = new Map();
  const tokens = new Map();
  let lastLogSweep = 0;

  function clientIp(req) {
    const direct = req.socket.remoteAddress?.replace(/^::ffff:/, "") ?? "";
    if (!trustProxy || !["127.0.0.1", "::1"].includes(direct)) return direct;
    return req.headers["x-forwarded-for"]?.split(",").at(-1)?.trim() || direct;
  }

  function findMember(token) {
    const entry = tokens.get(token);
    if (!entry || entry.room.closed || !entry.room.members.has(entry.member.id)) return null;
    return entry;
  }

  function auth(req, room) {
    const token = /^Bearer ([A-Za-z0-9_-]{32})$/.exec(req.headers.authorization ?? "")?.[1];
    const entry = findMember(token);
    return entry?.room === room ? entry?.member ?? null : null;
  }

  function liveMembers(room) {
    const now = Date.now();
    return [...room.members.values()].filter((member) =>
      member.isHost || now - member.seen < MEMBER_STALE || inGame(room, member));
  }

  function roomInfo(room) {
    const players = room.closed ? 0 : liveMembers(room).length;
    return {
      code: room.code, roomName: room.roomName, hostName: room.hostName, gameVersion: room.gameVersion,
      players, maxPlayers: room.maxPlayers, createdAt: room.createdAt, started: room.started, hostOnline: !room.closed && hostOnline(room),
      state: room.closed ? "closed" : players >= room.maxPlayers ? "full" : "open",
      tag: room.tag, farmType: room.farmType, isPublic: room.isPublic, hasPin: Boolean(room.pin),
      chatEnabled: room.chatEnabled, voiceEnabled: room.voiceEnabled,
      ...(room.modRules && { requiresMods: true }),
    };
  }

  function lobby(room, member) {
    const now = Date.now();
    return {
      room: { ...roomInfo(room), ...(room.modRules && { modRules: room.modRules }) }, you: member ? { id: member.id, isHost: member.isHost } : null,
      players: liveMembers(room).map((p) => ({
        id: p.id, name: p.name, isHost: p.isHost, ready: p.ready, online: true,
        inGame: Boolean(inGame(room, p)), inVoice: Boolean(p.voice), micOn: p.micOn,
        speaking: Boolean(p.micOn && !p.serverMuted && p.voice && now - p.voice.audioAt < 700),
        serverMuted: p.serverMuted, serverDeafened: p.serverDeafened, selfDeafened: p.selfDeafened,
        latencyMs: now - p.qualityAt < 25_000 ? p.latencyMs : null,
      })),
    };
  }

  function ticket(room, member, pin) {
    return { code: room.code, token: member.token, memberId: member.id, room: { ...roomInfo(room), ...(room.modRules && { modRules: room.modRules }) }, relay, ...(pin && { pin }) };
  }

  function addMember(room, name, isHost) {
    const member = {
      id: room.nextMemberId++, token: randomBytes(24).toString("base64url"),
      name, isHost, ready: isHost, seen: Date.now(), lastChatAt: 0,
      game: null, voice: null, micOn: false, muteRevision: 0,
      serverMuted: false, serverDeafened: false, selfDeafened: false, latencyMs: null, qualityAt: 0,
    };
    room.members.set(member.id, member);
    tokens.set(member.token, { room, member });
    return member;
  }

  function dropMember(room, member, kicked = false) {
    transport.dropMember(room, member, kicked);
    room.members.delete(member.id);
    tokens.delete(member.token);
  }

  function closeRoom(room) {
    if (room.closed) return;
    room.closed = Date.now();
    transport.closeRoom(room);
    for (const member of room.members.values()) tokens.delete(member.token);
    room.members.clear();
    room.chat.length = 0;
    room.pin = null;
    room.friendGrants.clear();
  }

  async function createRoom(req, res, ip) {
    const data = await body(req, MOD_REQUEST_LIMIT);
    let modRules;
    try { modRules = parseRequiredMods(data.modRules); }
    catch { throw new RequestError(400, "bad_mod_rules"); }
    if (!finiteVersion(data.gameVersion)) throw new RequestError(400, "bad_game_version");
    const isPublic = data.isPublic !== false;
    if (!isPublic && !SIX_DIGITS.test(String(data.pin ?? ""))) throw new RequestError(400, "bad_pin_format");
    if (!limits.allow("create", ip, 12, 3_600_000)) throw new RequestError(429, "rate_limited");
    const pinText = isPublic ? null : String(data.pin);
    const salt = pinText ? randomBytes(16) : null;
    const pin = salt ? { salt, bytes: await hash(pinText, salt, 32) } : null;
    const active = [...rooms.values()].filter((room) => !room.closed);
    if (active.length >= ROOM_LIMIT) throw new RequestError(503, "server_busy");
    if (active.filter((room) => room.ip === ip).length >= 3) throw new RequestError(409, "too_many_rooms");
    let code;
    do { code = String(randomInt(0, 1_000_000)).padStart(6, "0"); } while (rooms.has(code));
    const now = Date.now();
    const room = {
      code, ip, roomName: cleanName(data.roomName, 24) || "ฟาร์มใหม่",
      hostName: cleanName(data.hostName, 20) || "โฮสต์", gameVersion: data.gameVersion,
      maxPlayers: Math.min(MAX_PLAYERS, Math.max(2, Number.parseInt(data.maxPlayers, 10) || 4)),
      tag: TAGS.has(data.tag) ? data.tag : null, farmType: FARMS.has(data.farmType) ? data.farmType : null,
      isPublic, pin, modRules, pinFailCount: 0, pinFailAt: 0,
      chatEnabled: data.chatEnabled === true, voiceEnabled: data.voiceEnabled === true,
      started: false, closed: 0, createdAt: now, hostEndpoint: null, hostGameSeen: 0,
      nextMemberId: 1, nextSessionId: 1, nextMessageId: 1,
      members: new Map(), friendGrants: new Map(), chat: [], bytes: 3_000_000, budgetAt: now,
    };
    const host = addMember(room, room.hostName, true);
    rooms.set(code, room);
    json(res, 201, ticket(room, host, pinText));
  }

  async function joinRoom(req, res, room, ip) {
    if (!limits.allow("join", ip, 30)) throw new RequestError(429, "rate_limited");
    const data = await body(req, room.modRules ? MOD_REQUEST_LIMIT : undefined);
    if (room.closed) throw new RequestError(410, "closed");
    if (!room.modRules && (data.gameVersion || data.friendGrant) && data.gameVersion !== room.gameVersion) {
      return json(res, 409, { error: "version_mismatch", hostVersion: room.gameVersion });
    }
    const existing = auth(req, room);
    const alreadySeated = existing && liveMembers(room).includes(existing);
    const modsMatch = existing?.isHost || ((!room.modRules || data.gameVersion === room.gameVersion) && matchesRequiredMods(room.modRules, data.modCheck, data.gameVersion));
    const modReview = () => json(res, 409, {
      error: "required_mods", room: { ...roomInfo(room), modRules: room.modRules },
    });
    if (alreadySeated) {
      if (!modsMatch) return modReview();
      existing.seen = Date.now();
      return json(res, 200, ticket(room, existing));
    }
    const suppliedGrant = typeof data.friendGrant === "string" ? data.friendGrant : "";
    const grant = /^[A-Za-z0-9_-]{43}$/.test(suppliedGrant) ? grantKey(suppliedGrant) : null;
    const granted = grant !== null && (room.friendGrants.get(grant) ?? 0) > Date.now();
    if (suppliedGrant && !granted) throw new RequestError(403, "friend_grant_expired");
    if (granted && room.started && !hostOnline(room)) throw new RequestError(409, "host_offline");
    if (room.pin && !granted) {
      const supplied = String(data.pin ?? "");
      if (!supplied) throw new RequestError(403, "pin_required");
      const checkAttempts = () => {
        if (Date.now() - room.pinFailAt >= 60_000) room.pinFailCount = 0;
        if (room.pinFailCount >= 5 || !limits.allow("pin", ip, 5, 60_000, { countRequest: false })) {
          throw new RequestError(429, "pin_locked");
        }
      };
      checkAttempts();
      const document = room.pin;
      const correct = SIX_DIGITS.test(supplied) && timingSafeEqual(await hash(supplied, document.salt, 32), document.bytes);
      if (room.closed) throw new RequestError(410, "closed");
      checkAttempts();
      if (!correct) {
        limits.allow("pin", ip, 5);
        room.pinFailCount++;
        room.pinFailAt = Date.now();
        throw new RequestError(403, "bad_pin");
      }
    }
    const present = liveMembers(room);
    if (present.length >= room.maxPlayers) return json(res, 409, { error: "full", room: roomInfo(room) });
    if (!modsMatch) return modReview();
    for (const member of room.members.values()) if (!present.includes(member) && member !== existing) dropMember(room, member);
    if (granted) room.friendGrants.delete(grant);
    const member = existing && room.members.has(existing.id) ? existing :
      addMember(room, cleanName(data.name, 20) || `ผู้เล่น ${room.nextMemberId}`, false);
    member.seen = Date.now();
    json(res, 200, ticket(room, member));
  }

  async function roomAction(req, res, url, room, action, member) {
    if (!member) throw new RequestError(401, "unauthorized");
    member.seen = Date.now();
    if (req.method === "GET" && action === "lobby") return json(res, 200, lobby(room, member));
    if (req.method === "GET" && action === "chat") {
      if (!room.chatEnabled) throw new RequestError(403, "chat_disabled");
      return json(res, 200, { messages: room.chat.filter(({ id }) => id > (Number(url.searchParams.get("after")) || 0)) });
    }
    if (req.method !== "POST") throw new RequestError(404, "not_found");
    const data = await body(req);
    if (room.closed || !room.members.has(member.id)) throw new RequestError(410, "closed");
    if (action === "friend-revoke") {
      if (!member.isHost) throw new RequestError(403, "host_required");
      if (typeof data.grant !== "string" || !/^[A-Za-z0-9_-]{43}$/.test(data.grant)) {
        throw new RequestError(400, "bad_grant");
      }
      room.friendGrants.delete(grantKey(data.grant));
      return json(res, 200, { ok: true });
    }
    if (action === "friend-grant") {
      if (!member.isHost) throw new RequestError(403, "host_required");
      for (const [key, until] of room.friendGrants) {
        if (until <= Date.now()) room.friendGrants.delete(key);
      }
      if (room.friendGrants.size >= 32) throw new RequestError(429, "rate_limited");
      const grant = randomBytes(32).toString("base64url");
      room.friendGrants.set(grantKey(grant), Date.now() + FRIEND_GRANT_TTL_MS);
      return json(res, 201, { grant });
    }
    if (action === "heartbeat") return json(res, 200, { ok: true, room: roomInfo(room) });
    if (action === "leave") {
      if (member.isHost) closeRoom(room);
      else dropMember(room, member);
      return json(res, 200, { ok: true });
    }
    if (action === "ready") {
      if (!member.isHost) member.ready = data.ready === true;
      return json(res, 200, lobby(room, member));
    }
    if (action === "start") {
      if (!member.isHost) throw new RequestError(403, "host_required");
      if (!room.started && liveMembers(room).some((p) => !p.ready)) throw new RequestError(409, "not_ready");
      room.started = true;
      return json(res, 200, lobby(room, member));
    }
    if (action === "mic") {
      if (!room.voiceEnabled) throw new RequestError(403, "voice_disabled");
      if (data.mic === true && member.serverMuted) throw new RequestError(403, "server_muted");
      if (data.mic === true && member.muteRevision !== (data.revision ?? 0)) {
        throw new RequestError(409, "stale_mic_revision");
      }
      member.micOn = data.mic === true && Boolean(member.voice);
      if (!member.micOn && member.voice) member.voice.audioAt = 0;
      return json(res, 200, { ok: true, micOn: member.micOn });
    }
    if (action === "sound") {
      if (!room.voiceEnabled) throw new RequestError(403, "voice_disabled");
      if (typeof data.enabled !== "boolean") throw new RequestError(400, "invalid_sound");
      if (data.enabled && member.serverDeafened) throw new RequestError(403, "server_deafened");
      member.selfDeafened = !data.enabled;
      transport.sendVoicePolicy(member);
      return json(res, 200, { ok: true });
    }
    if (action === "moderate") {
      if (!member.isHost) throw new RequestError(403, "host_required");
      if (!Number.isInteger(data.memberId)) throw new RequestError(400, "invalid_member");
      const guest = room.members.get(data.memberId);
      if (!guest || guest.isHost) throw new RequestError(404, "member_not_found");
      switch (data.action) {
        case "mute":
          if (!guest.serverMuted) guest.muteRevision++;
          guest.serverMuted = true;
          guest.micOn = false;
          if (guest.voice) guest.voice.audioAt = 0;
          break;
        case "unmute": guest.serverMuted = false; break;
        case "deafen": guest.serverDeafened = true; break;
        case "undeafen": guest.serverDeafened = false; break;
        case "kick":
          dropMember(room, guest, true);
          return json(res, 200, { ok: true });
        default: throw new RequestError(400, "invalid_moderation");
      }
      transport.sendVoicePolicy(guest);
      return json(res, 200, { ok: true });
    }
    if (action === "chat") {
      if (!room.chatEnabled) throw new RequestError(403, "chat_disabled");
      const text = typeof data.text === "string" ? data.text.replace(/[\u0000-\u001f\u007f]+/g, " ").trim() : "";
      if (!text || Array.from(text).length > 400) throw new RequestError(400, "invalid_message");
      const at = Date.now();
      if (at - member.lastChatAt < 800) throw new RequestError(429, "rate_limited");
      member.lastChatAt = at;
      const message = { id: room.nextMessageId++, senderId: member.id, senderName: member.name, text, at };
      room.chat.push(message);
      if (room.chat.length > 80) room.chat.shift();
      return json(res, 201, { message });
    }
    throw new RequestError(404, "not_found");
  }

  async function saveLog(req, res, ip) {
    if (!limits.allow("log", ip, 5, 3_600_000)) throw new RequestError(429, "rate_limited");
    const data = await body(req, 131_072);
    if (typeof data.log !== "string" || !data.log.trim()) throw new RequestError(400, "invalid_log");
    const day = new Date().toISOString().slice(0, 10).replaceAll("-", "");
    const id = `${day}-${randomBytes(6).toString("hex")}`;
    await mkdir(logDir, { recursive: true, mode: 0o700 });
    const meta = ["app", "mod", "device"].map((key) => `${key}=${cleanName(data[key], 64)}`).join("\n");
    await writeFile(join(logDir, id + ".txt"), `${meta}\n\n${data.log}`, { mode: 0o600, flag: "wx" });
    json(res, 201, { id });
  }

  async function handler(req, res) {
    const url = new URL(req.url, "http://localhost");
    const pathname = url.pathname.replace(/\/+$/, "").replace(/^\/api(?=\/coop(?:\/|$))/, "");
    const parts = pathname.split("/").filter(Boolean);
    const [root, type, code, action] = parts;
    if (root !== "coop" || parts.length > 4) throw new RequestError(404, "not_found");
    const ip = clientIp(req);
    const room = rooms.get(code);
    const member = room && !room.closed ? auth(req, room) : null;
    const perMember = member && req.method === "GET" && action === "lobby";
    if (!(perMember ? limits.allow("lobby", member.token, 150) : limits.allow("api", ip, 240))) {
      throw new RequestError(429, "rate_limited");
    }
    if (req.method === "GET" && pathname === "/coop/health") {
      return json(res, 200, { ok: true, version: VERSION, requiredMods: true, friendGrants: true, relay, rooms: [...rooms.values()].filter((r) => !r.closed).length });
    }
    if (req.method === "POST" && pathname === "/coop/logs") return saveLog(req, res, ip);
    if (req.method === "GET" && type === "j" && SIX_DIGITS.test(code ?? "") && !action) return roomPage(res, room, code);
    if (type !== "rooms") throw new RequestError(404, "not_found");
    if (pathname === "/coop/rooms" && req.method === "POST") return createRoom(req, res, ip);
    if (pathname === "/coop/rooms" && req.method === "GET") {
      const codes = (url.searchParams.get("codes") ?? "").split(",").filter((c) => SIX_DIGITS.test(c)).slice(0, 64);
      return json(res, 200, { rooms: codes.map((c) => rooms.has(c) ? roomInfo(rooms.get(c)) :
        { code: c, state: "closed", players: 0, maxPlayers: 0, started: false, hostOnline: false }) });
    }
    if (pathname === "/coop/rooms/public" && req.method === "GET") {
      const query = (url.searchParams.get("q") ?? "").slice(0, 80).trim().toLowerCase();
      const tag = url.searchParams.get("tag");
      const onlySpace = url.searchParams.get("space") === "1";
      const list = [...rooms.values()]
        .filter((r) => !r.closed && r.isPublic && (!tag || r.tag === tag))
        .filter((r) => !query || [r.roomName, r.hostName, r.code].some((value) => value.toLowerCase().includes(query)))
        .map(roomInfo)
        .filter((r) => !onlySpace || r.state !== "full")
        .sort((a, b) => Number(a.state === "full") - Number(b.state === "full") || Number(b.hostOnline) - Number(a.hostOnline));
      return json(res, 200, { rooms: list });
    }
    if (!room) throw new RequestError(404, "not_found");
    if (!action && req.method === "GET") return json(res, 200, { room: roomInfo(room) });
    if (room.closed) throw new RequestError(410, "closed");
    if (action === "join" && req.method === "POST") return joinRoom(req, res, room, ip);
    return roomAction(req, res, url, room, action, member);
  }

  const server = http.createServer({ requestTimeout: 10_000, headersTimeout: 8_000, maxHeaderSize: 8192 }, (req, res) => {
    handler(req, res).catch((error) => {
      if (!(error instanceof RequestError)) console.error("Co-op request failed:", error.message);
      if (!res.destroyed && !res.headersSent) json(res, error.status ?? 500, { error: error instanceof RequestError ? error.message : "server_error" });
    });
  });
  const transport = attachTransport({
    server, udpHost, udpPort, findMember, clientIp, limits, roster: (room) => lobby(room, null),
  });
  const address = await transport.listen();
  relay.port = address.port;
  try {
    await new Promise((done, fail) => {
      server.once("error", fail);
      server.listen(httpPort, httpHost, () => { server.off("error", fail); done(); });
    });
  } catch (error) {
    transport.close();
    throw error;
  }

  const cleanup = setInterval(() => {
    const now = Date.now();
    limits.sweep(now);
    for (const [code, room] of rooms) {
      if (room.closed) {
        if (now - room.closed > CLOSED_KEEP) rooms.delete(code);
        continue;
      }
      transport.expire(room, now);
      const host = room.members.get(1);
      if (!host || now - Math.max(host.seen, room.hostGameSeen) > HOST_STALE || now - room.createdAt > DAY) closeRoom(room);
      else for (const member of room.members.values()) {
        if (!member.isHost && now - member.seen > 90_000 && !inGame(room, member)) dropMember(room, member);
      }
    }
    if (now - lastLogSweep > 3_600_000) {
      lastLogSweep = now;
      const cutoff = new Date(now - 7 * DAY).toISOString().slice(0, 10).replaceAll("-", "");
      readdir(logDir).then((files) => Promise.all(files
        .filter((name) => /^\d{8}-[a-f0-9]{12}\.txt$/.test(name) && name.slice(0, 8) < cutoff)
        .map((name) => unlink(join(logDir, name)).catch(() => {}))), () => {});
    }
  }, 4_000).unref();

  return {
    http: server.address(), udp: address,
    async close() {
      clearInterval(cleanup);
      for (const room of rooms.values()) closeRoom(room);
      transport.close();
      server.closeAllConnections();
      await new Promise((done) => server.close(done));
    },
  };
}

if (process.argv[1] && fileURLToPath(import.meta.url) === resolve(process.argv[1])) {
  const port = (key, fallback) => {
    const value = Number(process.env[key] ?? fallback);
    if (!Number.isInteger(value) || value < 1 || value > 65535) throw new Error(`Invalid ${key}`);
    return value;
  };
  const relay = await createRelay({
    httpHost: process.env.COOP_HTTP_HOST,
    httpPort: port("COOP_HTTP_PORT", 4110),
    udpHost: process.env.COOP_UDP_HOST,
    udpPort: port("COOP_UDP_PORT", 24650),
    publicHost: process.env.COOP_PUBLIC_HOST,
    publicWs: process.env.COOP_PUBLIC_WS,
    trustProxy: process.env.COOP_TRUST_PROXY === "1",
    logDir: process.env.COOP_LOG_DIR,
  });
  console.log(`Kpzi relay ${VERSION}: HTTP ${relay.http.address}:${relay.http.port}, UDP ${relay.udp.address}:${relay.udp.port}`);
  for (const signal of ["SIGTERM", "SIGINT"]) process.once(signal, () => relay.close());
}
