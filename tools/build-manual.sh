#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"
export JAVA_HOME="${JAVA_HOME:-$HOME/.toolchains/jdk-17}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/.toolchains/android-sdk}"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$ANDROID_HOME/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_HOME/platforms/android-34/android.jar"
KOTLINC_HOME="${KOTLINC_HOME:-$HOME/.toolchains/kotlinc}"
WORK="$ROOT/build-manual"
rm -rf "$WORK"; mkdir -p "$WORK/gen" "$WORK/classes" "$WORK/dex" dist

echo "== Uji logika =="
"$KOTLINC_HOME/bin/kotlinc" -J-Xmx512m \
  app/src/main/java/id/sapabapak/app/Logic.kt \
  app/src/main/java/id/sapabapak/app/logic/*.kt \
  app/src/test/java/id/sapabapak/app/LogicTest.kt \
  -d "$WORK/test-classes"
java -cp "$WORK/test-classes:$KOTLINC_HOME/lib/kotlin-stdlib.jar" id.sapabapak.app.LogicTestKt

echo "== Sumber daya =="
sed 's|<manifest |<manifest package="id.sapabapak.app" |' \
  app/src/main/AndroidManifest.xml > "$WORK/AndroidManifest.xml"
"$BT/aapt2" compile --dir app/src/main/res -o "$WORK/compiled-res.zip"
"$BT/aapt2" link -o "$WORK/unsigned.apk" \
  --manifest "$WORK/AndroidManifest.xml" \
  -I "$ANDROID_JAR" \
  --java "$WORK/gen" \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 28 --version-name 0.8.7 \
  "$WORK/compiled-res.zip"

echo "== Kotlin =="
"$KOTLINC_HOME/bin/kotlinc" -J-Xmx768m \
  $(find app/src/main/java -name '*.kt' | sort) \
  "$WORK/gen/id/sapabapak/app/R.java" \
  -cp "$ANDROID_JAR" -d "$WORK/classes"

echo "== Dex =="
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$WORK/dex" \
  $(find "$WORK/classes" -name '*.class') "$KOTLINC_HOME/lib/kotlin-stdlib.jar"

cp "$WORK/unsigned.apk" "$WORK/with-dex.apk"
(cd "$WORK/dex" && zip -q "$WORK/with-dex.apk" classes.dex)
"$BT/zipalign" -f 4 "$WORK/with-dex.apk" "$WORK/aligned.apk"

echo "== Tanda tangan release =="
KS="$HOME/.toolchains/sapabapak-release.keystore"
CRED="$HOME/.toolchains/sapabapak-release-credentials.txt"
# shellcheck disable=SC1090
source "$CRED"
"$BT/apksigner" sign --ks "$KS" --ks-key-alias sapabapak \
  --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --out dist/NestHome-v0.8.7-release.apk "$WORK/aligned.apk"
"$BT/apksigner" verify --print-certs dist/NestHome-v0.8.7-release.apk | sed -n "1,3p"
"$BT/aapt2" dump badging dist/NestHome-v0.8.7-release.apk | sed -n "1,5p"
ls -l dist/NestHome-v0.8.7-release.apk
sha256sum dist/NestHome-v0.8.7-release.apk
