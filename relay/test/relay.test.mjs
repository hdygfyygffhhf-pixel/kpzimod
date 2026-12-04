import assert from "node:assert/strict";
import dgram from "node:dgram";
import { once } from "node:events";
import { mkdtemp, rm, readFile } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { test } from "node:test";
import { WebSocket } from "ws";
import { createRelay } from "../server.mjs";

function inbox(emitter, event) {
  const queue = [];
  const pending = [];
  emitter.on(event, (message) => {
    if (pending.length) pending.shift()(message);
    else queue.push(message);
  });
  return async () => {
    if (queue.length) return queue.shift();
    let finish;
    const result = new Promise((resolve) => { finish = resolve; pending.push(resolve); });
    const timeout = setTimeout(() => finish(null), 2500);
    const packet = await result;
    clearTimeout(timeout);
    assert.ok(packet, `Timed out waiting for ${event}`);
    return packet;
  };
}

async function fixture(t) {
  const logDir = await mkdtemp(join(tmpdir(), "kpzi-relay-test-"));
  const relay = await createRelay({ httpPort: 0, udpHost: "127.0.0.1", udpPort: 0, publicHost: "127.0.0.1", logDir });
  const base = `http://127.0.0.1:${relay.http.port}`;
  const resources = [];
  t.after(async () => {
    for (const close of resources.reverse()) close();
    await relay.close();
    await rm(logDir, { recursive: true });
  });
  return {
    logDir,
    async api(method, path, data, token, expected = 200) {
      const response = await fetch(base + "/api/coop" + path, {
        method,
        headers: { "content-type": "application/json", ...(token && { authorization: `Bearer ${token}` }) },
        body: method === "POST" ? JSON.stringify(data ?? {}) : undefined,
      });
      const result = await response.json();
      assert.equal(response.status, expected, JSON.stringify(result));
      return result;
    },
    page: (path) => fetch(base + "/api/coop" + path),
    async openUdp() {
      const udp = dgram.createSocket("udp4");
      const recv = inbox(udp, "message");
      udp.connect(relay.udp.port, "127.0.0.1");
      await once(udp, "connect");
      resources.push(() => udp.close());
      return { recv, send: (packet) => udp.send(packet) };
    },
    async openWs() {
      const socket = new WebSocket(`ws://127.0.0.1:${relay.http.port}/api/coop/ws`);
      const recv = inbox(socket, "message");
      await once(socket, "open");
      resources.push(() => socket.terminate());
      return { recv, send: (packet) => socket.send(packet) };
    },
  };
}

const hostName = "โฮสต์";
const gameVersion = "1.6.15.3";
const makeRoom = (api, options = {}) => api("POST", "/rooms", {
  hostName, roomName: "ฟาร์มทดสอบ 🌻", gameVersion, maxPlayers: 16, ...options,
}, null, 201);
const joinGuest = (api, code, options, token, status = 200) => api("POST", `/rooms/${code}/join`, {
  gameVersion, name: "เพื่อน", ...options,
}, token, status);
const hello = (kind, token) => Buffer.concat([Buffer.from([0x4b, kind]), Buffer.from(token, "ascii")]);
const data = (kind, payload) => Buffer.concat([Buffer.from([0x4b, kind]), Buffer.from(payload)]);
const routed = (kind, id, payload) => {
  const prefix = Buffer.from([0x4b, kind, 0, 0, 0, 0]);
  prefix.writeUInt32BE(id, 2);
  return Buffer.concat([prefix, Buffer.from(payload)]);
};

test("private room supports 16 concurrent members, start checks ready and the QR page works", async (t) => {
  const { api, page } = await fixture(t);
  const host = await makeRoom(api, { pin: "908223", isPublic: false });
  const path = `/rooms/${host.code}`;
  assert.equal(host.pin, "908223");
  assert.equal((await api("GET", "/rooms/public")).rooms.length, 0);
  assert.equal((await joinGuest(api, host.code, {}, null, 403)).error, "pin_required");
  assert.equal((await joinGuest(api, host.code, { pin: host.pin, gameVersion: "1.0" }, null, 409)).hostVersion, gameVersion);
  const guests = await Promise.all(Array.from({ length: 15 }, (_, n) =>
    joinGuest(api, host.code, { pin: host.pin, name: `เพื่อน ${n + 1}` })));
  assert.equal(new Set(guests.map((ticket) => ticket.memberId)).size, 15);
  assert.equal((await joinGuest(api, host.code, { pin: host.pin }, null, 409)).error, "full");
  const res = await api("GET", path + "/lobby", null, host.token);
  assert.equal(res.players.length, 16);
  assert.equal(res.room.state, "full");
  assert.equal((await joinGuest(api, host.code, {}, guests[0].token)).memberId, guests[0].memberId);
  assert.equal((await api("POST", path + "/start", {}, host.token, 409)).error, "not_ready");
  await Promise.all(guests.map(({ token }) => api("POST", path + "/ready", { ready: true }, token)));
  assert.equal((await api("POST", path + "/start", {}, host.token)).room.started, true);
  const qr = await page("/j/" + host.code);
  assert.equal(qr.status, 200);
  assert.match(await qr.text(), new RegExp(host.code));
  await api("POST", path + "/leave", {}, host.token);
  assert.equal((await api("GET", `/rooms?codes=${host.code}`)).rooms[0].state, "closed");
});

test("UDP game traffic works bidirectionally with 15 guests, and a guest can use WebSocket", async (t) => {
  const { api, openUdp, openWs } = await fixture(t);
  const host = await makeRoom(api);
  const path = `/rooms/${host.code}`;
  const hostUdp = await openUdp();
  hostUdp.send(hello(1, host.token));
  assert.deepEqual(await hostUdp.recv(), Buffer.from([0x4b, 0x81]));
  assert.equal((await api("GET", path)).room.hostOnline, true);

  const guests = [];
  for (let i = 0; i < 15; i++) {
    const ticket = await joinGuest(api, host.code, { name: "เพื่อน " + (i + 1) });
    const connection = await (i === 14 ? openWs() : openUdp());
    connection.send(hello(2, ticket.token));
    const clientOk = await connection.recv();
    assert.equal(clientOk[1], 0x82);
    const id = clientOk.readUInt32BE(2);
    assert.deepEqual(await hostUdp.recv(), routed(0x83, id, ""));
    guests.push({ connection, id });
  }
  assert.equal(new Set(guests.map(({ id }) => id)).size, 15);
  for (const { connection, id } of guests) {
    connection.send(data(0x10, "guest packet"));
    assert.deepEqual(await hostUdp.recv(), routed(0x11, id, "guest packet"));
    hostUdp.send(routed(0x11, id, "host reply"));
    assert.deepEqual(await connection.recv(), data(0x10, "host reply"));
  }
  await api("POST", path + "/leave", {}, host.token);
  assert.deepEqual(await hostUdp.recv(), Buffer.from([0x4b, 0x3f]));
  for (const { connection } of guests) assert.deepEqual(await connection.recv(), Buffer.from([0x4b, 0x3f]));
});

test("chat, voice, PIN refusal and diagnostic upload match the app protocol", async (t) => {
  const { api, openWs, logDir } = await fixture(t);
  const host = await makeRoom(api, { voiceEnabled: true, chatEnabled: true });
  const guest = await joinGuest(api, host.code);
  const path = `/rooms/${host.code}`;
  assert.equal((await api("GET", path + "/lobby", null, null, 401)).error, "unauthorized");
  assert.equal((await api("GET", "/rooms/public?q=" + encodeURIComponent("ฟาร์มทดสอบ"))).rooms[0].code, host.code);
  const post = await api("POST", path + "/chat", { text: "สวัสดี 🌱" }, host.token, 201);
  assert.equal(post.message.senderId, host.memberId);
  assert.ok(post.message.at > 0);
  assert.deepEqual((await api("GET", path + "/chat?after=0", null, guest.token)).messages, [post.message]);
  assert.deepEqual((await api("GET", path + "/chat?after=" + post.message.id, null, guest.token)).messages, []);

  const talker = await openWs();
  const listener = await openWs();
  talker.send(hello(0x40, host.token));
  listener.send(hello(0x40, guest.token));
  assert.deepEqual(await talker.recv(), Buffer.from([0x4b, 0xc0, 0, 0, 0, 0, 0]));
  assert.deepEqual(await listener.recv(), Buffer.from([0x4b, 0xc0, 0, 0, 0, 0, 0]));
  assert.equal((await api("POST", path + "/mic", { mic: true }, host.token)).micOn, true);
  const audio = Buffer.alloc(640, 79);
  talker.send(data(0x41, audio));
  assert.deepEqual(await listener.recv(), routed(0xc1, host.memberId, audio));
  const speaking = (await api("GET", path + "/lobby", null, guest.token)).players[0];
  assert.ok(speaking.inVoice && speaking.micOn && speaking.speaking);
  await api("POST", path + "/mic", { mic: false }, host.token);
  assert.equal((await api("GET", path + "/lobby", null, guest.token)).players[0].speaking, false);
  await api("POST", path + "/leave", {}, host.token);
  assert.deepEqual(await listener.recv(), Buffer.from([0x4b, 0xc2]));

  const pinRoom = await makeRoom(api, { pin: "837624", isPublic: false });
  for (let attempt = 0; attempt < 5; attempt++) {
    assert.equal((await joinGuest(api, pinRoom.code, { pin: "999999" }, null, 403)).error, "bad_pin");
  }
  assert.equal((await joinGuest(api, pinRoom.code, { pin: pinRoom.pin }, null, 429)).error, "pin_locked");
  const report = await api("POST", "/logs", { app: "1.0.23", mod: "1.2.4", log: "QA test" }, null, 201);
  assert.match(await readFile(join(logDir, report.id + ".txt"), "utf8"), /QA test/);
});

test("required mods preserve PIN privacy and only admit matching enabled manifests", async (t) => {
  const { api } = await fixture(t);
  const mods = [{ id: "Author.Tools", name: "Tools", version: "2.1.0-beta.1", author: "Author",
    url: "https://www.nexusmods.com/stardewvalley/mods/123", updateKeys: ["Nexus:123"] }];
  const modRules = { exactVersions: true, onlyAllowed: true, smapiVersion: "4.3.2.5", mods };
  const create = { roomName: "Test", gameVersion: "1.6.15.3", isPublic: false, pin: "123321", modRules };
  assert.equal((await api("GET", "/health")).requiredMods, true);
  const { code, token } = await api("POST", "/rooms", create, null, 201);
  const info = await api("GET", `/rooms/${code}`);
  assert.equal(info.room.requiresMods, true);
  assert.equal(info.room.modRules, undefined);
  const join = (data, status = 409, rejoin = null) => api("POST", `/rooms/${code}/join`, data, rejoin, status);
  const payload = { gameVersion: "1.6.15.3", pin: "123321", name: "Guest" };
  assert.equal((await join({ ...payload, pin: "" }, 403)).error, "pin_required");
  assert.equal((await join({ ...payload, pin: "000001" }, 403)).error, "bad_pin");
  assert.equal((await join(payload)).room.modRules.mods[0].id, "Author.Tools");
  assert.equal((await join({ ...payload, gameVersion: "1.6.14" })).error, "required_mods");
  const enabled = [{ id: "author.tools", version: "2.1.0-beta.1" }];
  const request = (enabled, smapiVersion = "4.3.2.5") => ({ ...payload, modCheck: { enabled, smapiVersion } });
  assert.equal((await join(request([]))).error, "required_mods");
  assert.equal((await join(request(enabled, "4.3.2.1"))).error, "required_mods");
  assert.equal((await join(request([{ ...enabled[0], version: "2.1.0" }]))).error, "required_mods");
  assert.equal((await join(request([...enabled, { id: "Extra.Mod", version: "1.0.0" }]))).error, "required_mods");
  assert.equal((await api("GET", `/rooms/${code}/lobby`, null, token)).players.length, 1);
  const guest = await join(request(enabled), 200);
  assert.equal(guest.room.modRules.mods.length, 1);
  assert.equal((await join(payload, 409, guest.token)).error, "required_mods");
  assert.equal((await join(request(enabled), 200, guest.token)).memberId, guest.memberId);
  assert.equal((await api("POST", "/rooms", { ...create, modRules: { ...modRules,
    mods: [{ ...mods[0], url: "https://www.nexusmods.com.evil.invalid/stardewvalley/mods/123" }] } }, null, 400)).error, "bad_mod_rules");
});

test("private-farm grants are host-only, tied to a room, require the correct game version and expire on redemption", async (t) => {
  const { api } = await fixture(t);
  assert.equal((await api("GET", "/health")).friendGrants, true);
  const room = await makeRoom(api, { pin: "908223", isPublic: false });
  const other = await makeRoom(api, { pin: "823454", isPublic: false });
  const path = `/rooms/${room.code}`;
  assert.ok(room.room.createdAt > 0);
  await api("POST", path + "/friend-grant", {}, null, 401);
  const member = await joinGuest(api, room.code, { pin: room.pin });
  await api("POST", path + "/friend-grant", {}, member.token, 403);
  const { grant } = await api("POST", path + "/friend-grant", {}, room.token, 201);
  assert.equal(grant.length, 43);
  assert.equal((await joinGuest(api, other.code, { friendGrant: grant }, null, 403)).error, "friend_grant_expired");
  assert.equal((await joinGuest(api, room.code, { friendGrant: grant, gameVersion: "1.0" }, null, 409)).error, "version_mismatch");
  const joined = await joinGuest(api, room.code, { friendGrant: grant });
  assert.equal(joined.pin, undefined);
  assert.equal((await joinGuest(api, room.code, { friendGrant: grant }, null, 403)).error, "friend_grant_expired");
  const { grant: revoked } = await api("POST", path + "/friend-grant", {}, room.token, 201);
  await api("POST", path + "/friend-revoke", { grant: revoked }, member.token, 403);
  await api("POST", path + "/friend-revoke", { grant: revoked }, room.token);
  assert.equal((await joinGuest(api, room.code, { friendGrant: revoked }, null, 403)).error, "friend_grant_expired");
  const { grant: unused } = await api("POST", path + "/friend-grant", {}, room.token, 201);
  await api("POST", path + "/leave", {}, room.token);
  assert.equal((await joinGuest(api, room.code, { friendGrant: unused }, null, 410)).error, "closed");
});
