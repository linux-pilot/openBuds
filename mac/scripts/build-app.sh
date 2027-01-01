#!/bin/zsh
# Builds build/OpenBuds.app. Usage: scripts/build-app.sh [release|debug]
set -euo pipefail
cd "${0:A:h}/.."
config=${1:-release}
app=build/OpenBuds.app
flags=(-c "$config")
# Release builds run on both Apple silicon and Intel.
[[ $config == release ]] && flags+=(--arch arm64 --arch x86_64)

swift build "${flags[@]}" --product OpenBuds
if [[ ! -f build/AppIcon.icns || scripts/make-icon.swift -nt build/AppIcon.icns ]]; then
    mkdir -p build
    swift scripts/make-icon.swift build/AppIcon.iconset
    iconutil -c icns build/AppIcon.iconset -o build/AppIcon.icns
fi

rm -rf "$app"
mkdir -p "$app/Contents/MacOS" "$app/Contents/Resources"
cp "$(swift build "${flags[@]}" --show-bin-path)/OpenBuds" "$app/Contents/MacOS/"
cp Resources/Info.plist "$app/Contents/"
cp build/AppIcon.icns "$app/Contents/Resources/"
cp -R Resources/Fonts licenses "$app/Contents/Resources/"
cp LICENSE "$app/Contents/Resources/licenses/GPL-3.0.txt"
# Ad-hoc signature: runs on the Mac that built it; elsewhere Gatekeeper asks first (see README).
codesign --force --options runtime --entitlements Resources/OpenBuds.entitlements --sign - "$app"
echo "Built $PWD/$app"
