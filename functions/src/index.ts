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
import { onDocumentCreated, onDocumentUpdated } from "firebase-functions/v2/firestore";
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
 * users/{uid}/private/account: the parts of a profile only its owner (and
 * this server) may read, i.e. email and fcmToken.
 */
export function privateAccount(uid: string) {
  return db.collection("users").doc(uid).collection("private").doc("account");
}

function usableToken(token: unknown): token is string {
  return typeof token === "string" && token !== "" && token !== "Unknown";
}

/**
 * Sends one push to every listed user that has an fcmToken, and clears
 * tokens FCM reports as no longer registered. Tokens live in the private
 * account doc; users/{uid}.fcmToken is read only for profiles not yet moved
 * by scripts/migrate-private-profiles.
 */
async function pushToUsers(uids: string[], push: Push): Promise<void> {
  const unique = [...new Set(uids)].filter((u) => u);
  if (unique.length === 0) return;

  const [privates, publics] = await Promise.all([
    db.getAll(...unique.map(privateAccount)),
    db.getAll(...unique.map((uid) => db.collection("users").doc(uid))),
  ]);

  const tokens: string[] = [];
  const ownerOfToken = new Map<string, string>();
  unique.forEach((uid, i) => {
    const fromPrivate = privates[i].get("fcmToken");
    const token = usableToken(fromPrivate) ? fromPrivate : publics[i].get("fcmToken");
    if (usableToken(token) && !ownerOfToken.has(token)) {
      tokens.push(token);
      ownerOfToken.set(token, uid);
    }
  });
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
        if (uid) stale.push(clearToken(uid, batch[idx]));
      } else {
        logger.warn("FCM send failed", { code, message: r.error?.message });
      }
    });
    await Promise.all(stale);
  }
}

/** Removes a dead token from wherever it is stored, unless it has since changed. */
async function clearToken(uid: string, token: string): Promise<void> {
  const refs = [privateAccount(uid), db.collection("users").doc(uid)];
  await db.runTransaction(async (tx) => {
    const snaps = await tx.getAll(...refs);
    snaps.forEach((snap, i) => {
      if (snap.get("fcmToken") === token) tx.update(refs[i], { fcmToken: FieldValue.delete() });
    });
  });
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

/** Points a member earns for attending one group event. */
export const POINTS_PER_EVENT = 9;

function uidSet(list: unknown): Set<string> {
  return new Set(Array.isArray(list) ? list.filter((u): u is string => typeof u === "string") : []);
}

/**
 * Leaderboard points for group events. The organiser ticks attendees in the
 * event's attendanceList; this awards POINTS_PER_EVENT once per attendee and
 * event, and takes them back if the attendee is unticked. A marker doc
 * (groups/{g}/events/{e}/pointAwards/{uid}) records each award, so a retried
 * or duplicated trigger never counts twice. Clients cannot change
 * participationPoints (firestore.rules).
 */
export const onGroupEventAttendanceChanged = onDocumentUpdated(
  "groups/{groupId}/events/{eventId}",
  async (event) => {
    const before = uidSet(event.data?.before.get("attendanceList"));
    const after = uidSet(event.data?.after.get("attendanceList"));
    const changed = [...after, ...before].filter((u) => before.has(u) !== after.has(u));
    if (changed.length === 0) return;

    const { groupId, eventId } = event.params;
    const eventRef = db.collection("groups").doc(groupId).collection("events").doc(eventId);
    for (const uid of new Set(changed)) {
      await settlePoints(groupId, eventRef, uid);
    }
  },
);

/**
 * Makes uid's award for one event match the event as it is now: awarded if
 * they are in attendanceList (and on the group's leaderboard), not otherwise.
 * Reads the current event inside the transaction, so out-of-order triggers
 * still end in the right state.
 */
async function settlePoints(
  groupId: string,
  eventRef: FirebaseFirestore.DocumentReference,
  uid: string,
): Promise<void> {
  const boardRef = db.collection("groups").doc(groupId).collection("leaderboard").doc(uid);
  const markerRef = eventRef.collection("pointAwards").doc(uid);
  await db.runTransaction(async (tx) => {
    const [ev, board, marker] = await tx.getAll(eventRef, boardRef, markerRef);
    const shouldHave = ev.exists && uidSet(ev.get("attendanceList")).has(uid) && board.exists;
    if (shouldHave && !marker.exists) {
      tx.update(boardRef, { participationPoints: FieldValue.increment(POINTS_PER_EVENT) });
      tx.create(markerRef, { points: POINTS_PER_EVENT, awardedAt: FieldValue.serverTimestamp() });
    } else if (!shouldHave && marker.exists && ev.exists) {
      // An event deleted after it ended keeps its points: only an untick removes them.
      if (board.exists) {
        tx.update(boardRef, { participationPoints: FieldValue.increment(-POINTS_PER_EVENT) });
      }
      tx.delete(markerRef);
    }
  });
}
