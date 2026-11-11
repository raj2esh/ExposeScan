#!/usr/bin/env node
// Step 2: derive trackers.json from REA Evidence of reference APKs.
// Usage: node build.mjs --manifest ../../fixtures/sdk-manifest.json --rea ../../fixtures/rea --out out/trackers.json [--data-version 1] [--explain <sdk-id|prefix>]
import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { dirname } from "node:path";
import { loadApp, classMatches } from "./lib.mjs";

const arg = (k, d) => { const i = process.argv.indexOf("--" + k); return i > 0 ? process.argv[i + 1] : d; };
const manifestPath = arg("manifest"), reaDir = arg("rea"), out = arg("out", "out/trackers.json"), explain = arg("explain");
if (!manifestPath || !reaDir) { console.error("usage: build.mjs --manifest F --rea DIR [--out F] [--data-version N] [--explain ID|PREFIX]"); process.exit(2); }

// Never attributable to a tracker, even if it appears unique to one reference APK (common libraries).
const DENY = ["java", "javax", "kotlin", "kotlinx", "androidx", "android", "okhttp3", "okio", "retrofit2", "com.google.android.gms.common", "com.google.android.gms.tasks",
  "com.google.android.gms.base", "com.google.common", "com.google.gson", "com.google.protobuf", "org.jetbrains", "org.intellij", "org.json", "org.slf4j", "dagger", "javax.inject", "_COROUTINE"];
const MIN_SEGMENTS = 2, MIN_CLASSES = 3, MAX_DEPTH = 7, MAX_CLASS_SIGS = 12;

const manifest = JSON.parse(readFileSync(manifestPath, "utf8"));
const apps = new Map(manifest.apps.map(a => [a.module, { ...a, data: loadApp(reaDir, a.module) }]));
const log = []; // {sdk, prefix, decision, reason}
const note = (sdk, prefix, decision, reason) => log.push({ sdk, prefix, decision, reason });

const under = (classes, p) => classes.filter(c => classMatches(c, p));
const denied = p => DENY.find(d => p === d || p.startsWith(d + "."));
const children = (classes, p) => [...new Set(under(classes, p).map(c => c.slice(p.length + 1)).filter(r => r.includes(".")).map(r => `${p}.${r.split(".")[0]}`))].sort();

function accept(sdk, S, p, depth) {
  const mine = under(S.data.classes, p);
  if (mine.length === 0) return [];
  const d = denied(p);
  if (d) { note(sdk, p, "reject", `common-library denylist (${d})`); return []; }
  if (p.split(".").length < MIN_SEGMENTS) { note(sdk, p, "reject", `below minimum specificity (<${MIN_SEGMENTS} segments)`); return []; }
  const sharers = [...apps.values()].filter(o => o.module !== S.module && o.id !== S.id && under(o.data.classes, p).length > 0);
  if (sharers.length) {
    note(sdk, p, "descend", `shared with ${sharers.map(o => o.module).join(", ")}; trying narrower packages`);
    if (depth >= MAX_DEPTH) return [];
    // classes sitting directly in the shared package: keep those unique to this SDK as class-level signatures (capped)
    const direct = [...new Set(mine.filter(c => !c.slice(p.length + 1).includes(".")).map(c => c.split("$")[0]))].sort()
      .filter(c => !sharers.some(o => under(o.data.classes, c).length > 0) && !/\.(R|BuildConfig)$/.test(c) && !/\.zz?[a-z0-9]{0,3}$/.test(c)); // zz* names are Google's per-release obfuscation: version-fragile, so skipped
    const picked = direct.slice(0, MAX_CLASS_SIGS);
    for (const c of picked) note(sdk, c, "accept-class", `unique class inside shared package ${p}`);
    if (direct.length > picked.length) note(sdk, p, "cap", `${direct.length - picked.length} further unique classes not listed (cap ${MAX_CLASS_SIGS})`);
    return [...picked, ...children(S.data.classes, p).flatMap(c => accept(sdk, S, c, depth + 1))];
  }
  if (mine.length < MIN_CLASSES) { note(sdk, p, "reject", `only ${mine.length} class(es); needs >=${MIN_CLASSES}`); return []; }
  note(sdk, p, "accept", `unique to ${sdk} among ${apps.size - 1} other reference APKs; ${mine.length} classes`);
  return [p];
}

const trackers = [];
for (const S of apps.values()) {
  if (S.clean) continue;
  const prefixes = [...new Set(S.hintRoots.flatMap(r => accept(S.id, S, r, 0)))].sort();
  // drop prefixes already covered by a shorter accepted prefix
  const minimal = prefixes.filter(p => !prefixes.some(q => q !== p && p.startsWith(q + ".")));
  const others = [...apps.values()].filter(o => o.module !== S.module);
  const inOthersComp = n => others.some(o => o.data.components.some(c => c.name === n));
  const components = S.data.components.map(c => c.name).filter(n => minimal.some(p => classMatches(n, p)) && !inOthersComp(n)).sort();
  const inOthersMeta = k => others.some(o => o.data.metaKeys.includes(k));
  const keyOk = k => S.hintRoots.some(r => k.startsWith(r + ".")) || minimal.some(p => k.startsWith(p + ".")) || (k.includes(":") && minimal.some(p => classMatches(k.split(":").slice(1).join(":"), p)));
  const metaKeys = S.data.metaKeys.filter(k => keyOk(k) && !inOthersMeta(k));
  for (const k of S.data.metaKeys) note(S.id, k, metaKeys.includes(k) ? "accept-meta" : "reject-meta", metaKeys.includes(k) ? "meta-data key under SDK namespace, unique" : "not under SDK namespace or shared");
  const classCount = minimal.reduce((n, p) => n + under(S.data.classes, p).length, 0);
  const confidence = minimal.length === 0 ? "none" : classCount >= 20 ? "high" : classCount >= 5 ? "medium" : "low";
  if (minimal.length === 0) { console.error(`WARNING: no accepted prefixes for ${S.id}`); continue; }
  const version = S.dep.split(":").pop();
  trackers.push({
    id: S.id, name: S.name, vendor: S.vendor, category: S.category, prefixes: minimal, components, metaKeys, confidence,
    sourceEvidenceIds: [S.data.packageEvidenceId, S.data.classesEvidenceId], sdkVersionsSeen: [version],
    referenceApk: { name: S.module, sha256: S.data.sha256 }, dependency: S.dep,
  });
}
trackers.sort((a, b) => a.id.localeCompare(b.id));
const any = [...apps.values()][0].data.engine;
const doc = {
  schemaVersion: 1, dataVersion: +arg("data-version", "1"),
  generatedBy: { tool: "signature-pipeline", rea: "see engine", engine: { name: any.name, version: any.version, artifactSha256: any.artifact_sha256, sourceRevision: any.source_revision } },
  rules: { minSegments: MIN_SEGMENTS, minClasses: MIN_CLASSES, matching: "class === prefix || class startsWith prefix + '.'", denylist: DENY },
  cleanReferences: [...apps.values()].filter(a => a.clean).map(a => ({ name: a.module, sha256: a.data.sha256 })),
  trackers,
};
mkdirSync(dirname(out), { recursive: true });
writeFileSync(out, JSON.stringify(doc, null, 1) + "\n");
writeFileSync(out.replace(/\.json$/, ".explain.json"), JSON.stringify(log, null, 1) + "\n");
console.log(`wrote ${out}: ${trackers.length} trackers, ${trackers.reduce((n, t) => n + t.prefixes.length, 0)} prefixes`);
if (explain) {
  const rows = log.filter(r => r.sdk === explain || r.prefix === explain || r.prefix.startsWith(explain));
  if (!rows.length) console.log(`no decisions recorded for "${explain}"`);
  for (const r of rows) console.log(`${r.decision.padEnd(11)} ${r.sdk.padEnd(20)} ${r.prefix}  -- ${r.reason}`);
}
