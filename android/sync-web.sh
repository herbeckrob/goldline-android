#!/usr/bin/env bash
# Sync the built GoldLine web app into the Android project's bundled assets.
# Run this after every web build, before assembling the APK.
#
#   bash android/sync-web.sh
#
# It copies client/dist/ (the production web build) into
# android/app/src/main/assets/public/, which MainActivity loads.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="$ROOT/client/dist"
DST="$ROOT/android/app/src/main/assets/public"
if [ ! -f "$SRC/index.html" ]; then
  echo "client/dist/index.html not found — build the web app first." >&2
  exit 1
fi
rm -rf "$DST"
mkdir -p "$DST"
cp -r "$SRC"/. "$DST"/
echo "Synced $SRC -> $DST"
