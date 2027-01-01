#!/bin/zsh
# Builds the release app and packs it into build/OpenBuds-<version>.dmg.
set -euo pipefail
cd "${0:A:h}/.."
scripts/build-app.sh release

version=$(plutil -extract CFBundleShortVersionString raw Resources/Info.plist)
dmg=build/OpenBuds-$version.dmg
stage=$(mktemp -d)
trap 'rm -rf "$stage"' EXIT
cp -R build/OpenBuds.app "$stage/"
ln -s /Applications "$stage/Applications"
hdiutil create -volname OpenBuds -srcfolder "$stage" -fs HFS+ -format UDZO -ov "$dmg"
shasum -a 256 "$dmg"
