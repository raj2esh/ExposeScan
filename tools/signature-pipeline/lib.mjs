// Shared helpers for the signature pipeline: loading REA Evidence, and the matching rule that the Android app mirrors.
import { readFileSync, existsSync } from "node:fs";
import { join } from "node:path";

export function loadApp(reaDir, name) {
  const pkg = JSON.parse(readFileSync(join(reaDir, `${name}.package.json`), "utf8"));
  const cls = JSON.parse(readFileSync(join(reaDir, `${name}.classes.json`), "utf8"));
  const n = pkg.normalized_result;
  const manifest = n.manifest?.text ?? "";
  const metaKeys = [...manifest.matchAll(/<meta-data[^>]*?android:name="([^"]+)"/g)].map(m => m[1]);
  return {
    name,
    packageName: n.package_name,
    sha256: pkg.subject.digest.sha256,
    packageEvidenceId: pkg.evidence_id,
    classesEvidenceId: cls.evidence_id,
    classes: [...new Set(cls.normalized_result.matches)].sort(),
    classCoverage: cls.normalized_result.coverage,
    permissions: [...n.permissions].sort(),
    components: n.components.items.map(c => ({ kind: c.kind, name: c.name, exported: c.exported, permission: c.permission })),
    metaKeys: [...new Set(metaKeys)].sort(),
    engine: n.engine,
  };
}

/** Matching rule (mirrored exactly by the Kotlin matcher): class matches prefix p iff class === p, or class starts with p followed by a name boundary ('.' or '$'). */
export function classMatches(cls, prefix) {
  if (cls === prefix) return true;
  if (!cls.startsWith(prefix)) return false;
  const c = cls[prefix.length];
  return c === "." || c === "$";
}

export function matchApp(app, trackers) {
  const hits = [];
  for (const t of trackers) {
    const prefixHits = t.prefixes.filter(p => app.classes.some(c => classMatches(c, p)));
    const componentHits = t.components.filter(c => app.components.some(x => x.name === c));
    const metaHits = t.metaKeys.filter(k => app.metaKeys.includes(k));
    if (prefixHits.length || componentHits.length || metaHits.length) hits.push({ id: t.id, prefixHits, componentHits, metaHits });
  }
  return hits;
}
