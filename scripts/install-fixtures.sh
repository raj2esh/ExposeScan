#!/bin/bash
# Installs / removes the 16 benign fixture apps (package fx.*) on the connected device. Usage: scripts/install-fixtures.sh [install|remove] [adb serial]
ADB=${ADB:-$HOME/Android/platform-tools/adb}; S=${2:+-s $2}; DIR="$(dirname "$0")/../fixtures/apk"
case "${1:-install}" in
  install) for f in "$DIR"/*.apk; do echo "$(basename $f): $($ADB $S install -r -t "$f" 2>&1 | tail -1)"; done ;;
  remove) for f in "$DIR"/*.apk; do p=$(basename "$f" .apk); case $p in clean|clean2|risky|analytics|ads) pk=fx.$p;; sdk_*) pk=fx.${p/_/};; esac; echo "$pk: $($ADB $S uninstall $pk 2>&1 | tail -1)"; done ;;
esac
