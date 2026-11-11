# Decisions log

- Working name **ExposeScan** (package `app.exposescan`); final name/branding is the owner's decision.
- Fixtures are apps *I* built from public Maven SDK dependencies (one SDK per app). No third-party APKs were downloaded.
- Trackers: attribution only under vendor hint roots AND unique versus every other reference APK; shared packages descend to unique sub-packages / unique classes (capped 12/package); `zz*` obfuscated Google names skipped (version-fragile). `--explain` shows each decision (`out/trackers.explain.json`).
- No Exodus Privacy data used (licence not reviewed; owner would need to approve).
- Persistence: JSON files in app-private storage instead of Room (avoids KSP/kapt toolchain risk; still on-device only).
- DEX reader: own ~150-line streaming parser (public format spec, no dependency/licence). Reads index tables + needed strings only; bounded by size/time/class-count limits.
- Matching boundary: class == prefix or followed by `.` or `$`.
- Oracle findings (REA = JADX view vs DEX truth): JADX omits nested/synthetic classes (same packages), renames dashed names (`-IA`), synthesises `defpackage.*` classes, and omits nothing the DEX has otherwise. On device the OS adds implied permissions (FINE->COARSE location) and disabled components need `MATCH_DISABLED_COMPONENTS`. Fixture APKs are debug builds so REA correctly reports `debuggable=true`.
- Known false-positive class: system components such as Google Play services legitimately contain Measurement/Ads code and are reported as containing those SDKs (they are "contained", not "used").
- Billing, export, monitoring, Play-policy research, store drafts: NOT done yet (see TASKS.md).
