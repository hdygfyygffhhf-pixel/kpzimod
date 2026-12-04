import { initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";
import { onDocumentCreated, onDocumentWritten } from "firebase-functions/v2/firestore";

initializeApp();
const db = getFirestore();
const relay = "https://cyberapi.carwraman.shop/api/coop";

async function notify(receiver, sender, kind, event, expires) {
  const user = db.collection("users").doc(receiver);
  const senderRef = db.collection("users").doc(sender);
  const [options, blockedByReceiver, blockedBySender] = await Promise.all([
    user.collection("friend_options").doc(sender).get(),
    user.collection("blocked_friends").doc(sender).get(),
    senderRef.collection("blocked_friends").doc(receiver).get(),
  ]);
  const preferences = options.data();
  if (preferences?.muted || (kind === "online" && !preferences?.notifyOnline) ||
      blockedByReceiver.exists || blockedBySender.exists) return;
  const devices = await user.collection("push_devices").limit(50).get();
  if (devices.empty) return;
  const ttl = Math.min(3_600_000, expires - Date.now());
  if (ttl <= 0) return;
  const result = await getMessaging().sendEachForMulticast({
    tokens: devices.docs.map(doc => doc.get("token")),
    data: { uid: receiver, kind, event, until: String(expires) },
    android: { priority: "high", ttl },
  });
  await Promise.all(result.responses.map((response, index) =>
    response.error?.code === "messaging/registration-token-not-registered" ?
      devices.docs[index].ref.delete() : undefined));
}

export const notifyFriendRequest = onDocumentCreated("friendships/{id}", async (event) => {
  const data = event.data?.data();
  if (!data || data.status !== "PENDING") return;
  const fresh = await event.data.ref.get();
  if (fresh.get("status") !== "PENDING" || fresh.get("createdAt")?.toMillis() !== data.createdAt?.toMillis()) return;
  await notify(data.recipientId, data.requesterId, "friend", event.id, data.createdAt.toMillis() + 3_600_000);
});

export const notifyFarmAction = onDocumentWritten("kpzi_friend_room_actions/{id}", async (event) => {
  const after = event.data?.after;
  const current = after?.data();
  const previous = event.data?.before.data();
  if (!current || !["PENDING", "APPROVED"].includes(current.status)) return;
  if (current.status === previous?.status && current.createdAt?.toMillis() === previous.createdAt?.toMillis()) return;
  const expires = current.expiresAt.toMillis();
  if (expires <= Date.now()) return;
  const fresh = await after.ref.get();
  if (fresh.get("status") !== current.status || fresh.get("createdAt")?.toMillis() !== current.createdAt?.toMillis()) return;
  const verification = await fetch(`${relay}/rooms/${current.code}`, { signal: AbortSignal.timeout(7000) });
  if (!verification.ok) return;
  const { room } = await verification.json();
  if (!room || room.state === "closed" || (room.createdAt ?? 0) !== current.roomCreatedAt) return;
  const approved = current.status === "APPROVED";
  await notify(approved ? current.from : current.to, approved ? current.to : current.from,
    approved ? "approval" : current.kind === "INVITE" ? "invite" : "request", event.id, expires);
});

export const notifyFriendOnline = onDocumentWritten("kpzi_friend_presence/{uid}", async (event) => {
  const after = event.data?.after.data()?.updatedAt?.toMillis();
  const before = event.data?.before.data()?.updatedAt?.toMillis();
  if (!after || (before && after - before < 150_000) || Date.now() - after > 150_000) return;
  const sender = event.params.uid;
  const friendships = await db.collection("friendships").where("participantUids", "array-contains", sender).get();
  const recipients = new Set();
  for (const entry of friendships.docs) {
    const data = entry.data();
    if (data.status !== "ACCEPTED") continue;
    const recipient = data.requesterId === sender ? data.recipientId : data.requesterId;
    if (recipient && recipient !== sender) recipients.add(recipient);
  }
  const ids = [...recipients];
  for (let offset = 0; offset < ids.length; offset += 20) {
    await Promise.all(ids.slice(offset, offset + 20)
      .map(id => notify(id, sender, "online", event.id, after + 150_000)));
  }
});
