# ExposeScan task list

- [x] 1. Pipeline environment: Node 24.22.1, JDK 21, REA 6.8.0, jadx-headless-mcp 0.7.1 (SHA-256 verified), `rea doctor --provider jadx` healthy
- [x] 2. 16 fixture APKs built by me (clean x3, analytics, ads, 11 single-SDK apps); REA Evidence saved in fixtures/rea
- [x] 3. Signature pipeline MVP (collect/build/validate/expected, `--explain`) -> trackers.json (13 trackers)
- [x] 4. Android skeleton, manifest guard script
- [ ] 4b. CI workflow (GitHub Actions file) wired to scripts/manifest-guard.sh  (script done, workflow file TODO)
- [x] 5. Package enumeration + metadata analysis + scoring, JVM tests + device oracle (16/16 fixtures installed on vivo)
- [x] 6. DEX class-name reader (streaming) + tracker matching, oracle tests vs REA (JVM, 16 APKs)
- [ ] 7. UI (home, list, detail, settings, limitations) + accessibility pass
- [ ] 8. Billing, export, monitoring
- [ ] 9. Hardening, performance on device, docs, store drafts, final end-to-end run

## Status notes (honest)
- Verified: 33 JVM tests; 16-fixture device oracle (permissions, components, flags, trackers) on vivo Android 15; full on-device scan of 411 apps in ~2 min with app in foreground.
- Not verified: scan while app is backgrounded (instrumentation stalled when another app held the shared phone's foreground); other devices; TalkBack; Compose UI tests; billing; export; monitoring; CI workflow file; Play policy research.

## Verification round 2 (vivo, Android 15)
- Status bar icons visible on light theme (screenshot checked).
- UiFlowTest: 6/6 Compose UI tests pass on device (scan summary, search + free-tier detail, tracker filter, paywall disabled without billing, no-INTERNET proof, unlocked breakdown names AdMob).
- Background scan: runs but is heavily throttled by the OS (94->146 apps in 40 s backgrounded vs ~150 apps in 25 s foreground; a 108 s background attempt did not finish 411). Foreground service would be needed for reliable background scanning; not implemented. This explains the earlier instrumentation stalls.
- Still unverified: TalkBack, other devices/Android versions, billing, export, monitoring.
