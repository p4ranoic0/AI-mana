#!/usr/bin/env bash
# Installs one fixed XcodeGen release, checked against its SHA-256, so the generated project does not change
# whenever Homebrew ships a new version. Bump both lines together.
set -euo pipefail
version=2.46.0
sha256=4d9e34b62172d645eed6457cac13fc222569974098ef4ee9c3368bedf0196806
dir="$RUNNER_TEMP/xcodegen-$version"
mkdir -p "$dir"
curl -fsSL -o "$dir/xcodegen.zip" "https://github.com/yonaskolb/XcodeGen/releases/download/$version/xcodegen.zip"
echo "$sha256  $dir/xcodegen.zip" | shasum -a 256 -c -
unzip -q "$dir/xcodegen.zip" -d "$dir"
echo "$dir/xcodegen/bin" >> "$GITHUB_PATH"
