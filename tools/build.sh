#!/usr/bin/env bash
set -euo pipefail

# Build a minimal LSPosed module APK using the portable JDK + Android
# build-tools downloaded under _tools/android.
#
# Usage:  bash tools/build.sh
#
# The module compiles against local compile-only API stubs. The stubs are NOT
# packaged into the APK; LSPosed provides the real Xposed API at runtime.

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
WATHER_ROOT="$(cd "$ROOT/.." && pwd)"

JAVA_HOME="${JAVA_HOME:-$WATHER_ROOT/_tools/jdk/jdk-21.0.12.1+1}"

if [ -n "${ANDROID_HOME:-}" ] && [ -d "$ANDROID_HOME" ]; then
    BT="${BT:-$(find "$ANDROID_HOME/build-tools" -maxdepth 1 -mindepth 1 -type d | sort -V | tail -n 1)}"
    ANDROID_JAR="${ANDROID_JAR:-$ANDROID_HOME/platforms/android-35/android.jar}"
else
    BT="${BT:-$WATHER_ROOT/_tools/android/build-tools/android-15}"
    ANDROID_JAR="${ANDROID_JAR:-$WATHER_ROOT/_tools/android/platform/android-35/android.jar}"
fi

JAVAC="$JAVA_HOME/bin/javac.exe"
JAR="$JAVA_HOME/bin/jar.exe"
KEYTOOL="$JAVA_HOME/bin/keytool.exe"
AAPT2="$BT/aapt2.exe"
D8="$BT/d8.bat"
ZIPALIGN="$BT/zipalign.exe"
APKSIGNER="$BT/apksigner.bat"

# Windows javac/d8 need Windows paths for -cp/--lib; MSYS /x/... paths fail.
ANDROID_JAR_W="$(cygpath -w "$ANDROID_JAR")"

for f in "$JAVAC" "$JAR" "$KEYTOOL" "$AAPT2" "$D8" "$ZIPALIGN" "$APKSIGNER" "$ANDROID_JAR"; do
    if [ ! -e "$f" ]; then
        echo "Missing build tool: $f" >&2
        exit 1
    fi
done

export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"

cd "$ROOT"
rm -rf build dist
mkdir -p build/stubs build/classes build/dex dist tools

echo "[1/9] Compiling compile-only API stubs"
find stubs -name '*.java' > build/stubs-sources.txt
"$JAVAC" -encoding UTF-8 -source 11 -target 11 \
    -d build/stubs @build/stubs-sources.txt

cd build/stubs
"$JAR" cf ../api-stubs.jar .
cd "$ROOT"

echo "[2/9] Compiling module sources"
find app/src/main/java -name '*.java' > build/module-sources.txt
STUBS_DIR_W="$(cygpath -w "$ROOT/build/stubs")"
"$JAVAC" -encoding UTF-8 -source 11 -target 11 \
    -cp "$ANDROID_JAR_W;$STUBS_DIR_W" \
    -d build/classes @build/module-sources.txt

echo "[3/9] Dexing module classes (stubs excluded)"
find build/classes -name '*.class' > build/classes.txt
API_STUBS_JAR_W="$(cygpath -w "$ROOT/build/api-stubs.jar")"
"$D8" --release --min-api 26 \
    --lib "$ANDROID_JAR_W" \
    --lib "$API_STUBS_JAR_W" \
    --output build/dex \
    @build/classes.txt

echo "[4/9] Compiling resources"
"$AAPT2" compile --dir app/src/main/res -o build/res.zip

echo "[5/9] Linking APK resources and assets"
"$AAPT2" link \
    -o build/unsigned.apk \
    -I "$ANDROID_JAR_W" \
    --manifest app/src/main/AndroidManifest.xml \
    -A app/src/main/assets \
    --min-sdk-version 26 \
    --target-sdk-version 35 \
    build/res.zip

echo "[6/9] Adding classes.dex"
( cd build/dex && "$JAR" uf ../unsigned.apk classes.dex )

echo "[7/9] Aligning"
"$ZIPALIGN" -f 4 build/unsigned.apk build/aligned.apk

echo "[8/9] Signing (using local Android debug keystore)"
DEBUG_KS="${DEBUG_KS:-$HOME/.android/debug.keystore}"
mkdir -p "$(dirname "$DEBUG_KS")"
if [ ! -f "$DEBUG_KS" ]; then
    "$KEYTOOL" -genkeypair -v \
        -keystore "$DEBUG_KS" \
        -storetype PKCS12 \
        -storepass android \
        -keypass android \
        -alias androiddebugkey \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=Android Debug, O=Android, C=US"
fi

"$APKSIGNER" sign \
    --ks "$DEBUG_KS" \
    --ks-pass pass:android \
    --key-pass pass:android \
    --ks-key-alias androiddebugkey \
    --out build/WeatherUnlock-S25U-v2.2.apk \
    build/aligned.apk

echo "[9/9] Verifying"
"$APKSIGNER" verify --print-certs build/WeatherUnlock-S25U-v2.2.apk
"$AAPT2" dump badging build/WeatherUnlock-S25U-v2.2.apk | head -12
cp build/WeatherUnlock-S25U-v2.2.apk dist/WeatherUnlock-S25U-v2.2.apk

echo
echo "Built: $ROOT/dist/WeatherUnlock-S25U-v2.2.apk"
ls -lh "$ROOT/dist/WeatherUnlock-v1.3.apk"
