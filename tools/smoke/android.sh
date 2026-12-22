#!/usr/bin/env bash
set -euo pipefail
src=$(cd "$(dirname "$0")" && pwd)
dist=$(realpath "${1:?diretório dos resultados}")
apk=$(realpath "${2:?caminho do APK a testar}")
sdk=${ANDROID_HOME:?}
tool="$sdk/build-tools/34.0.0"
jar="$sdk/platforms/android-34/android.jar"
probe=$(mktemp -d)
export PATH="$sdk/platform-tools:$PATH"
mkdir -p "$dist" "$probe/classes" "$probe/dex"
trap 'adb emu kill || true; rm -rf "$probe"' EXIT
sdkmanager 'platform-tools' 'emulator' 'platforms;android-34' 'build-tools;34.0.0' 'system-images;android-28;default;x86'
printf 'no\n' | avdmanager create avd --name protege-smoke --package 'system-images;android-28;default;x86' --force
"$sdk/emulator/emulator" -avd protege-smoke -accel on -no-window -gpu swiftshader_indirect -no-snapshot -no-audio -no-boot-anim -no-metrics -cores 2 -memory 1050 > "$dist/emulator.log" 2>&1 &
adb start-server
timeout 180 adb wait-for-device
for i in $(seq 1 90); do
    if [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; then break; fi
    sleep 2
done
[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]
adb shell input keyevent 82
adb shell wm size 720x1440
adb shell wm density 300
adb install -r "$apk"
(
    cd "$probe"
    javac -source 8 -target 8 -bootclasspath "$jar" -d classes "$src/DnsProbe.java"
    "$tool/d8" --min-api 26 --lib "$jar" --output dex classes/org/vulcao/probe/DnsProbe.class
    "$tool/aapt" package -f -M "$src/AndroidManifest.xml" -I "$jar" -F unsigned.apk
    zip -q -j unsigned.apk dex/classes.dex
    "$tool/zipalign" -f 4 unsigned.apk aligned.apk
    "$tool/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android --out probe.apk aligned.apk
    adb install -r probe.apk
)
python3 "$src/android.py" "$dist"
