#!/usr/bin/env node
// Step 4: derive the *expected* on-device facts for each fixture APK from REA Evidence (independent of the Android code), for the instrumented oracle test.
// Usage: node expected.mjs --manifest ../../fixtures/sdk-manifest.json --rea ../../fixtures/rea --trackers out/trackers.json --out ../../fixtures/rea-expected
import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { join } from "node:path";
import { loadApp, matchApp } from "./lib.mjs";
const arg = (k, d) => { const i = process.argv.indexOf("--" + k); return i > 0 ? process.argv[i + 1] : d; };
const manifest = JSON.parse(readFileSync(arg("manifest"), "utf8")), reaDir = arg("rea"), out = arg("out");
const { trackers } = JSON.parse(readFileSync(arg("trackers", "out/trackers.json"), "utf8"));
mkdirSync(out, { recursive: true });
for (const a of manifest.apps) {
  const pkg = JSON.parse(readFileSync(join(reaDir, `${a.module}.package.json`), "utf8")).normalized_result;
  const app = loadApp(reaDir, a.module);
  const appTag = pkg.manifest.text.match(/<application\b[\s\S]*?>/)?.[0] ?? "";
  const attr = n => appTag.match(new RegExp(`android:${n}="([^"]*)"`))?.[1];
  const target = +pkg.target_sdk;
  const doc = {
    module: a.module, packageName: pkg.package_name, minSdk: +pkg.min_sdk, targetSdk: target,
    debuggable: attr("debuggable") === "true",
    allowBackup: attr("allowBackup") !== "false",
    cleartextAllowed: attr("usesCleartextTraffic") !== undefined ? attr("usesCleartextTraffic") === "true" : target < 28,
    permissions: [...pkg.permissions].sort(),
    components: pkg.components.items.map(c => ({
      kind: c.kind, name: c.name, exported: !!c.exported, permission: c.permission ?? null,
      isLauncher: c.actions.includes("android.intent.action.MAIN") && c.categories.includes("android.intent.category.LAUNCHER"),
    })).sort((x, y) => (x.kind + x.name).localeCompare(y.kind + y.name)),
    trackerIds: matchApp(app, trackers).map(h => h.id).sort(),
    sourceEvidenceId: JSON.parse(readFileSync(join(reaDir, `${a.module}.package.json`), "utf8")).evidence_id,
  };
  writeFileSync(join(out, `${a.module}.expected.json`), JSON.stringify(doc, null, 1) + "\n");
}
console.log("wrote expected facts for", manifest.apps.length, "apps");
