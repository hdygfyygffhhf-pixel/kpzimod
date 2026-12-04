import dgram from "node:dgram";
import { randomUUID } from "node:crypto";
import { WebSocket, WebSocketServer } from "ws";

const MAGIC = 0x4b;
const DATA_LIMIT = 1400;
const BYTE_RATE = 1_500_000;
const BURST = 3_000_000;
const HOST_ONLINE_MS = 20_000;
const GAME_IDLE_MS = 90_000;
const VOICE_IDLE_MS = 35_000;
const TOKEN = /^[A-Za-z0-9_-]{32}$/;

function frame(type, id, payload = Buffer.alloc(0)) {
  if (id === undefined) return Buffer.from([MAGIC, type]);
  const packet = Buffer.allocUnsafe(6 + payload.length);
  packet[0] = MAGIC;
  packet[1] = type;
  packet.writeUInt32BE(id, 2);
  payload.copy(packet, 6);
  return packet;
}

export function hostOnline(room) {
  return Boolean(room.hostEndpoint && Date.now() - room.hostGameSeen < HOST_ONLINE_MS);
}

export function inGame(room, member) {
  return member.isHost ? hostOnline(room) :
    member.game && Date.now() - member.game.seen < GAME_IDLE_MS;
}

export function attachTransport({ server, udpHost, udpPort, findMember, clientIp, limits, roster }) {
  const udp = dgram.createSocket("udp4");
  const websocket = new WebSocketServer({ noServer: true, maxPayload: DATA_LIMIT + 8, perMessageDeflate: false });
  const gameEndpoints = new Map();
  const voiceEndpoints = new Map();
  const rosterEndpoints = new Map();
  const rosterRooms = new Map();
  const roomBytes = new Map();

  function send(endpoint, packet) {
    if (!endpoint) return false;
    if (endpoint.socket) {
      if (endpoint.socket.readyState !== WebSocket.OPEN || endpoint.socket.bufferedAmount >= 512 * 1024) return false;
      endpoint.socket.send(packet, () => {});
    } else {
      udp.send(packet, endpoint.port, endpoint.ip, () => {});
    }
    return true;
  }

  function endGame(room, member, notify = true) {
    const link = member.game;
    if (!link) return;
    gameEndpoints.delete(link.endpoint.key);
    member.game = null;
    if (notify) send(room.hostEndpoint, frame(0x30, link.id));
  }

  function endVoice(member, notify = true) {
    if (!member.voice) return;
    const { endpoint } = member.voice;
    voiceEndpoints.delete(endpoint.key);
    member.voice = null;
    member.micOn = false;
    if (notify) send(endpoint, frame(0xc2));
  }

  function policy(type, member) {
    const bytes = Buffer.alloc(7);
    bytes[0] = MAGIC;
    bytes[1] = type;
    bytes[2] = Number(member.serverMuted) | (Number(member.serverDeafened) << 1) | (Number(member.selfDeafened) << 2);
    bytes.writeUInt32BE(member.muteRevision, 3);
    return bytes;
  }

  function sendVoicePolicy(member) {
    if (member.voice) send(member.voice.endpoint, policy(0xc3, member));
  }

  function releaseRoster(key) {
    const binding = rosterEndpoints.get(key);
    if (!binding) return;
    rosterEndpoints.delete(key);
    const peers = rosterRooms.get(binding.room);
    peers.delete(key);
    if (peers.size === 0) {
      rosterRooms.delete(binding.room);
      roomBytes.delete(binding.room);
    }
  }

  function closeRoster(room, member, kicked) {
    for (const [key, peer] of rosterRooms.get(room) ?? []) {
      if (peer.member !== member) continue;
      send(peer.endpoint, Buffer.from([MAGIC, 0xc5, Number(kicked)]));
      peer.endpoint.socket.close();
      releaseRoster(key);
    }
  }

  function rosterFrame(packet, endpoint, now) {
    if (!endpoint.socket) return;
    if (packet[1] === 0x44 && packet.length === 2) {
      const peer = rosterEndpoints.get(endpoint.key);
      if (peer) peer.member.seen = now;
      return;
    }
    if (packet[1] !== 0x43 || rosterEndpoints.has(endpoint.key)) return;
    const binding = acceptsHello(packet, endpoint);
    if (!binding || binding.room.closed) {
      send(endpoint, frame(0xc5));
      endpoint.socket.close();
      return;
    }
    const peer = { ...binding, endpoint, lastSnapshot: null };
    binding.member.seen = now;
    rosterEndpoints.set(endpoint.key, peer);
    if (!rosterRooms.has(binding.room)) rosterRooms.set(binding.room, new Map());
    rosterRooms.get(binding.room).set(endpoint.key, peer);
    endpoint.pingNow();
  }

  // One payload per room per tick, and no steady-state traffic when the roster is unchanged.
  const broadcast = setInterval(() => {
    for (const [room, peers] of rosterRooms) {
      const next = JSON.stringify(roster(room));
      const previous = roomBytes.get(room);
      const bytes = previous?.text === next ? previous :
        { text: next, packet: Buffer.concat([frame(0xc4), Buffer.from(next)]) };
      roomBytes.set(room, bytes);
      for (const peer of peers.values()) {
        if (peer.lastSnapshot !== bytes && send(peer.endpoint, bytes.packet)) peer.lastSnapshot = bytes;
      }
    }
  }, 180).unref();

  function releaseGameEndpoint(endpoint) {
    const binding = gameEndpoints.get(endpoint.key);
    if (!binding) return;
    const { room, member } = binding;
    if (member.isHost) {
      gameEndpoints.delete(endpoint.key);
      room.hostEndpoint = null;
    } else {
      // A reconnect may switch between transports while retaining the same game session.
      gameEndpoints.delete(endpoint.key);
    }
  }

  function closeRoom(room) {
    send(room.hostEndpoint, frame(0x3f));
    if (room.hostEndpoint) gameEndpoints.delete(room.hostEndpoint.key);
    room.hostEndpoint = null;
    for (const member of room.members.values()) {
      send(member.game?.endpoint, frame(0x3f));
      endGame(room, member, false);
      endVoice(member);
      closeRoster(room, member, false);
    }
  }

  function expire(room, now) {
    for (const member of room.members.values()) {
      if (member.game && now - member.game.seen >= GAME_IDLE_MS) endGame(room, member);
      if (member.voice && now - member.voice.seen >= VOICE_IDLE_MS) endVoice(member);
    }
  }

  function budget(room, amount, now) {
    const elapsed = Math.max(0, now - room.budgetAt);
    room.bytes = Math.min(BURST, room.bytes + elapsed * BYTE_RATE / 1000);
    room.budgetAt = now;
    if (room.bytes < amount) return false;
    room.bytes -= amount;
    return true;
  }

  function acceptsHello(packet, endpoint) {
    if (packet.length !== 34 || !limits.allow("hello", endpoint.ip, 120)) return null;
    const token = packet.toString("ascii", 2);
    return TOKEN.test(token) ? findMember(token) : null;
  }

  function gameHello(packet, endpoint, now) {
    const binding = acceptsHello(packet, endpoint);
    const error = (code) => send(endpoint, Buffer.from([MAGIC, 0x84, code]));
    if (!binding) return error(1);
    const { room, member } = binding;
    if (room.closed) return error(4);
    if (member.isHost !== (packet[1] === 0x01)) return error(1);
    if (!member.isHost && !hostOnline(room)) return error(3);

    const old = gameEndpoints.get(endpoint.key);
    if (old && old.member !== member) return error(1);
    if (member.isHost) {
      if (room.hostEndpoint?.key !== endpoint.key && room.hostEndpoint) {
        gameEndpoints.delete(room.hostEndpoint.key);
      }
      room.hostEndpoint = endpoint;
      room.hostGameSeen = now;
      room.started = true;
      send(endpoint, frame(0x81));
    } else {
      if (!member.game) {
        const sessions = [...room.members.values()].filter((guest) => guest.game).length;
        if (sessions >= room.maxPlayers - 1) return error(2);
        member.game = { id: room.nextSessionId++, endpoint, seen: now };
      } else if (member.game.endpoint.key !== endpoint.key) {
        gameEndpoints.delete(member.game.endpoint.key);
      }
      member.game.endpoint = endpoint;
      member.game.seen = now;
      send(endpoint, frame(0x82, member.game.id));
      if (!old) send(room.hostEndpoint, frame(0x83, member.game.id));
    }
    member.seen = now;
    gameEndpoints.set(endpoint.key, binding);
  }

  function voiceFrame(packet, endpoint, now) {
    if (!endpoint.socket) return;
    const type = packet[1];
    if (type === 0x40) {
      const binding = acceptsHello(packet, endpoint);
      if (!binding || binding.room.closed || !binding.room.voiceEnabled) {
        send(endpoint, frame(0xc2));
        return;
      }
      const { member } = binding;
      const old = voiceEndpoints.get(endpoint.key);
      if (old && old.member !== member) return send(endpoint, frame(0xc2));
      if (member.voice?.endpoint.key !== endpoint.key) endVoice(member);
      member.voice ??= { endpoint, seen: now, audioAt: 0, budgetAt: now, frames: 15 };
      member.seen = member.voice.seen = now;
      voiceEndpoints.set(endpoint.key, binding);
      send(endpoint, policy(0xc0, member));
      endpoint.pingNow();
      return;
    }
    const binding = voiceEndpoints.get(endpoint.key);
    if (!binding || binding.room.closed) return;
    const { room, member } = binding;
    const voice = member.voice;
    if (type === 0x42 && packet.length === 2) {
      member.seen = voice.seen = now;
      return;
    }
    if (type !== 0x41 || packet.length !== 642 || member.serverMuted || !member.micOn) return;
    voice.frames = Math.min(15, voice.frames + Math.max(0, now - voice.budgetAt) * 0.06);
    voice.budgetAt = now;
    if (voice.frames < 1) return;
    voice.frames--;
    const listeners = [...room.members.values()].filter((listener) => listener !== member && listener.voice && !listener.serverDeafened && !listener.selfDeafened);
    if (!budget(room, 646 * listeners.length, now)) return;
    member.seen = voice.seen = voice.audioAt = now;
    const audio = frame(0xc1, member.id, packet.subarray(2));
    for (const listener of listeners) send(listener.voice.endpoint, audio);
  }

  function receive(packet, endpoint) {
    if (packet.length < 2 || packet.length > DATA_LIMIT + 8 || packet[0] !== MAGIC) return;
    const now = Date.now();
    const type = packet[1];
    if (type >= 0x40 && type <= 0x42) return voiceFrame(packet, endpoint, now);
    if (type === 0x43 || type === 0x44) return rosterFrame(packet, endpoint, now);
    if (type === 0x01 || type === 0x02) return gameHello(packet, endpoint, now);
    const binding = gameEndpoints.get(endpoint.key);
    if (!binding || binding.room.closed) return;
    const { room, member } = binding;

    if (type === 0x20 && packet.length === 2) {
      member.seen = now;
      if (member.isHost) room.hostGameSeen = now;
      else if (member.game) member.game.seen = now;
      send(endpoint, frame(0xa0));
    } else if (type === 0x10 && member.game && hostOnline(room) &&
        packet.length - 2 <= DATA_LIMIT && budget(room, packet.length - 2, now)) {
      member.seen = member.game.seen = now;
      send(room.hostEndpoint, frame(0x11, member.game.id, packet.subarray(2)));
    } else if ((type === 0x11 || type === 0x30) && member.isHost && packet.length >= 6) {
      const id = packet.readUInt32BE(2);
      const guest = [...room.members.values()].find((m) => m.game?.id === id);
      if (!guest) return;
      member.seen = room.hostGameSeen = now;
      if (type === 0x30 && packet.length === 6) endGame(room, guest, false);
      else if (type === 0x11 && packet.length - 6 <= DATA_LIMIT && budget(room, packet.length - 6, now)) {
        send(guest.game.endpoint, Buffer.concat([frame(0x10), packet.subarray(6)]));
      }
    }
  }

  udp.on("message", (packet, from) => {
    receive(packet, { key: `udp:${from.address}:${from.port}`, ip: from.address, port: from.port });
  });
  udp.on("error", (error) => console.error("UDP:", error.message));

  server.on("upgrade", (request, socket, head) => {
    const path = request.url.split("?")[0];
    if (!["/coop/ws", "/api/coop/ws"].includes(path) || websocket.clients.size >= 4000 ||
        !limits.allow("ws", clientIp(request), 120)) {
      socket.destroy();
      return;
    }
    websocket.handleUpgrade(request, socket, head, (connection) => {
      const endpoint = { key: `ws:${randomUUID()}`, ip: clientIp(request), socket: connection };
      const authenticated = () => rosterEndpoints.get(endpoint.key) ?? voiceEndpoints.get(endpoint.key);
      let pingAt = 0;
      endpoint.pingNow = () => {
        if (connection.readyState !== WebSocket.OPEN) return;
        pingAt = Date.now();
        connection.ping();
      };
      const pings = setInterval(() => { if (authenticated()) endpoint.pingNow(); }, 8000).unref();
      connection.on("pong", () => {
        const member = authenticated()?.member;
        if (!member || !pingAt) return;
        member.qualityAt = Date.now();
        member.latencyMs = Math.max(0, member.qualityAt - pingAt);
        pingAt = 0;
      });
      const authTimeout = setTimeout(() => {
        if (!gameEndpoints.has(endpoint.key) && !authenticated()) connection.close();
      }, 8000).unref();
      connection.on("message", (data, binary) => {
        if (binary) receive(data, endpoint);
      });
      connection.on("error", () => connection.terminate());
      connection.on("close", () => {
        clearTimeout(authTimeout);
        clearInterval(pings);
        releaseRoster(endpoint.key);
        releaseGameEndpoint(endpoint);
        const binding = voiceEndpoints.get(endpoint.key);
        if (binding) endVoice(binding.member, false);
      });
    });
  });

  return {
    listen() {
      return new Promise((resolve, reject) => {
        udp.once("error", reject);
        udp.bind(udpPort, udpHost, () => {
          udp.off("error", reject);
          resolve(udp.address());
        });
      });
    },
    close() {
      clearInterval(broadcast);
      for (const socket of websocket.clients) socket.terminate();
      websocket.close();
      udp.close();
    },
    closeRoom,
    expire,
    sendVoicePolicy,
    dropMember(room, member, kicked) {
      if (kicked) send(member.game?.endpoint, frame(0x3f));
      endGame(room, member);
      endVoice(member);
      closeRoster(room, member, kicked);
    },
  };
}
