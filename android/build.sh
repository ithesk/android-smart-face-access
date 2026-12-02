#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME=${JAVA_HOME:-/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home}; export PATH="$JAVA_HOME/bin:$PATH"
S=.toolchain/android-35/android.jar; B=.toolchain/android-15; N=.toolchain/android-ndk-r25c/toolchains/llvm/prebuilt/darwin-x86_64/bin; D=vendor/jniLibs/arm64-v8a; L=build/lib/arm64-v8a
mkdir -p "$L" build/{classes,test,dex} dist .signing
javac -d build/test src/lab/pad/Lab.java tests/LabTest.java; java -cp build/test lab.pad.LabTest
"$N/aarch64-linux-android26-clang++" -std=c++14 -O2 -shared -fPIC -static-libstdc++ -fopenmp -static-openmp -Ivendor/cpp/include vendor/cpp/*.cpp vendor/cpp/{live,detection}/*.cpp "$D/libncnn.a" -L"$D" -lopencv_imgproc -lopencv_core -llog -landroid -ljnigraphics -Wl,-soname,libengine.so,-z,defs -o "$L/libengine.so"
cp "$D"/libopencv_{core,imgproc}.so "$L/"; "$N/llvm-strip" --strip-unneeded "$L"/*.so
javac --release 8 -cp "$S" -d build/classes src/lab/pad/*.java src/com/mv/engine/*.java
jar cf build/classes.jar -C build/classes .; "$B/d8" --min-api 26 --lib "$S" --output build/dex build/classes.jar
"$B/aapt" package -f -M AndroidManifest.xml -I "$S" -A vendor/assets -0 bin -0 param --min-sdk-version 26 --target-sdk-version 34 --version-code 2 --version-name 0.2 -F build/raw.apk
(cd build && zip -q raw.apk lib/arm64-v8a/*.so && cd dex && zip -q ../raw.apk classes.dex)
"$B/zipalign" -f 4 build/raw.apk build/aligned.apk
if [[ ! -f .signing/lab.p12 ]]; then (umask 077; openssl rand -hex 24 > .signing/password; keytool -genkeypair -noprompt -alias lab -keyalg RSA -keysize 3072 -validity 3650 -dname CN=OfflinePadLab -keystore .signing/lab.p12 -storepass:file .signing/password); fi
"$B/apksigner" sign --ks .signing/lab.p12 --ks-pass file:.signing/password --out dist/pad-lab.apk build/aligned.apk; "$B/apksigner" verify --verbose dist/pad-lab.apk; python3 tests/apk_contract.py
