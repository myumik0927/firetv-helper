#!/bin/bash
# helper.apk を作る（Ubuntu 24.04）
#   必要: apt install default-jdk-headless aapt dalvik-exchange zipalign apksigner curl
#   使い方: SIGNING_KEY=/path/to/signing.jks SIGNING_PASS=... ./build.sh
# 署名鍵とパスワードはリポジトリに入れない。鍵が変わると、入れてある人が上書き更新できなくなる。
set -euo pipefail
cd "$(dirname "$0")"
: "${SIGNING_KEY:?署名鍵のパスを指定してください}" "${SIGNING_PASS:?署名鍵のパスワードを指定してください}"
export SIGNING_PASS
JAR="${ANDROID_JAR:-build/android.jar}"
rm -rf build/cls build/dex build/*.apk; mkdir -p build/cls build/dex
[ -f "$JAR" ] || curl -fL -o "$JAR" https://repo1.maven.org/maven2/org/robolectric/android-all/9-robolectric-4913185-2/android-all-9-robolectric-4913185-2.jar
# targetSdk 30以降は resources.arsc を無圧縮にする必要がある（-0 arsc）
aapt package -f -0 arsc -M AndroidManifest.xml -S res -I "$JAR" -F build/u.apk
javac -encoding UTF-8 --release 8 -Xlint:-options -cp "$JAR" -d build/cls $(find src -name '*.java')
dalvik-exchange --dex --min-sdk-version=22 --output=build/dex/classes.dex build/cls
(cd build/dex && aapt add ../u.apk classes.dex >/dev/null)
zipalign -f 4 build/u.apk build/a.apk
apksigner sign --ks "$SIGNING_KEY" --ks-pass env:SIGNING_PASS --min-sdk-version 22 --out helper.apk build/a.apk
rm -f helper.apk.idsig
apksigner verify -v --min-sdk-version 22 helper.apk | head -4
