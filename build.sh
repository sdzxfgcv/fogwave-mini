#!/usr/bin/env bash
set -euo pipefail

SDK="${ANDROID_HOME:-/usr/local/lib/android/sdk}"
ANDROID_JAR="$SDK/platforms/android-35/android.jar"
BT=$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)
export PATH="$BT:$PATH"

if [ ! -f "$ANDROID_JAR" ]; then
  echo "Android platform 35 not found at $ANDROID_JAR" >&2
  exit 1
fi

rm -rf build output gen
mkdir -p build/classes build/dex output gen

echo "==> aapt2 compile/link"
aapt2 compile --dir res -o build/res.zip
aapt2 link -o build/base.apk -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml -R build/res.zip --java gen --auto-add-overlay \
  --min-sdk-version 21 --target-sdk-version 35

echo "==> javac"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$ANDROID_JAR" \
  -cp "$ANDROID_JAR" -d build/classes $(find src gen -name '*.java')

echo "==> d8"
d8 --lib "$ANDROID_JAR" --min-api 21 --output build/dex $(find build/classes -name '*.class')

echo "==> package"
(cd build/dex && zip -q ../base.apk classes.dex)
zipalign -f -p 4 build/base.apk build/aligned.apk

echo "==> sign"
keytool -genkeypair -keystore build/key.jks -storepass 123456 -keypass 123456 \
  -alias mini -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Fogwave Mini, OU=Mini, O=Mini, L=NA, ST=NA, C=CN" -noprompt >/dev/null 2>&1
apksigner sign --ks build/key.jks --ks-pass pass:123456 --key-pass pass:123456 \
  --min-sdk-version 21 --v1-signing-enabled true --v2-signing-enabled true \
  --out output/FogwaveMini-v2.apk build/aligned.apk
apksigner verify --print-certs output/FogwaveMini-v2.apk

echo "==> result"
ls -l output/
sha256sum output/*.apk
