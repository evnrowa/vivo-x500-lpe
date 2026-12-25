#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Android/Sdk}}"
BUILD_TOOLS="${BUILD_TOOLS_VERSION:-36.0.0}"
BT="$SDK/build-tools/$BUILD_TOOLS"
JAR="$SDK/platforms/android-34/android.jar"
OUT="${OUT:-$ROOT/lpe_tool.apk}"
KEYSTORE="${KEYSTORE:-$ROOT/signing.keystore}"
KS_ALIAS="${KS_ALIAS:-lpe}"
KS_PASS="${KS_PASS:-lpetool}"

JAVAC="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
JARTOOL="${JAVA_HOME:+$JAVA_HOME/bin/}jar"
KEYTOOL="${JAVA_HOME:+$JAVA_HOME/bin/}keytool"

for f in "$BT/aapt2" "$JAR"; do
  [ -e "$f" ] || { echo "missing: $f (set ANDROID_SDK_ROOT / BUILD_TOOLS_VERSION)" >&2; exit 1; }
done

cd "$ROOT"
rm -rf build
mkdir -p build/gen build/classes build/dex build/stage/lib/arm64-v8a
for so in libpayload.so libroothelper.so libxwrite.so; do
  if [ ! -f "native-libs/arm64-v8a/$so" ]; then
    echo "native library $so missing; building from exploit/umh sources..." >&2
    ANDROID_SDK_ROOT="$SDK" bash "$ROOT/../exploit/umh/build_native.sh"
    break
  fi
done
cp native-libs/arm64-v8a/libpayload.so native-libs/arm64-v8a/libroothelper.so native-libs/arm64-v8a/libxwrite.so build/stage/lib/arm64-v8a/
chmod 755 build/stage/lib/arm64-v8a/libpayload.so build/stage/lib/arm64-v8a/libroothelper.so build/stage/lib/arm64-v8a/libxwrite.so

"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml -A assets -o build/unsigned.apk --java build/gen --auto-add-overlay build/res.zip

CP="$JAR:libs/api.jar:libs/aidl.jar:libs/shared.jar:libs/provider.jar:libs/annotation.jar"
find java build/gen -name "*.java" > build/sources.txt
"$JAVAC" -source 1.8 -target 1.8 -encoding UTF-8 -Xlint:-options -cp "$CP" -d build/classes @build/sources.txt
(cd build/classes && "$JARTOOL" cf ../classes.jar .)

"$BT/d8" --release --min-api 26 --lib "$JAR" --output build/dex build/classes.jar \
  libs/api.jar libs/aidl.jar libs/shared.jar libs/provider.jar libs/annotation.jar
cp build/unsigned.apk build/unaligned.apk
(cd build/dex && zip -q -j ../unaligned.apk classes.dex)
(cd build/stage && zip -q -0 -r ../unaligned.apk lib)

"$BT/zipalign" -f -p 4 build/unaligned.apk build/aligned.apk

if [ ! -f "$KEYSTORE" ]; then
  "$KEYTOOL" -genkeypair -keystore "$KEYSTORE" -alias "$KS_ALIAS" -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass "$KS_PASS" -keypass "$KS_PASS" \
    -dname "CN=LPE Tool,O=Local Research,C=CN" -noprompt
fi

"$BT/apksigner" sign --ks "$KEYSTORE" --ks-key-alias "$KS_ALIAS" \
  --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" --out "$OUT" build/aligned.apk
"$BT/apksigner" verify --verbose "$OUT" | head -20
ls -la "$OUT"
