#!/usr/bin/env node
/**
 * One-off: turns each post's likes from the old Flutter list of user ids
 * (posts/{id}/likes = ["uid1", "uid2"]) into one key per user
 * (posts/{id}/likes/{uid} = true), the shape the Realtime Database rules
 * now accept. Under the old shape anyone could rewrite everyone's likes.
 *
 * Run it right after deploying database.rules.json:
 *
 *   gcloud auth application-default login        # once, as a project owner
 *   node functions/scripts/migrate-post-likes.mjs            # dry run
 *   node functions/scripts/migrate-post-likes.mjs --apply
 *
 * Safe to run again: posts already converted are skipped. Against the
 * emulator, set FIREBASE_DATABASE_EMULATOR_HOST and DATABASE_URL.
 */
import { createRequire } from "node:module";

const require = createRequire(new URL("../package.json", import.meta.url));
const { applicationDefault, initializeApp } = require("firebase-admin/app");
const { getDatabase } = require("firebase-admin/database");

const apply = process.argv.includes("--apply");
const projectId = process.env.GCLOUD_PROJECT ?? "ascend-app-6e800";
const databaseURL = process.env.DATABASE_URL
  ?? "https://ascend-app-6e800-default-rtdb.asia-southeast1.firebasedatabase.app";
if (!process.env.FIREBASE_DATABASE_EMULATOR_HOST) {
  // Without this check the database client retries a missing login forever.
  try {
    await applicationDefault().getAccessToken();
  } catch (e) {
    console.error(`No Google Cloud login: run \`gcloud auth application-default login\` first.\n(${e.message})`);
    process.exit(1);
  }
}
initializeApp({ projectId, databaseURL });
const db = getDatabase();

const usableKey = (v) => typeof v === "string" && v !== "" && !/[.#$[\]/]/.test(v);
/** null when likes are already one-key-per-user (or absent). */
function converted(likes) {
  if (likes == null || typeof likes !== "object") return likes == null ? null : {};
  const values = Object.values(likes);
  if (!Array.isArray(likes) && values.every((v) => v === true)) return null;
  const map = {};
  for (const [key, value] of Object.entries(likes)) {
    if (value === true && usableKey(key)) map[key] = true;      // already new-style
    else if (usableKey(value)) map[value] = true;              // old list entry
  }
  return map;
}

const posts = (await db.ref("posts").get()).val() ?? {};
let changed = 0;
for (const [postId, post] of Object.entries(posts)) {
  if (converted(post?.likes) === null) continue;
  changed++;
  if (!apply) continue;
  // A transaction, so a like added while this runs is not lost.
  await db.ref(`posts/${postId}/likes`).transaction((current) => {
    const next = converted(current);
    if (next === null) return current;
    return Object.keys(next).length > 0 ? next : null;
  });
}
console.log(`${projectId}: ${Object.keys(posts).length} posts, ${changed} ${apply ? "converted" : "to convert (dry run; pass --apply)"}`);
process.exit(0);
