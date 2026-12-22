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
export ANDROID_AVD_HOME="$probe/avd"
mkdir -p "$dist" "$probe/classes" "$probe/dex" "$ANDROID_AVD_HOME"
emulator_pid=''
trap 'if [ -n "$emulator_pid" ]; then kill "$emulator_pid" 2>/tmp/protege-emu-cleanup.log || true; fi; rm -rf "$probe"' EXIT
shopt -s nullglob
managers=("$sdk"/cmdline-tools/*/bin/sdkmanager)
if [ -x "$sdk/cmdline-tools/latest/bin/sdkmanager" ]; then
    command_tools="$sdk/cmdline-tools/latest/bin"
elif [ "${#managers[@]}" -gt 0 ]; then
    command_tools=$(dirname "${managers[-1]}")
else
    curl -fsSL https://dl.google.com/android/repository/commandlinetools-linux-11479570_latest.zip -o "$probe/commandline.zip"
    (cd "$probe"; echo '2e1a11866ce7146dee1456152ff64d6c8158b2c0  commandline.zip' | sha1sum -c; unzip -q commandline.zip)
    command_tools="$probe/cmdline-tools/bin"
fi
"$command_tools/sdkmanager" --sdk_root="$sdk" 'platform-tools' 'emulator' 'platforms;android-34' 'build-tools;34.0.0' 'system-images;android-28;google_apis;x86_64' < /dev/null
"$command_tools/avdmanager" create avd --name protege-smoke --package 'system-images;android-28;google_apis;x86_64' --device pixel_2 --path "$ANDROID_AVD_HOME/protege-smoke.avd" --force
ls -l "$ANDROID_AVD_HOME"
test -s "$ANDROID_AVD_HOME/protege-smoke.ini"
"$sdk/emulator/emulator" -list-avds | grep -Fx protege-smoke
adb start-server
"$sdk/emulator/emulator" -avd protege-smoke -accel on -no-window -gpu swiftshader_indirect -no-snapshot -no-audio -no-boot-anim -no-metrics -cores 2 -memory 1050 > "$dist/emulator.log" 2>&1 &
emulator_pid=$!
booted=0
for i in $(seq 1 100); do
    if ! kill -0 "$emulator_pid"; then tail -25 "$dist/emulator.log"; exit 1; fi
    if adb devices | grep -qE '^emulator-[0-9]+[[:space:]]+device$' && [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; then booted=1; break; fi
    sleep 2
done
if [ "$booted" != 1 ]; then tail -25 "$dist/emulator.log"; exit 1; fi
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
    # Certificado descartável para o app de teste, sem relação com a assinatura do Protege+.
    keytool -genkeypair -keystore probe.p12 -storetype PKCS12 -storepass android -keypass android \
        -alias probe -keyalg RSA -keysize 2048 -validity 2 -dname 'CN=DNS Smoke Test' -noprompt
    "$tool/apksigner" sign --ks probe.p12 --ks-pass pass:android --out probe.apk aligned.apk
    adb install -r probe.apk
)
if ! python3 "$src/android.py" "$dist"; then
    adb exec-out screencap -p > "$dist/falha.png" || true
    adb logcat -d -s AndroidRuntime > "$dist/android-crash.log" || true
    exit 1
fi
