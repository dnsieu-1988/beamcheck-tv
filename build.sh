#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Set ANDROID_SDK_ROOT or ANDROID_HOME}}"
tools="$sdk/build-tools/35.0.0"
platform="$sdk/platforms/android-35/android.jar"
out="$PWD/build"
src=app/src/main
if [[ ! -x "$tools/aapt2" || ! -f "$platform" ]]; then
  echo 'Install Android SDK packages platforms;android-35 and build-tools;35.0.0.' >&2
  exit 1
fi

mkdir -p "$out/classes" "$out/dex" "$out/generated" "$PWD/dist"
"$tools/aapt2" compile --dir "$src/res" -o "$out/resources.zip"
"$tools/aapt2" link -I "$platform" --manifest "$src/AndroidManifest.xml" \
  --java "$out/generated" -o "$out/resources.apk" "$out/resources.zip"

sources=()
while IFS= read -r -d '' source; do sources+=("$source"); done \
  < <(find "$src/java" "$out/generated" -name '*.java' -print0)
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -encoding UTF-8 -classpath "$platform" -d "$out/classes" "${sources[@]}"
java -m jdk.jartool/sun.tools.jar.Main cf "$out/classes.jar" -C "$out/classes" .
"$tools/d8" --min-api 28 --lib "$platform" --output "$out/dex" "$out/classes.jar"
cp "$out/resources.apk" "$out/unsigned.apk"
(cd "$out/dex" && zip -q -j "$out/unsigned.apk" classes.dex)
"$tools/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"

if [[ -n "${BEAMCHECK_KEYSTORE:-}" ]]; then
  : "${BEAMCHECK_KEY_ALIAS:?Set BEAMCHECK_KEY_ALIAS}"
  : "${BEAMCHECK_STORE_PASS:?Set BEAMCHECK_STORE_PASS}"
  export BEAMCHECK_STORE_PASS
  key="$BEAMCHECK_KEYSTORE"
  alias="$BEAMCHECK_KEY_ALIAS"
  pass=env:BEAMCHECK_STORE_PASS
  apk="$PWD/dist/BeamCheck-TV-0.1.0.apk"
else
  key="$out/preview.keystore"
  alias=androiddebugkey
  pass=pass:android
  apk="$PWD/dist/BeamCheck-TV-0.1.0-preview.apk"
  if [[ ! -f "$key" ]]; then
    keytool -genkeypair -keystore "$key" -storetype PKCS12 -storepass android \
      -alias "$alias" -keyalg RSA -keysize 2048 -validity 10000 \
      -dname 'CN=BeamCheck Preview'
  fi
fi

"$tools/apksigner" sign --ks "$key" --ks-key-alias "$alias" --ks-pass "$pass" \
  --v4-signing-enabled false --out "$apk" "$out/aligned.apk"
"$tools/apksigner" verify --verbose "$apk"
(cd dist && shasum -a 256 "$(basename "$apk")" > "$(basename "$apk").sha256")
