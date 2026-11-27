#!/bin/bash
# Charlotte APK 构建脚本（无 Gradle，纯 aapt/javac/d8/apksigner）
set -e
cd "$(dirname "$0")"

# 按你的环境改这几行即可
SDK=${ANDROID_HOME:-$HOME/android-sdk}
JAVAC=${JAVAC:-javac}
JAVA=${JAVA:-java}
# android.jar 的位置各家装法不一样，三种都试
AJAR=""
for c in "$SDK/platforms/android-34/android.jar" "$SDK/android-34/android.jar" \
         /usr/lib/android-sdk/platforms/android-34/android.jar; do
  [ -f "$c" ] && { AJAR=$c; break; }
done
[ -n "$AJAR" ] || { echo "找不到 android.jar，请设置 ANDROID_HOME"; exit 1; }
D8JAR=$SDK/build-tools/lib/d8.jar

# aapt/zipalign/apksigner 优先用 PATH 里的（Debian 的 android-sdk 包就是这样），
# 找不到再回落到 SDK/build-tools。SDK 里的通常是 x86 二进制，
# 在 ARM 机器上跑不了 —— 所以别硬编码 SDK 路径。
pick() {
  local name=$1
  if command -v "$name" >/dev/null 2>&1; then command -v "$name"; return; fi
  for c in "$SDK"/build-tools/*/"$name" "$SDK/build-tools/$name"; do
    [ -x "$c" ] && { echo "$c"; return; }
  done
  echo "$name"
}
AAPT=$(pick aapt)
ZIPALIGN=$(pick zipalign)
APKSIGNER_JAR=${APKSIGNER_JAR:-/usr/share/java/apksigner.jar}
[ -f "$APKSIGNER_JAR" ] || APKSIGNER_JAR=$SDK/build-tools/lib/apksigner.jar
KS=${KS:-keys/app.bin}
KSPASS=${KSPASS:?请先设置签名库密码，例如 export KSPASS=你的密码}
OUT=${1:-charlotte.apk}

echo "[1/6] 准备目录"
mkdir -p build/classes build/dex
find build/classes build/dex -mindepth 1 -maxdepth 1 -exec rm -r {} +

echo "[2/6] aapt 打包资源"
"$AAPT" package -f -M AndroidManifest.xml -S res -A assets \
  -I "$AJAR" -F build/base.apk

echo "[3/6] javac 编译 java"
find src -name '*.java' > build/srcs.txt
$JAVAC -source 8 -target 8 -nowarn -encoding UTF-8 \
  -bootclasspath "$AJAR" -d build/classes @build/srcs.txt 2>&1 | grep -v '^注:' || true

echo "[4/6] d8 生成 dex"
find build/classes -name '*.class' > build/classes.txt
$JAVA -cp "$D8JAR" com.android.tools.r8.D8 \
  --min-api 24 --lib "$AJAR" --output build/dex @build/classes.txt

echo "[5/6] 合并 + 对齐"
cp build/base.apk build/merged.apk
(cd build/dex && zip -q ../merged.apk classes.dex)
"$ZIPALIGN" -f 4 build/merged.apk build/aligned.apk

echo "[6/6] 签名"
$JAVA -jar "$APKSIGNER_JAR" sign \
  --ks "$KS" --ks-pass "pass:$KSPASS" --key-pass "pass:$KSPASS" \
  --ks-key-alias appkey --out "$OUT" build/aligned.apk
$JAVA -jar "$APKSIGNER_JAR" verify --print-certs "$OUT" | head -4

ls -la "$OUT"
