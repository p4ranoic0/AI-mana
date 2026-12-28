#!/usr/bin/env bash
set -euo pipefail

root="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$root"
version="$(tr -d '[:space:]' < VERSION)"
bash .github/scripts/version.sh check
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
if [[ "${GITHUB_EVENT_NAME:-}" == push ]]; then
  [[ "$version" == "${GITHUB_REF_NAME#v}" ]]
fi

xcodegen generate --spec AImana/project.yml
derived="${AIMANA_DERIVED_DATA:-${RUNNER_TEMP:-${TMPDIR:-/tmp}}/aimana-mac-derived}"
xcodebuild -project AImana/AImana.xcodeproj -scheme AImanaMac -configuration Release \
  -destination 'platform=macOS' -derivedDataPath "$derived" \
  CODE_SIGNING_ALLOWED=NO build
app="$derived/Build/Products/Release/AImana.app"
[[ -d "$app" ]]
[[ "$(/usr/libexec/PlistBuddy -c 'Print CFBundleIdentifier' "$app/Contents/Info.plist")" == com.henrrygarcia.aimana.mac ]]
[[ "$(/usr/libexec/PlistBuddy -c 'Print CFBundleShortVersionString' "$app/Contents/Info.plist")" == "$version" ]]
# Developer ID when the release has one (MAC_SIGN_IDENTITY, e.g. "Developer ID Application: Name (TEAMID)");
# otherwise ad-hoc, which Gatekeeper blocks until the user allows it by hand.
identity="${MAC_SIGN_IDENTITY:-}"
if [[ -n "$identity" ]]; then
  codesign --force --deep --options runtime --timestamp -s "$identity" "$app"
else
  echo "MAC_SIGN_IDENTITY not set: ad-hoc signature (not notarizable)" >&2
  codesign --force --deep -s - "$app"
fi
codesign --verify --deep --strict --verbose=2 "$app"

mkdir -p dist
stage="$(mktemp -d "${TMPDIR:-/tmp}/aimana-dmg.XXXXXX")"
trap 'rm -rf "$stage"' EXIT
ditto "$app" "$stage/AImana.app"
ln -s /Applications "$stage/Applications"
hdiutil create -ov -srcfolder "$stage" -volname 'AI·mana' -format UDZO "dist/AImana-$version.dmg"
# Notarize with an App Store Connect API key (no Apple ID password): key file path, key ID and issuer ID.
if [[ -n "$identity" && -n "${NOTARY_KEY_PATH:-}" && -n "${NOTARY_KEY_ID:-}" && -n "${NOTARY_ISSUER_ID:-}" ]]; then
  codesign --force --timestamp -s "$identity" "dist/AImana-$version.dmg"
  xcrun notarytool submit "dist/AImana-$version.dmg" --key "$NOTARY_KEY_PATH" --key-id "$NOTARY_KEY_ID" \
    --issuer "$NOTARY_ISSUER_ID" --wait
  xcrun stapler staple "dist/AImana-$version.dmg"
  spctl --assess --type open --context context:primary-signature --verbose=2 "dist/AImana-$version.dmg"
elif [[ -n "$identity" ]]; then
  echo "NOTARY_KEY_PATH/NOTARY_KEY_ID/NOTARY_ISSUER_ID not set: signed but not notarized" >&2
fi
cp "dist/AImana-$version.dmg" dist/AImana.dmg
