#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
GH="$(command -v gh || echo "$HOME/.local/bin/gh")"

[[ "${1:-}" == "--no-build" ]] || ./gradlew assembleRelease --console=plain

version="$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)"
tag="v$version"
apk="$(mktemp -d)/Plaza.apk"
cp app/build/outputs/apk/release/app-release.apk "$apk"

if "$GH" release view "$tag" >/dev/null 2>&1; then
  "$GH" release upload "$tag" "$apk" --clobber
  "$GH" release edit "$tag" --latest
else
  "$GH" release create "$tag" "$apk" --title "Plaza $version" --latest \
    --notes "Install Plaza.apk on Android (allow installs from your browser or file manager)."
fi

repo="$("$GH" repo view --json nameWithOwner -q .nameWithOwner)"
echo "Published $tag: https://github.com/$repo/releases/latest/download/Plaza.apk"
