#!/usr/bin/env bash
# Build the ARM64 APK with an installed Android SDK and NDK, no Gradle required.
set -eu
cd "$(dirname "$0")/.."
: "${ANDROID_BUILD_TOOLS:?Set ANDROID_BUILD_TOOLS to the SDK build-tools directory}"
: "${ANDROID_PLATFORM_JAR:?Set ANDROID_PLATFORM_JAR to the Android platform jar}"
: "${ANDROID_NDK:?Set ANDROID_NDK to the NDK root}"
out="$PWD/android/build"
mkdir -p "$out/lib/arm64-v8a" "$out/classes" "$out/dex"
compiler="$ANDROID_NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android26-clang"
mapfile -t sources < <(find src -name '*.c' ! -name platform_gasm.c)
"$compiler" -O2 -std=gnu11 -DOG_ANDROID -fPIC -shared -Isrc -Iandroid "${sources[@]}" android/backend.c -o "$out/lib/arm64-v8a/libopengta.so" -llog -landroid -laaudio -lm -Wl,-z,max-page-size=16384
javac --release 8 -classpath "$ANDROID_PLATFORM_JAR" -d "$out/classes" android/MainActivity.java android/LauncherActivity.java android/ControllerMap.java android/InstallerImport.java android/TouchLayout.java android/PortFiles.java
mapfile -t classes < <(find "$out/classes" -name '*.class')
"$ANDROID_BUILD_TOOLS/d8" --lib "$ANDROID_PLATFORM_JAR" --min-api 26 --output "$out/dex" "${classes[@]}"
"$ANDROID_BUILD_TOOLS/aapt2" compile --dir android/res -o "$out/resources.zip"
"$ANDROID_BUILD_TOOLS/aapt2" link -I "$ANDROID_PLATFORM_JAR" --manifest android/AndroidManifest.xml -A android/assets -o "$out/base.apk" "$out/resources.zip"
cp "$out/dex/classes.dex" "$out/classes.dex"
(cd "$out" && zip -q base.apk classes.dex lib/arm64-v8a/libopengta.so)
"$ANDROID_BUILD_TOOLS/zipalign" -f 4 "$out/base.apk" "$out/aligned.apk"
if [ ! -f "$out/debug.keystore" ]; then
    keytool -genkeypair -keystore "$out/debug.keystore" -storepass android -keypass android -alias androiddebugkey -dname 'CN=Android Debug' -keyalg RSA -keysize 2048 -validity 10000
fi
"$ANDROID_BUILD_TOOLS/apksigner" sign --ks "$out/debug.keystore" --ks-pass pass:android --key-pass pass:android --out "$out/GTA-Classic-Android-0.7.1.apk" "$out/aligned.apk"
"$ANDROID_BUILD_TOOLS/apksigner" verify "$out/GTA-Classic-Android-0.7.1.apk"
