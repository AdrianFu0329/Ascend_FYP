// Realtime Database rules (posts, likes, comments), checked against the emulator.
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import {
  assertFails, assertSucceeds, initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import { get, ref, remove, serverTimestamp, set, update } from "firebase/database";

let env;
const as = (uid) => env.authenticatedContext(uid).database();
const anon = () => env.unauthenticatedContext().database();
/** Writes fixtures with rules switched off. */
const seed = (fn) => env.withSecurityRulesDisabled((ctx) => fn(ctx.database()));

before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-ascend",
    database: { rules: readFileSync(new URL("../../database.rules.json", import.meta.url), "utf8") },
  });
});
after(() => env.cleanup());
beforeEach(() => env.clearDatabase());

const newPost = (uid, extra = {}) => ({
  postId: "p1", title: "Futsal", description: "Friday game", userId: uid,
  timestamp: serverTimestamp(), location: "Puchong, Malaysia", type: "Images",
  imageURLs: ["https://example.invalid/a.jpg"], ...extra,
});
const stored = { ...newPost("ann"), timestamp: 1_700_000_000_000 };
const seedPost = (extra = {}) => seed((db) => set(ref(db, "posts/p1"), { ...stored, ...extra }));

describe("posts", () => {
  test("readable when signed in only", async () => {
    await seedPost();
    await assertSucceeds(get(ref(as("bob"), "posts")));
    await assertFails(get(ref(anon(), "posts")));
  });

  test("created by the owner with a server timestamp and known fields", async () => {
    await assertSucceeds(set(ref(as("ann"), "posts/p1"), newPost("ann")));
  });

  test("not created for someone else, or with a made-up shape", async () => {
    await assertFails(set(ref(as("bob"), "posts/p1"), newPost("ann")));
    await assertFails(set(ref(as("ann"), "posts/p1"), newPost("ann", { timestamp: 1 })));
    await assertFails(set(ref(as("ann"), "posts/p1"), newPost("ann", { postId: "other" })));
    await assertFails(set(ref(as("ann"), "posts/p1"), newPost("ann", { type: "Audio" })));
    await assertFails(set(ref(as("ann"), "posts/p1"), newPost("ann", { title: "x".repeat(101) })));
    await assertFails(set(ref(as("ann"), "posts/p1"), newPost("ann", { admin: true })));
    await assertFails(set(ref(as("ann"), "posts/p1"), newPost("ann", { likes: { bob: true } })));
    await assertFails(set(ref(anon(), "posts/p1"), newPost("ann")));
  });

  test("the owner edits fields but not the author or the time", async () => {
    await seedPost();
    await assertSucceeds(update(ref(as("ann"), "posts/p1"), { title: "Futsal at 8", description: "" }));
    await assertFails(update(ref(as("ann"), "posts/p1"), { userId: "bob" }));
    await assertFails(update(ref(as("ann"), "posts/p1"), { timestamp: 1 }));
    await assertFails(update(ref(as("bob"), "posts/p1"), { title: "mine now" }));
  });

  test("an owner rewriting the post keeps others' likes and comments but cannot forge any", async () => {
    const theirs = { likes: { bob: true }, comments: { c1: { comment: "hi", userId: "bob", timestamp: 1 } } };
    await seedPost(theirs);
    await assertSucceeds(set(ref(as("ann"), "posts/p1"), { ...stored, ...theirs, title: "Futsal at 8" }));
    await assertFails(set(ref(as("ann"), "posts/p1"), { ...stored, ...theirs, likes: { bob: true, cat: true } }));
    await assertFails(set(ref(as("ann"), "posts/p1"),
      { ...stored, ...theirs, comments: { c1: { comment: "edited", userId: "bob", timestamp: 1 } } }));
  });

  test("only the owner deletes a post", async () => {
    await seedPost();
    await assertFails(remove(ref(as("bob"), "posts/p1")));
    await assertSucceeds(remove(ref(as("ann"), "posts/p1")));
  });
});

describe("likes", () => {
  test("each user likes and unlikes only for themself", async () => {
    await seedPost({ likes: { cat: true } });
    await assertSucceeds(set(ref(as("bob"), "posts/p1/likes/bob"), true));
    await assertSucceeds(remove(ref(as("bob"), "posts/p1/likes/bob")));
    await assertFails(set(ref(as("bob"), "posts/p1/likes/dan"), true));
    await assertFails(remove(ref(as("bob"), "posts/p1/likes/cat")));
    await assertFails(set(ref(as("bob"), "posts/p1/likes"), { bob: true }));
    await assertFails(set(ref(as("bob"), "posts/p1/likes/bob"), "yes"));
  });

  test("no likes on a post that does not exist", async () => {
    await assertFails(set(ref(as("bob"), "posts/ghost/likes/bob"), true));
  });
});

describe("comments", () => {
  const comment = (uid, extra = {}) => ({ comment: "Count me in", userId: uid, timestamp: serverTimestamp(), ...extra });

  test("anyone signed in comments as themself, on a post that exists", async () => {
    await seedPost();
    await assertSucceeds(set(ref(as("bob"), "posts/p1/comments/c1"), comment("bob")));
    await assertFails(set(ref(as("bob"), "posts/p1/comments/c2"), comment("cat")));
    await assertFails(set(ref(as("bob"), "posts/p1/comments/c3"), comment("bob", { timestamp: 1 })));
    await assertFails(set(ref(as("bob"), "posts/p1/comments/c4"), comment("bob", { comment: "" })));
    await assertFails(set(ref(as("bob"), "posts/p1/comments/c5"), comment("bob", { pinned: true })));
    await assertFails(set(ref(as("bob"), "posts/ghost/comments/c1"), comment("bob")));
  });

  test("comments are not edited; the author or the post owner deletes them", async () => {
    await seedPost({ comments: { c1: { comment: "hi", userId: "bob", timestamp: 1 } } });
    await assertFails(update(ref(as("bob"), "posts/p1/comments/c1"), { comment: "edited" }));
    await assertFails(remove(ref(as("cat"), "posts/p1/comments/c1")));
    await assertSucceeds(remove(ref(as("ann"), "posts/p1/comments/c1")));
    await seedPost({ comments: { c1: { comment: "hi", userId: "bob", timestamp: 1 } } });
    await assertSucceeds(remove(ref(as("bob"), "posts/p1/comments/c1")));
  });
});

describe("everything else", () => {
  test("is closed", async () => {
    await assertFails(get(ref(as("ann"), "/")));
    await assertFails(set(ref(as("ann"), "anything"), 1));
  });
});

describe("likes migration", () => {
  test("turns the old list of user ids into one key per user", async () => {
    const { execFile } = await import("node:child_process");
    const { promisify } = await import("node:util");
    const assert = (await import("node:assert/strict")).default;
    const { initializeApp, deleteApp } = await import("firebase-admin/app");
    const { getDatabase } = await import("firebase-admin/database");

    const url = `http://${process.env.FIREBASE_DATABASE_EMULATOR_HOST}?ns=demo-ascend-likes-migration`;
    const app = initializeApp({ projectId: "demo-ascend", databaseURL: url }, "likes-migration");
    const db = getDatabase(app);
    try {
      await db.ref("posts").set({
        a: { ...stored, postId: "a", likes: ["bob", "cat", "bob"] },
        b: { ...stored, postId: "b", likes: { bob: true } },
        c: { ...stored, postId: "c" },
        d: { ...stored, postId: "d", likes: ["", "bad.key"] },
      });
      const script = new URL("../../functions/scripts/migrate-post-likes.mjs", import.meta.url).pathname;
      const run = (...args) => promisify(execFile)("node", [script, ...args], {
        env: { ...process.env, GCLOUD_PROJECT: "demo-ascend", DATABASE_URL: url },
      });

      assert.match((await run()).stdout, /4 posts, 2 to convert \(dry run/);
      assert.deepEqual((await db.ref("posts/a/likes").get()).val(), ["bob", "cat", "bob"]);

      assert.match((await run("--apply")).stdout, /2 converted/);
      assert.deepEqual((await db.ref("posts/a/likes").get()).val(), { bob: true, cat: true });
      assert.deepEqual((await db.ref("posts/b/likes").get()).val(), { bob: true });
      assert.equal((await db.ref("posts/d/likes").get()).val(), null);
      assert.match((await run("--apply")).stdout, /0 converted/);
    } finally {
      await deleteApp(app);
    }
  });
});
