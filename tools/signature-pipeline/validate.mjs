#!/usr/bin/env node
// Step 3: false-positive guard + self/cross check.
//  * every clean reference app must match zero trackers
//  * every SDK reference app must match its own tracker, and no other tracker
import { readFileSync } from "node:fs";
import { loadApp, matchApp } from "./lib.mjs";
const arg = (k, d) => { const i = process.argv.indexOf("--" + k); return i > 0 ? process.argv[i + 1] : d; };
const manifest = JSON.parse(readFileSync(arg("manifest"), "utf8")), reaDir = arg("rea");
const { trackers } = JSON.parse(readFileSync(arg("trackers", "out/trackers.json"), "utf8"));
let fail = 0;
for (const a of manifest.apps) {
  const hits = matchApp(loadApp(reaDir, a.module), trackers).map(h => h.id);
  const expected = a.clean ? [] : [a.id];
  const ok = JSON.stringify(hits.sort()) === JSON.stringify(expected);
  if (!ok) fail++;
  console.log(`${ok ? "PASS" : "FAIL"} ${a.module.padEnd(16)} matched=[${hits}] expected=[${expected}]`);
}
if (fail) { console.error(`${fail} validation failure(s)`); process.exit(1); }
console.log("validation OK");
