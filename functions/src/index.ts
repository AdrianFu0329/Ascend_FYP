/**
 * Push notifications for Ascend, sent from the server.
 *
 * The app used to mint FCM access tokens on the phone with a bundled
 * service-account key. These Firestore triggers replace that: the app only
 * writes its normal documents, and the server decides who gets a push.
 */
import { initializeApp } from "firebase-admin/app";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";
import { logger } from "firebase-functions";
import { setGlobalOptions } from "firebase-functions/v2";
import { onDocumentCreated } from "firebase-functions/v2/firestore";
import { onSchedule } from "firebase-functions/v2/scheduler";

initializeApp();
const db = getFirestore();

// Firestore triggers must run in the database's region (asia-southeast1).
setGlobalOptions({ region: "asia-southeast1", maxInstances: 10 });

type PushType = "chat" | "group" | "";

interface Push {
  title: string;
  body: string;
  type: PushType;
}

/** Looks up displayName for a uid, falling back to "Someone". */
async function displayName(uid: string): Promise<string> {
  const snap = await db.collection("users").doc(uid).get();
  const name = snap.get("displayName");
  return typeof name === "string" && name.trim() !== "" ? name : "Someone";
}

/**
 * Sends one push to every listed user that has an fcmToken, and clears
 * tokens FCM reports as no longer registered.
 */
async function pushToUsers(uids: string[], push: Push): Promise<void> {
  const unique = [...new Set(uids)].filter((u) => u);
  if (unique.length === 0) return;

  const refs = unique.map((uid) => db.collection("users").doc(uid));
  const snaps = await db.getAll(...refs);

  const tokens: string[] = [];
  const ownerOfToken = new Map<string, string>();
  for (const snap of snaps) {
    const token = snap.get("fcmToken");
    if (typeof token === "string" && token !== "" && token !== "Unknown") {
      tokens.push(token);
      ownerOfToken.set(token, snap.id);
    }
  }
  if (tokens.length === 0) return;

  // sendEachForMulticast accepts at most 500 tokens per call.
  for (let i = 0; i < tokens.length; i += 500) {
    const batch = tokens.slice(i, i + 500);
    const res = await getMessaging().sendEachForMulticast({
      tokens: batch,
      notification: { title: push.title, body: push.body },
      data: { type: push.type },
    });

    const stale: Promise<unknown>[] = [];
    res.responses.forEach((r, idx) => {
      if (r.success) return;
      const code = r.error?.code;
      if (
        code === "messaging/registration-token-not-registered" ||
        code === "messaging/invalid-registration-token"
      ) {
        const uid = ownerOfToken.get(batch[idx]);
        if (uid) {
          stale.push(
            db.collection("users").doc(uid).update({
              fcmToken: FieldValue.delete(),
            }),
          );
        }
      } else {
        logger.warn("FCM send failed", { code, message: r.error?.message });
      }
    });
    await Promise.all(stale);
  }
}

/** Body text for a chat message: "<name>: <text>" or "<name> sent an image". */
function chatPush(name: string, msgType: unknown, text: unknown): Push | null {
  if (msgType === "image") {
    return { title: "Image", body: `${name} sent an image`, type: "chat" };
  }
  if (msgType === "text" && typeof text === "string") {
    const body = text.length > 200 ? `${text.slice(0, 197)}...` : text;
    return { title: "Message", body: `${name}: ${body}`, type: "chat" };
  }
  return null; // "system" and unknown types send nothing
}

/**
 * Direct messages. The app writes each message twice: once into the
 * sender's users/{uid}/chats copy and once into the receiver's. Only the
 * receiver's copy triggers a push.
 */
export const onDirectMessageCreated = onDocumentCreated(
  "users/{uid}/chats/{chatId}/messages/{msgId}",
  async (event) => {
    const msg = event.data?.data();
    if (!msg) return;
    const { uid } = event.params;
    if (msg.receiverId !== uid || msg.senderId === uid) return;
    if (typeof msg.senderId !== "string") return;

    const push = chatPush(await displayName(msg.senderId), msg.type, msg.message);
    if (push) await pushToUsers([uid], push);
  },
);

/** Group chat messages: every member except the sender. */
export const onGroupChatMessageCreated = onDocumentCreated(
  "group_chats/{chatId}/messages/{msgId}",
  async (event) => {
    const msg = event.data?.data();
    if (!msg || typeof msg.senderId !== "string") return;

    const chat = await db.collection("group_chats").doc(event.params.chatId).get();
    const memberMap = chat.get("memberMap");
    if (!memberMap || typeof memberMap !== "object") return;

    // Ignore messages from someone who is not (or no longer) a member.
    if (!(msg.senderId in memberMap)) return;

    const push = chatPush(await displayName(msg.senderId), msg.type, msg.message);
    if (!push) return;
    const recipients = Object.keys(memberMap).filter((u) => u !== msg.senderId);
    await pushToUsers(recipients, push);
  },
);

/** New event inside a community group: every group member except the creator. */
export const onGroupEventCreated = onDocumentCreated(
  "groups/{groupId}/events/{eventId}",
  async (event) => {
    const ev = event.data?.data();
    if (!ev) return;

    const group = await db.collection("groups").doc(event.params.groupId).get();
    if (!group.exists) return;
    const name = group.get("name") ?? "your group";
    const members: unknown = group.get("memberList");
    if (!Array.isArray(members)) return;

    const recipients = members.filter(
      (u): u is string => typeof u === "string" && u !== ev.userId,
    );
    await pushToUsers(recipients, {
      title: "New Community Group Event",
      body: `A group event has been created for your community group '${name}'.`,
      type: "group",
    });
  },
);

/**
 * Request to join a sports event. The requester writes a notification into
 * the event owner's users/{ownerId}/notification collection; the push text
 * is rebuilt here from the stored event and user, not taken from the client.
 */
export const onEventJoinRequestCreated = onDocumentCreated(
  "users/{ownerId}/notification/{notificationId}",
  async (event) => {
    const n = event.data?.data();
    if (!n || n.type !== "Events" || typeof n.requestUserId !== "string") return;
    const { ownerId } = event.params;
    if (n.requestUserId === ownerId || typeof n.eventId !== "string") return;

    const eventRef =
      typeof n.groupId === "string" && n.groupId !== "Unknown" && n.groupId !== ""
        ? db.collection("groups").doc(n.groupId).collection("events").doc(n.eventId)
        : db.collection("events").doc(n.eventId);
    const ev = await eventRef.get();
    if (!ev.exists || ev.get("userId") !== ownerId) return;

    const requester = await displayName(n.requestUserId);
    const title = ev.get("title") ?? "your event";
    await pushToUsers([ownerId], {
      title: "A request has been made to join your sports event!",
      body:
        `${requester} has requested to join your sports event '${title}'. ` +
        "You may contact the user and approve or deny the request in the app.",
      type: "",
    });
  },
);

/**
 * Ends an event at its date + endTime ("yyyy-MM-dd" and "HH:mm", or
 * "h:mm AM/PM" in older data). Returns null when either field is unusable.
 * Times are read as Malaysia time (UTC+8), where the app's users are.
 */
function eventEnd(date: unknown, endTime: unknown): Date | null {
  if (typeof date !== "string" || typeof endTime !== "string") return null;
  const d = /^(\d{4})-(\d{2})-(\d{2})/.exec(date);
  const t = /^(\d{1,2}):(\d{2})/.exec(endTime);
  if (!d || !t) return null;
  let hour = Number(t[1]);
  const minute = Number(t[2]);
  if (endTime.includes("PM") && hour !== 12) hour += 12;
  else if (endTime.includes("AM") && hour === 12) hour = 0;
  const utc = Date.UTC(Number(d[1]), Number(d[2]) - 1, Number(d[3]), hour - 8, minute);
  return Number.isNaN(utc) ? null : new Date(utc);
}

/**
 * Deletes events that have ended, from events/ and groups/{id}/events/.
 * This used to run on every phone that opened the events screens, which
 * needed every user to be allowed to delete every event.
 */
export const deleteOutdatedEvents = onSchedule(
  { schedule: "every 60 minutes", timeZone: "Asia/Kuala_Lumpur" },
  async () => {
    const now = new Date();
    const [top, grouped] = await Promise.all([
      db.collection("events").get(),
      db.collectionGroup("events").get(),
    ]);
    // collectionGroup("events") also matches users/{uid}/events: keep only
    // the ones under groups/.
    const docs = [
      ...top.docs,
      ...grouped.docs.filter((d) => d.ref.parent.parent?.parent.id === "groups"),
    ];

    const writer = db.bulkWriter();
    let deleted = 0;
    for (const doc of docs) {
      const end = eventEnd(doc.get("date"), doc.get("endTime"));
      if (end && end < now) {
        writer.delete(doc.ref);
        deleted++;
      }
    }
    await writer.close();
    logger.info(`Deleted ${deleted} outdated events`);
  },
);
