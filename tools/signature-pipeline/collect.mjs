#!/usr/bin/env node
// Step 1: run REA on every reference APK and keep its complete Evidence (with evidence_id) untouched.
// Usage: node collect.mjs --apk-dir ../../fixtures/apk --out ../../fixtures/rea [--rea rea]
import { execFile } from "node:child_process";
import { promisify } from "node:util";
import { readdirSync, mkdirSync, writeFileSync } from "node:fs";
import { join, basename } from "node:path";
const run = promisify(execFile);
const arg = (k, d) => { const i = process.argv.indexOf("--" + k); return i > 0 ? process.argv[i + 1] : d; };
const apkDir = arg("apk-dir"), out = arg("out"), rea = arg("rea", "rea"), conc = +arg("jobs", "3");
if (!apkDir || !out) { console.error("usage: collect.mjs --apk-dir DIR --out DIR [--rea rea] [--jobs 3]"); process.exit(2); }
mkdirSync(out, { recursive: true });
const apks = readdirSync(apkDir).filter(f => f.endsWith(".apk")).sort();
async function one(f) {
  const name = basename(f, ".apk"), p = join(apkDir, f);
  for (const [op, args, suffix] of [["inspect-android-package", [p, "--json"], "package"], ["search-android-classes", [p, "", "--json"], "classes"]]) {
    const { stdout } = await run(rea, [op, ...args], { maxBuffer: 1 << 30, timeout: 600000 });
    JSON.parse(stdout); // fail loudly if REA output is not JSON
    writeFileSync(join(out, `${name}.${suffix}.json`), stdout);
  }
  console.log("collected", name);
}
const q = [...apks];
await Promise.all(Array.from({ length: conc }, async () => { for (let f; (f = q.shift());) await one(f); }));
