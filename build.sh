#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="/home/antigravity/LiquidGlassLauncher"
BUILD_TOOLS="/opt/android-sdk/build-tools/35.0.0"
PLATFORM_JAR="/opt/android-sdk/platforms/android-35/android.jar"
WORK_DIR="$PROJECT_DIR/build"
OUT_APK="$PROJECT_DIR/out/LiquidGlassLauncher-Universal.apk"
KEYSTORE="$PROJECT_DIR/release.keystore"

echo "=== Cleaning build directory ==="
rm -rf "$WORK_DIR"
mkdir -p "$WORK_DIR/gen" "$WORK_DIR/classes" "$WORK_DIR/dex" "$PROJECT_DIR/out"

echo "=== Step 1: Compiling resources with aapt2 ==="
"$BUILD_TOOLS/aapt2" compile --dir "$PROJECT_DIR/res" -o "$WORK_DIR/res.zip"

echo "=== Step 2: Linking resources & generating R.java ==="
"$BUILD_TOOLS/aapt2" link \
    -o "$WORK_DIR/unsigned.apk" \
    -I "$PLATFORM_JAR" \
    --manifest "$PROJECT_DIR/AndroidManifest.xml" \
    --java "$WORK_DIR/gen" \
    --auto-add-overlay \
    --min-sdk-version 24 \
    --target-sdk-version 35 \
    "$WORK_DIR/res.zip"

echo "=== Step 3: Compiling Java sources (API 24+ universal bytecode) ==="
JAVA_FILES=$(find "$PROJECT_DIR/src" "$WORK_DIR/gen" -name "*.java")
javac \
    --release 11 \
    -Xlint:deprecation \
    -classpath "$PLATFORM_JAR" \
    -d "$WORK_DIR/classes" \
    $JAVA_FILES

echo "=== Step 4: Converting classes to DEX with d8 (min-api 24, 32/64-bit universal) ==="
CLASS_FILES=$(find "$WORK_DIR/classes" -name "*.class")
"$BUILD_TOOLS/d8" \
    --release \
    --min-api 24 \
    --lib "$PLATFORM_JAR" \
    --output "$WORK_DIR/dex" \
    $CLASS_FILES

echo "=== Step 5: Packaging classes.dex into APK ==="
cp "$WORK_DIR/unsigned.apk" "$WORK_DIR/unaligned.apk"
(cd "$WORK_DIR/dex" && zip -q -j "$WORK_DIR/unaligned.apk" classes*.dex)

echo "=== Step 6: Aligning APK with zipalign ==="
"$BUILD_TOOLS/zipalign" -f -p 4 "$WORK_DIR/unaligned.apk" "$WORK_DIR/aligned.apk"

if [ ! -f "$KEYSTORE" ]; then
    echo "=== Generating release signing keystore ==="
    keytool -genkeypair -v \
        -keystore "$KEYSTORE" \
        -alias liquidglass \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000 \
        -storepass liquidglass123 \
        -keypass liquidglass123 \
        -dname "CN=Liquid Glass Launcher, OU=Mobile, O=LiquidGlass, L=India, S=IN, C=IN"
fi

echo "=== Step 7: Signing APK (v1 + v2 + v3 universal signatures) ==="
"$BUILD_TOOLS/apksigner" sign \
    --ks "$KEYSTORE" \
    --ks-key-alias liquidglass \
    --ks-pass pass:liquidglass123 \
    --key-pass pass:liquidglass123 \
    --v1-signing-enabled true \
    --v2-signing-enabled true \
    --v3-signing-enabled true \
    --out "$OUT_APK" \
    "$WORK_DIR/aligned.apk"

echo "=== Step 8: Verifying final APK ==="
"$BUILD_TOOLS/apksigner" verify --verbose "$OUT_APK"
"$BUILD_TOOLS/zipalign" -c -v 4 "$OUT_APK" | tail -n 5
"$BUILD_TOOLS/aapt2" dump badging "$OUT_APK" | head -n 25
ls -lh "$OUT_APK"
echo "=== BUILD SUCCESSFUL: $OUT_APK ==="
