#!/usr/bin/env node
/**
 * Fills the local Firebase emulators with test accounts, profiles, follows
 * and posts, for trying the apps without touching the real project.
 *
 *   firebase emulators:start --only auth,firestore,database,storage --project ascend-app-6e800
 *   node tool/seed-emulators.mjs
 *
 * The emulators use the real project id so the apps' config files work
 * unchanged, but nothing here leaves this machine. Launch the iOS app with
 * `-useFirebaseEmulators YES` (Xcode scheme argument, or simctl launch) to use
 * them. Sign in as test1@ascend.test with the password below.
 *
 * Needs firebase-admin: run `npm install` in rules-tests/ first.
 */
import { createRequire } from "node:module";

const require = createRequire(new URL("../rules-tests/package.json", import.meta.url));
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore } = require("firebase-admin/firestore");
const { getDatabase } = require("firebase-admin/database");

const PROJECT = "ascend-app-6e800";
const TEST_PASSWORD = "ascend-test-1"; // emulator-only test accounts
process.env.FIREBASE_AUTH_EMULATOR_HOST ??= "127.0.0.1:9099";
process.env.FIRESTORE_EMULATOR_HOST ??= "127.0.0.1:8085";
process.env.FIREBASE_DATABASE_EMULATOR_HOST ??= "127.0.0.1:9000";

initializeApp({ projectId: PROJECT, databaseURL: `http://127.0.0.1:9000?ns=${PROJECT}-default-rtdb` });
const auth = getAuth();
const db = getFirestore();
const rtdb = getDatabase();

const picture = (n) => `https://picsum.photos/seed/ascend-${n}/400/400`;
const people = [
  { uid: "test1", name: "Aina Test", bio: "Badminton most evenings, futsal on Fridays." },
  { uid: "test2", name: "Ben Test", bio: "" },
  { uid: "test3", name: "Chen Test", bio: "Running club, Puchong." },
  { uid: "test4", name: "Dev Test", bio: "Weekend hiker." },
];
const follows = [["test2", "test1"], ["test3", "test1"], ["test1", "test3"], ["test4", "test3"]]; // [follower, followed]

for (const p of people) {
  const email = `${p.uid}@ascend.test`;
  await auth.deleteUser(p.uid).catch(() => {});
  await auth.createUser({ uid: p.uid, email, password: TEST_PASSWORD, emailVerified: true, displayName: p.name });
  await db.doc(`users/${p.uid}`).set({
    displayName: p.name,
    photoURL: p.uid === "test2" ? null : picture(p.uid),
    description: p.bio,
    followers: follows.filter(([, to]) => to === p.uid).map(([from]) => from),
    following: follows.filter(([from]) => from === p.uid).map(([, to]) => to),
  });
  await db.doc(`users/${p.uid}/private/account`).set({ email });
}

await rtdb.ref("posts").set(null);
const now = Date.now();
for (let i = 1; i <= 7; i++) {
  await rtdb.ref(`posts/test1-post${i}`).set({
    postId: `test1-post${i}`,
    title: `Session ${i}`,
    description: "Seeded test post",
    userId: "test1",
    timestamp: now - i * 3_600_000,
    location: "Puchong, Malaysia",
    type: i === 3 ? "Video" : "Images",
    ...(i === 3 ? { videoURL: "https://example.invalid/video.mp4" } : { imageURLs: [picture(`post${i}`)] }),
  });
}
console.log(`Seeded ${people.length} accounts (test1..test4@ascend.test) and 7 posts for test1.`);
process.exit(0);
