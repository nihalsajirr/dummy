#!/bin/sh
# Builds Dummy without Gradle. Needs a JDK, aapt, dx, zipalign, apksigner and android.jar
# (Ubuntu packages: aapt dalvik-exchange zipalign apksigner android-sdk-platform-23).
# Run from this folder. Keep dummy-debug.keystore: updates must be signed with the same key.
set -e
ANDROID_JAR="${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}"
DX="${DX:-dalvik-exchange}"
rm -rf build/apk && mkdir -p build/apk/classes
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$ANDROID_JAR" -d build/apk/classes $(find src -name '*.java')
"$DX" --dex --min-sdk-version=23 --output=build/apk/classes.dex build/apk/classes
aapt package -f -M AndroidManifest.xml -S res -A assets -I "$ANDROID_JAR" -F build/apk/unsigned.apk
(cd build/apk && zip -q unsigned.apk classes.dex)
zipalign -f 4 build/apk/unsigned.apk build/apk/aligned.apk
[ -f dummy-debug.keystore ] || keytool -genkeypair -keystore dummy-debug.keystore -storepass android -keypass android \
    -alias dummy -dname "CN=Dummy Debug" -keyalg RSA -keysize 2048 -validity 10000
apksigner sign --ks dummy-debug.keystore --ks-pass pass:android --key-pass pass:android --out build/Dummy_0_3.apk build/apk/aligned.apk
apksigner verify build/Dummy_0_3.apk
echo "Built build/Dummy_0_3.apk"
