#!/usr/bin/env node
/**
 * One-off: moves email and fcmToken off every public users/{uid} profile
 * into users/{uid}/private/account, where only the owner can read them.
 *
 * Run after deploying the new rules and functions (the functions read both
 * places, so pushes keep working before, during and after):
 *
 *   gcloud auth application-default login        # once, as a project owner
 *   node functions/scripts/migrate-private-profiles.mjs            # dry run
 *   node functions/scripts/migrate-private-profiles.mjs --apply
 *
 * Safe to run again: profiles already moved are skipped. Against the
 * emulator, set FIRESTORE_EMULATOR_HOST.
 */
import { createRequire } from "node:module";

const require = createRequire(new URL("../package.json", import.meta.url));
const { initializeApp } = require("firebase-admin/app");
const { FieldValue, getFirestore } = require("firebase-admin/firestore");

const apply = process.argv.includes("--apply");
const projectId = process.env.GCLOUD_PROJECT ?? "ascend-app-6e800";
initializeApp({ projectId });
const db = getFirestore();

const PRIVATE_FIELDS = ["email", "fcmToken"];
const usable = (v) => typeof v === "string" && v !== "" && v !== "Unknown";

const users = await db.collection("users").get();
const writer = db.bulkWriter();
let moved = 0;
for (const doc of users.docs) {
  const present = PRIVATE_FIELDS.filter((f) => doc.get(f) !== undefined);
  if (present.length === 0) continue;
  moved++;
  if (!apply) continue;

  const priv = {};
  for (const f of present) if (usable(doc.get(f))) priv[f] = doc.get(f);
  const privRef = doc.ref.collection("private").doc("account");
  // merge: a token the app already wrote to the private doc is newer; keep it.
  const existing = await privRef.get();
  for (const f of Object.keys(priv)) if (usable(existing.get(f))) delete priv[f];
  if (Object.keys(priv).length > 0) writer.set(privRef, priv, { merge: true });
  writer.update(doc.ref, Object.fromEntries(present.map((f) => [f, FieldValue.delete()])));
}
await writer.close();
console.log(`${projectId}: ${users.size} profiles, ${moved} ${apply ? "moved" : "to move (dry run; pass --apply)"}`);
