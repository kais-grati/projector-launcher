#!/bin/bash
set -euo pipefail
SDK=/home/kais/tools/android-sdk
BT=$SDK/build-tools/35.0.0
JAR=$SDK/platforms/android-35/android.jar
JDK=$(ls -d /home/kais/tools/jdk-17* | head -1)
export PATH="$JDK/bin:$PATH"
cd /home/kais/projector-home

rm -rf build
mkdir -p build/compiled build/gen build/classes build/dex

$BT/aapt2 compile --dir res -o build/compiled/res.zip
$BT/aapt2 link -o build/base.apk -I "$JAR" --manifest AndroidManifest.xml \
  --java build/gen --min-sdk-version 32 --target-sdk-version 35 \
  -A assets \
  --version-code 1 --version-name 1.0 build/compiled/res.zip

# The Jellyfin token is kept out of git in secrets.properties.
SECRETS=secrets.properties
TOKEN=""
if [ -f "$SECRETS" ]; then
  TOKEN=$(sed -n 's/^jellyfin\.token=//p' "$SECRETS" | head -n 1)
fi
mkdir -p build/gen/com/projectorhome
cat > build/gen/com/projectorhome/Secrets.java <<EOF
package com.projectorhome;

final class Secrets {
    static final String JELLYFIN_TOKEN = "${TOKEN}";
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

KS=/home/kais/projector-home/debug.keystore
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -storepass android -alias androiddebugkey \
    -keypass android -dname "CN=Android Debug,O=Android,C=US" \
    -keyalg RSA -keysize 2048 -validity 10000 -storetype pkcs12 >/dev/null 2>&1
fi
$BT/apksigner sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --out app.apk aligned.apk

echo "built: /home/kais/projector-home/build/app.apk"
