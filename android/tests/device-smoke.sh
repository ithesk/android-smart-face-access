#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME=${JAVA_HOME:-/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home};export PATH="$JAVA_HOME/bin:$PATH"
B=.toolchain/android-15; S=.toolchain/android-35/android.jar; D=build/device; mkdir -p "$D"/{classes,dex}
javac --release 8 -cp "$S:build/classes" -d "$D/classes" tests/device/Smoke.java; jar cf "$D/t.jar" -C "$D/classes" .; "$B/d8" --min-api 26 --lib "$S" --classpath build/classes.jar --output "$D/dex" "$D/t.jar"
"$B/aapt" package -f -M tests/device/AndroidManifest.xml -I "$S" -F "$D/raw.apk"; (cd "$D/dex" && zip -q ../raw.apk classes.dex); "$B/zipalign" -f 4 "$D/raw.apk" "$D/aligned.apk"; "$B/apksigner" sign --ks .signing/lab.p12 --ks-pass file:.signing/password --out "$D/test.apk" "$D/aligned.apk"
adb -d install --no-incremental -r "$D/test.apk"; trap 'adb -d uninstall lab.pad.test >/dev/null' EXIT
out=$(adb -d shell am instrument -w lab.pad.test/.Smoke); printf '%s\n' "$out"; [[ $out == *'PASS synthetic NV21'* && $out == *'INSTRUMENTATION_CODE: -1'* ]]
