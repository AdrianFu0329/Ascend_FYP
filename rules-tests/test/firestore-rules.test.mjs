// Firestore security rules, checked against the emulator.
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import {
  assertFails, assertSucceeds, initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import {
  collection, deleteField, doc, getDoc, getDocs, query, setDoc, updateDoc, where, deleteDoc,
} from "firebase/firestore";

let env;
const as = (uid) => env.authenticatedContext(uid).firestore();
const anon = () => env.unauthenticatedContext().firestore();
/** Writes fixtures with rules switched off. */
const seed = (fn) => env.withSecurityRulesDisabled((ctx) => fn(ctx.firestore()));

before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-ascend",
    firestore: { rules: readFileSync(new URL("../../firestore.rules", import.meta.url), "utf8") },
  });
});
after(() => env.cleanup());
beforeEach(() => env.clearFirestore());

const profile = { displayName: "Ann", photoURL: null, description: "", followers: [], following: [] };

describe("users/{uid}", () => {
  test("a profile is created without private fields", async () => {
    await assertSucceeds(setDoc(doc(as("ann"), "users/ann"), profile));
    await assertFails(setDoc(doc(as("ann"), "users/ann"), { ...profile, email: "a@b.c" }));
    await assertFails(setDoc(doc(as("ann"), "users/ann"), { ...profile, fcmToken: "t" }));
    await assertFails(setDoc(doc(as("bob"), "users/ann"), profile));
  });

  test("profiles are readable when signed in only", async () => {
    await seed((db) => setDoc(doc(db, "users/ann"), profile));
    await assertSucceeds(getDoc(doc(as("bob"), "users/ann")));
    await assertFails(getDoc(doc(anon(), "users/ann")));
  });

  test("private fields cannot be added back, but old ones can be removed", async () => {
    await seed((db) => setDoc(doc(db, "users/ann"), { ...profile, email: "a@b.c", fcmToken: "t" }));
    await assertFails(updateDoc(doc(as("ann"), "users/ann"), { fcmToken: "new" }));
    await assertSucceeds(updateDoc(doc(as("ann"), "users/ann"), { fcmToken: deleteField() }));
    await assertSucceeds(updateDoc(doc(as("ann"), "users/ann"), { description: "hi" }));
  });

  test("others may only add or remove themselves as a follower", async () => {
    await seed((db) => setDoc(doc(db, "users/ann"), profile));
    await assertSucceeds(updateDoc(doc(as("bob"), "users/ann"), { followers: ["bob"] }));
    await assertFails(updateDoc(doc(as("bob"), "users/ann"), { followers: ["bob", "cat"] }));
    await assertFails(updateDoc(doc(as("bob"), "users/ann"), { displayName: "Bob was here" }));
  });

  test("private/account is the owner's alone", async () => {
    const ref = (db) => doc(db, "users/ann/private/account");
    await assertSucceeds(setDoc(ref(as("ann")), { email: "a@b.c", fcmToken: "t" }));
    await assertSucceeds(getDoc(ref(as("ann"))));
    await assertFails(getDoc(ref(as("bob"))));
    await assertFails(setDoc(ref(as("bob")), { fcmToken: "hijack" }));
    await assertFails(setDoc(ref(as("ann")), { fcmToken: "t", isAdmin: true }));
  });
});

describe("direct messages", () => {
  const msg = { senderId: "ann", receiverId: "bob", message: "hi", type: "text" };
  test("the sender writes into both copies, as themselves", async () => {
    await assertSucceeds(setDoc(doc(as("ann"), "users/ann/chats/ann_bob/messages/m1"), msg));
    await assertSucceeds(setDoc(doc(as("ann"), "users/bob/chats/ann_bob/messages/m1"), msg));
    await assertFails(setDoc(doc(as("cat"), "users/bob/chats/ann_bob/messages/m2"), msg));
  });
  test("only the owner reads a copy", async () => {
    await seed((db) => setDoc(doc(db, "users/bob/chats/ann_bob/messages/m1"), msg));
    await assertSucceeds(getDoc(doc(as("bob"), "users/bob/chats/ann_bob/messages/m1")));
    await assertFails(getDoc(doc(as("ann"), "users/bob/chats/ann_bob/messages/m1")));
  });
});

describe("events", () => {
  const ev = { userId: "ann", title: "Futsal", requestList: [], acceptedList: [], attendanceList: [] };
  beforeEach(() => seed((db) => setDoc(doc(db, "events/e1"), ev)));

  test("others may only request to join as themselves", async () => {
    await assertSucceeds(updateDoc(doc(as("bob"), "events/e1"), { requestList: ["bob"] }));
    await assertFails(updateDoc(doc(as("bob"), "events/e1"), { requestList: ["cat"] }));
    await assertFails(updateDoc(doc(as("bob"), "events/e1"), { acceptedList: ["bob"] }));
  });
  test("only the owner deletes", async () => {
    await assertFails(deleteDoc(doc(as("bob"), "events/e1")));
    await assertSucceeds(deleteDoc(doc(as("ann"), "events/e1")));
  });
  test("an event is created as yourself", async () => {
    await assertFails(setDoc(doc(as("bob"), "events/e2"), ev));
  });
});

describe("group leaderboard", () => {
  beforeEach(() => seed(async (db) => {
    await setDoc(doc(db, "groups/g1"), { ownerUserId: "ann", memberList: ["ann", "bob"], requestList: [] });
    await setDoc(doc(db, "groups/g1/leaderboard/bob"), { userId: "bob", role: "Member", participationPoints: 9 });
  }));

  test("nobody can change points from the app", async () => {
    await assertFails(updateDoc(doc(as("bob"), "groups/g1/leaderboard/bob"), { participationPoints: 18 }));
    await assertFails(updateDoc(doc(as("ann"), "groups/g1/leaderboard/bob"), { participationPoints: 18 }));
  });
  test("the owner adds members with 0 points and edits the rest", async () => {
    await assertSucceeds(setDoc(doc(as("ann"), "groups/g1/leaderboard/cat"), { userId: "cat", participationPoints: 0 }));
    await assertFails(setDoc(doc(as("ann"), "groups/g1/leaderboard/dan"), { userId: "dan", participationPoints: 50 }));
    await assertSucceeds(updateDoc(doc(as("ann"), "groups/g1/leaderboard/bob"), { role: "Captain" }));
    await assertFails(updateDoc(doc(as("bob"), "groups/g1/leaderboard/bob"), { role: "Owner" }));
  });
  test("point award markers are server-only", async () => {
    await assertFails(setDoc(doc(as("ann"), "groups/g1/events/e1/pointAwards/bob"), { points: 9 }));
    await assertFails(getDoc(doc(as("ann"), "groups/g1/events/e1/pointAwards/bob")));
  });
});

describe("group chats", () => {
  beforeEach(() => seed((db) => setDoc(doc(db, "group_chats/c1"), { memberMap: { ann: true, bob: false } })));

  test("members list their chats with the memberMap filter", async () => {
    const q = (db, uid) => query(collection(db, "group_chats"), where(`memberMap.${uid}`, "in", [true, false]));
    await assertSucceeds(getDocs(q(as("ann"), "ann")));
    await assertFails(getDocs(collection(as("ann"), "group_chats")));
    await assertFails(getDoc(doc(as("cat"), "group_chats/c1")));
  });
  test("only members post, as themselves", async () => {
    await assertSucceeds(setDoc(doc(as("bob"), "group_chats/c1/messages/m1"), { senderId: "bob", message: "hi" }));
    await assertFails(setDoc(doc(as("bob"), "group_chats/c1/messages/m2"), { senderId: "ann", message: "hi" }));
    await assertFails(setDoc(doc(as("cat"), "group_chats/c1/messages/m3"), { senderId: "cat", message: "hi" }));
  });
});
