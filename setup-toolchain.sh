#!/bin/bash
set -euo pipefail
mkdir -p /home/kais/tools/android-sdk
cd /home/kais/tools

if [ ! -d /home/kais/tools/jdk-17* ]; then
  echo "== downloading JDK 17"
  curl -L --fail -o jdk17.tar.gz "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"
  tar xzf jdk17.tar.gz
fi
JDK_DIR=$(ls -d /home/kais/tools/jdk-17* | head -1)
export JAVA_HOME="$JDK_DIR"
export PATH="$JAVA_HOME/bin:$PATH"

if [ ! -x /home/kais/tools/android-sdk/cmdline-tools/latest/bin/sdkmanager ]; then
  echo "== downloading Android commandline tools"
  curl -L --fail -o cmdline-tools.zip "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
  rm -rf /home/kais/tools/android-sdk/cmdline-tools-tmp
  unzip -q cmdline-tools.zip -d /home/kais/tools/android-sdk/
  mv /home/kais/tools/android-sdk/cmdline-tools /home/kais/tools/android-sdk/cmdline-tools-tmp
  mkdir -p /home/kais/tools/android-sdk/cmdline-tools/latest
  mv /home/kais/tools/android-sdk/cmdline-tools-tmp/* /home/kais/tools/android-sdk/cmdline-tools/latest/
fi

SDKM=/home/kais/tools/android-sdk/cmdline-tools/latest/bin/sdkmanager
echo "== accepting licenses"
yes | "$SDKM" --sdk_root=/home/kais/tools/android-sdk --licenses >/dev/null || true
echo "== installing platform 35 + build-tools 35"
"$SDKM" --sdk_root=/home/kais/tools/android-sdk "platforms;android-35" "build-tools;35.0.0" "platform-tools"
echo "== done"
