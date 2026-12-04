#!/bin/bash
set -euo pipefail

TOOLS="${PROJECTOR_TOOLS:-$HOME/tools}"
SDK="$TOOLS/android-sdk"

mkdir -p "$SDK"
cd "$TOOLS"

if ! ls -d "$TOOLS"/jdk-17* >/dev/null 2>&1; then
  echo "== downloading JDK 17"
  curl -L --fail -o jdk17.tar.gz "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"
  tar xzf jdk17.tar.gz
fi
JDK_DIR=$(ls -d "$TOOLS"/jdk-17* | head -1)
export JAVA_HOME="$JDK_DIR"
export PATH="$JAVA_HOME/bin:$PATH"

if [ ! -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]; then
  echo "== downloading Android commandline tools"
  curl -L --fail -o cmdline-tools.zip "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
  rm -rf "$SDK/cmdline-tools-tmp"
  unzip -q cmdline-tools.zip -d "$SDK/"
  mv "$SDK/cmdline-tools" "$SDK/cmdline-tools-tmp"
  mkdir -p "$SDK/cmdline-tools/latest"
  mv "$SDK/cmdline-tools-tmp"/* "$SDK/cmdline-tools/latest/"
fi

SDKM="$SDK/cmdline-tools/latest/bin/sdkmanager"
echo "== accepting licenses"
yes | "$SDKM" --sdk_root="$SDK" --licenses >/dev/null || true
echo "== installing platform 35 + build-tools 35"
"$SDKM" --sdk_root="$SDK" "platforms;android-35" "build-tools;35.0.0" "platform-tools"
echo "== done"
