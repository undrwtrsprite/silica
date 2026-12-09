#!/usr/bin/env bash
# Builds and signs a standalone game-engine hotfix bundle (Silica-stage-<version>.tar.gz + .sig)
# so bugfixes to hooks/agent/mcprep/shaders ship without rebuilding or restarting Silica.app.
# Usage: ./make_stage_hotfix.sh <hotfix-version> <min-app-version> "<summary>"
set -euo pipefail
cd "$(dirname "$0")"

if [ "$#" -lt 3 ]; then
  echo "usage: $0 <hotfix-version> <min-app-version> \"<summary>\"" >&2
  exit 2
fi

VERSION="$1"
MIN_APP="$2"
SUMMARY="$3"
ARCHIVE="Silica-stage-$VERSION.tar.gz"

( cd .. && source scripts/env.sh >/dev/null && gradle -q :hooks:stageGame )
STAGE=../hooks/build/stage
[ -f "$STAGE/launch.json" ] || { echo "Missing $STAGE/launch.json" >&2; exit 1; }

rm -f "$ARCHIVE" "$ARCHIVE.sig"
COPYFILE_DISABLE=1 tar -C "$STAGE" -czf "$ARCHIVE" .
if [ -f "${SILICA_SIGNING_KEY:-$HOME/.config/silica/update-signing.key}" ]; then
  swift sign_update.swift "$ARCHIVE"
else
  echo "warning: no update signing key found; $ARCHIVE.sig was not created" >&2
fi

echo "built $PWD/$ARCHIVE ($(du -h "$ARCHIVE" | cut -f1))"
shasum -a 256 "$ARCHIVE"
echo ""
echo "Upload $ARCHIVE and $ARCHIVE.sig to GitHub release tag stage-$VERSION, then put this in website/hotfix.json:"
cat <<JSON
{
  "active": true,
  "version": "$VERSION",
  "minApp": "$MIN_APP",
  "summary": "$SUMMARY",
  "archiveURL": "https://github.com/undrwtrsprite/silica/releases/download/stage-$VERSION/$ARCHIVE",
  "signatureURL": "https://github.com/undrwtrsprite/silica/releases/download/stage-$VERSION/$ARCHIVE.sig"
}
JSON
