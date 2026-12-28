#!/usr/bin/env bash
# Opens a throwaway copy of Silica as a brand new user would meet it, to walk through first-run setup. It has its own data folder,
# its own preferences and no Keychain, so your real Silica is not touched. Each run starts from zero; --keep resumes the last one.
set -euo pipefail
cd "$(dirname "$0")"
[ -d Silica.app ] || ./build_app.sh
T="$(cd .. && pwd)/build/setup-test"
COPY="$T/Silica Test.app"
ID=dev.betavk.launcher.setuptest
pkill -f "$COPY/Contents/MacOS/" 2>/dev/null && sleep 1 || true
[ "${1:-}" = "--keep" ] || { rm -rf "$T"; defaults delete "$ID" >/dev/null 2>&1 || true; }
mkdir -p "$T/support"
rm -rf "$COPY"
cp -R Silica.app "$COPY"
PLIST="$COPY/Contents/Info.plist"
/usr/libexec/PlistBuddy -c "Set :CFBundleIdentifier $ID" -c "Set :CFBundleName Silica Test" -c "Set :CFBundleDisplayName Silica Test" -c "Delete :CFBundleURLTypes" "$PLIST"
codesign --force --deep --sign - "$COPY" 2>/dev/null
open -n --env SILICA_TEST_RUN=1 --env SILICA_SUPPORT_DIR="$T/support" "$COPY"
echo "Silica Test is open. Its files are in $T/support"
