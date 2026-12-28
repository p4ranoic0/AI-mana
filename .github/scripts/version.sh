#!/usr/bin/env bash
# One version for every app. VERSION at the repo root is the source; this script checks the copies the build tools
# need, or rewrites them all.
#   version.sh check        fails if any copy differs from VERSION
#   version.sh set 1.4.0    writes 1.4.0 to VERSION and every copy (Android versionCode = major*10000+minor*100+patch)
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$root"

files=(
  "AImana/project.yml|CFBundleShortVersionString: \"@V@\""
  "AImana/Mac/Info.plist|<string>@V@</string>"
  "AImana/Relay/Sources/RelayKit/RelayVersion.swift|current = \"@V@\""
  "Android/app/build.gradle.kts|versionName = \"@V@\""
  "Android/desktop/build.gradle.kts|packageVersion = \"@V@\""
  "Android/desktop/src/main/kotlin/com/henrrygarcia/aimana/desktop/Main.kt|APP_VERSION = \"@V@\""
  "Installers/windows/AImana.iss|#define AppVersion \"@V@\""
)

code_for() { IFS=. read -r major minor patch <<< "$1"; echo $((major * 10000 + minor * 100 + patch)); }

valid() { [[ "$1" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; }

check() {
  local version; version="$(tr -d '[:space:]' < VERSION)"
  valid "$version" || { echo "VERSION is not X.Y.Z: $version" >&2; exit 1; }
  local failed=0
  for entry in "${files[@]}"; do
    local file="${entry%%|*}" pattern="${entry#*|}"
    grep -qF "${pattern//@V@/$version}" "$file" || { echo "$file does not say $version" >&2; failed=1; }
  done
  grep -qF "versionCode = $(code_for "$version");" Android/app/build.gradle.kts \
    || { echo "Android/app/build.gradle.kts versionCode is not $(code_for "$version")" >&2; failed=1; }
  [[ $failed == 0 ]] && echo "All copies say $version"
  return $failed
}

set_version() {
  local new="$1"; valid "$new" || { echo "Not X.Y.Z: $new" >&2; exit 1; }
  local old; old="$(tr -d '[:space:]' < VERSION)"
  for entry in "${files[@]}"; do
    local file="${entry%%|*}" pattern="${entry#*|}"
    local from="${pattern//@V@/$old}" to="${pattern//@V@/$new}"
    FROM="$from" TO="$to" perl -0pi -e 's/\Q$ENV{FROM}\E/$ENV{TO}/g' "$file"
  done
  FROM="versionCode = $(code_for "$old");" TO="versionCode = $(code_for "$new");" \
    perl -0pi -e 's/\Q$ENV{FROM}\E/$ENV{TO}/g' Android/app/build.gradle.kts
  printf '%s\n' "$new" > VERSION
  check
}

case "${1:-}" in
  check) check ;;
  set) set_version "${2:?usage: version.sh set X.Y.Z}" ;;
  *) echo "usage: version.sh check | set X.Y.Z" >&2; exit 2 ;;
esac
