// The points Cloud Function and the private-profile migration, end to end
// against the Firestore and Functions emulators.
import { execFile } from "node:child_process";
import { promisify } from "node:util";
import { after, before, beforeEach, test } from "node:test";
import assert from "node:assert/strict";
import { deleteApp, initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";

const PROJECT = "demo-ascend";
let app, db;
before(() => {
  app = initializeApp({ projectId: PROJECT }, "points-test");
  db = getFirestore(app);
});
after(() => deleteApp(app));
beforeEach(async () => {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  await fetch(`http://${host}/emulator/v1/projects/${PROJECT}/databases/(default)/documents`, { method: "DELETE" });
});

/** Waits until read() returns expected (the function runs asynchronously). */
async function eventually(read, expected, ms = 15000) {
  const end = Date.now() + ms;
  let last;
  while (Date.now() < end) {
    last = await read();
    if (last === expected) return;
    await new Promise((r) => setTimeout(r, 250));
  }
  assert.equal(last, expected);
}
const settle = () => new Promise((r) => setTimeout(r, 2000));

test("attendance earns 9 points once per event, and unticking takes them back", async () => {
  const board = db.doc("groups/g1/leaderboard/bob");
  const event = db.doc("groups/g1/events/e1");
  const points = async () => (await board.get()).get("participationPoints");
  await db.doc("groups/g1").set({ ownerUserId: "ann", memberList: ["ann", "bob"] });
  await board.set({ userId: "bob", participationPoints: 0 });
  await event.set({ userId: "ann", attendanceList: [] });

  await event.update({ attendanceList: ["bob"] });
  await eventually(points, 9);

  await event.update({ title: "renamed" });        // unrelated edit
  await event.update({ attendanceList: ["bob", "ghost"] }); // not on the leaderboard
  await settle();
  assert.equal(await points(), 9);

  await event.update({ attendanceList: [] });
  await eventually(points, 0);
  await event.update({ attendanceList: ["bob"] });
  await eventually(points, 9);

  // A second event counts separately.
  await db.doc("groups/g1/events/e2").set({ userId: "ann", attendanceList: [] });
  await db.doc("groups/g1/events/e2").update({ attendanceList: ["bob"] });
  await eventually(points, 18);
});

test("the migration moves email and fcmToken to private/account", async () => {
  await db.doc("users/ann").set({ displayName: "Ann", email: "a@b.c", fcmToken: "old" });
  await db.doc("users/bob").set({ displayName: "Bob", email: "b@b.c", fcmToken: "Unknown" });
  await db.doc("users/bob/private/account").set({ fcmToken: "newer" });
  await db.doc("users/cat").set({ displayName: "Cat" });

  const script = new URL("../../functions/scripts/migrate-private-profiles.mjs", import.meta.url).pathname;
  const run = (...args) => promisify(execFile)("node", [script, ...args], {
    env: { ...process.env, GCLOUD_PROJECT: PROJECT },
  });
  assert.match((await run()).stdout, /3 profiles, 2 to move \(dry run/);
  assert.equal((await db.doc("users/ann").get()).get("email"), "a@b.c");

  assert.match((await run("--apply")).stdout, /2 moved/);
  const ann = await db.doc("users/ann").get();
  assert.equal(ann.get("email"), undefined);
  assert.equal(ann.get("fcmToken"), undefined);
  assert.deepEqual((await db.doc("users/ann/private/account").get()).data(), { email: "a@b.c", fcmToken: "old" });
  // A token the app already saved privately is kept; "Unknown" is dropped.
  assert.deepEqual((await db.doc("users/bob/private/account").get()).data(), { email: "b@b.c", fcmToken: "newer" });

  assert.match((await run("--apply")).stdout, /0 moved/);
});
