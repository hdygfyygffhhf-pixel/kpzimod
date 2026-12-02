#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Kpzi Mod Manager build: SMAPILoader (GPL-3.0, NRTnarathip) + Kpzi changes. See BUILDING.md.
set -euo pipefail

checkout=${1:?Path to the SMAPILoader checkout}
references=$(realpath "${2:?Directory with the three local build references}")
destination=$(realpath -m "${3:?Destination APK path}")
project=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
upstream_commit=70a24783e3d73b62144afb7076d95920435ad4ba
: "${ANDROID_HOME:?Path to the Android SDK}"
: "${KPZI_JDK17:?JDK 17 for .NET Android}"
: "${KPZI_JDK21:?JDK 21 for Gradle}"
: "${KPZI_KEYSTORE:?Path to the existing Kpzi debug keystore}"

build_dir=$(mktemp -d)
trap 'rm -rf -- "$build_dir"' EXIT
if git -C "$checkout" cat-file -e "$upstream_commit^{commit}" 2>/dev/null; then
  git -C "$checkout" archive "$upstream_commit" | tar -xf - -C "$build_dir"
else
  # The corresponding source archive includes the pinned tree without Git metadata.
  test -f "$checkout/SMAPIGameLoader/SMAPIGameLoader.csproj"
  cp -a -- "$checkout/." "$build_dir/"
fi
JAVA_HOME="$KPZI_JDK21" "${KPZI_GRADLE:-gradle}" -p "$project" -PembeddedSmapi :embedded-ui:packageSmapiUi
python3 "$project/native-smapi/configure.py" "$build_dir" \
  --ui "$project/embedded-ui/build/outputs/smapi/kpzi-ui.zip" --game-refs "$references"

cd "$build_dir"
dotnet build SMAPIGameLoader/SMAPIGameLoader.csproj -c Release \
  -p:RuntimeIdentifier=android-arm64 -p:AndroidSdkDirectory="$ANDROID_HOME" \
  -p:JavaSdkDirectory="$KPZI_JDK17" -p:AndroidKeyStore=true \
  -p:AndroidSigningKeyStore="$KPZI_KEYSTORE"

# Retain the SDK's application libraries and replace only the Mono binary required by SMAPI.
# Keep the SDK installation untouched and sign the APK after the replacement.
apk_dir=SMAPIGameLoader/bin/Release/net9.0-android/android-arm64
apk_name=com.aistudio.kpzimodmanager.svkpmz
apk="$apk_dir/$apk_name.apk"
test -f "$apk" || apk="$apk_dir/$apk_name-Signed.apk"
runtime=SharedLibs/native/arm64-v8a/libmonosgen-2.0.so
python3 "$project/native-smapi/package_mono.py" "$apk" "$runtime" kpzi-unsigned.apk

build_tools=$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -Vr | sed -n '1p')
"$build_tools/zipalign" -f -P 16 4 kpzi-unsigned.apk kpzi-aligned.apk
PATH="$KPZI_JDK17/bin:$PATH" "$build_tools/apksigner" sign \
  --ks "$KPZI_KEYSTORE" --ks-key-alias androiddebugkey \
  --ks-pass pass:android --key-pass pass:android --out kpzi-signed.apk kpzi-aligned.apk
PATH="$KPZI_JDK17/bin:$PATH" "$build_tools/apksigner" verify kpzi-signed.apk
python3 "$project/native-smapi/package_mono.py" --verify kpzi-signed.apk "$runtime"
install -D -m 644 kpzi-signed.apk "$destination"
