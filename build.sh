#!/bin/bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/tools/android-sdk}}"
BT="$SDK/build-tools/35.0.0"
JAR="$SDK/platforms/android-35/android.jar"

JDK="$(ls -d "$HOME"/tools/jdk-17* 2>/dev/null | head -1 || true)"
if [ -z "$JDK" ] && [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/javac" ]; then
  JDK="$JAVA_HOME"
fi

if [ -z "$JDK" ] || [ ! -x "$JDK/bin/javac" ]; then
  echo "JDK 17 not found. Set JAVA_HOME or install it under $HOME/tools." >&2
  exit 1
fi
if [ ! -x "$BT/aapt2" ]; then
  echo "Android SDK not found at $SDK (build-tools 35.0.0 required)." >&2
  exit 1
fi

export PATH="$JDK/bin:$PATH"

rm -rf build
mkdir -p build/compiled build/gen build/classes build/dex

$BT/aapt2 compile --dir res -o build/compiled/res.zip
$BT/aapt2 link -o build/base.apk -I "$JAR" --manifest AndroidManifest.xml \
  --java build/gen --min-sdk-version 32 --target-sdk-version 35 \
  -A assets \
  --version-code 1 --version-name 1.0 build/compiled/res.zip

# Local configuration is kept out of git in secrets.properties.
SECRETS="$ROOT/secrets.properties"
get_secret() {
  [ -f "$SECRETS" ] || return 0
  sed -n "s/^$1=//p" "$SECRETS" | head -n 1
}

TOKEN="$(get_secret jellyfin.token)"
URL="$(get_secret jellyfin.url)"
USER="$(get_secret jellyfin.user)"
LIBRARY="$(get_secret jellyfin.library)"

[ -n "$URL" ] || URL="http://localhost:8096"
while [ "${URL%/}" != "$URL" ]; do URL="${URL%/}"; done

mkdir -p build/gen/com/projectorhome
cat > build/gen/com/projectorhome/Secrets.java <<EOF
package com.projectorhome;

final class Secrets {
    static final String JELLYFIN_TOKEN = "${TOKEN}";
    static final String JELLYFIN_URL = "${URL}";
    static final String JELLYFIN_USER = "${USER}";
    static final String JELLYFIN_LIBRARY = "${LIBRARY}";
}
EOF

javac --release 8 -Xlint:-options \
  -classpath "$JAR" \
  -d build/classes $(find src build/gen -name '*.java')

$BT/d8 --lib "$JAR" --min-api 32 --release --output build/dex \
  $(find build/classes -name '*.class')

cd build
zip -q -j base.apk dex/classes.dex
$BT/zipalign -f 4 base.apk aligned.apk

KS="$ROOT/debug.keystore"
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -storepass android -alias androiddebugkey \
    -keypass android -dname "CN=Android Debug,O=Android,C=US" \
    -keyalg RSA -keysize 2048 -validity 10000 -storetype pkcs12 >/dev/null 2>&1
fi
$BT/apksigner sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --out app.apk aligned.apk

echo "built: $ROOT/build/app.apk"
