#!/bin/bash
# CI guard: the merged manifest of every variant must NOT contain android.permission.INTERNET (or other network permissions).
# Usage: scripts/manifest-guard.sh [dir]   (run after assembleDebug/assembleRelease)
set -u
ROOT="${1:-app/build/intermediates}"
FORBIDDEN='android.permission.(INTERNET|ACCESS_NETWORK_STATE|ACCESS_WIFI_STATE|CHANGE_NETWORK_STATE|CHANGE_WIFI_STATE)'
mapfile -t files < <(find "$ROOT" -path '*merged*manifest*' -name AndroidManifest.xml 2>/dev/null)
[ ${#files[@]} -gt 0 ] || { echo "manifest-guard: no merged manifests found under $ROOT (build first)"; exit 2; }
bad=0
for f in "${files[@]}"; do
  if grep -En "$FORBIDDEN" "$f"; then echo "manifest-guard: FORBIDDEN permission in $f"; bad=1; else echo "manifest-guard: OK $f"; fi
done
exit $bad
