#!/bin/bash
# Charlotte APK 构建脚本（无 Gradle，纯 aapt/javac/d8/apksigner）
set -e
cd "$(dirname "$0")"

# 按你的环境改这几行即可
SDK=${ANDROID_HOME:-$HOME/android-sdk}
JAVAC=${JAVAC:-javac}
JAVA=${JAVA:-java}
# android.jar 的位置各家装法不一样。优先用 android-34（CI 里装的就是它），
# 没有就回落到 35 / 36 / 更高的版本，保证本地也能跑。
AJAR=""
for c in "$SDK/platforms/android-34/android.jar" "$SDK/android-34/android.jar" \
         /usr/lib/android-sdk/platforms/android-34/android.jar; do
  [ -f "$c" ] && { AJAR=$c; break; }
done
if [ -z "$AJAR" ]; then
  # 没有 34 就按 35 / 36 / 更高的顺序找一个已安装的 platform
  for d in 35 36 37 $(ls -d "$SDK"/platforms/android-* 2>/dev/null | sed 's#.*/android-##' | sort -t- -k1,1nr | tr '\n' ' '); do
    for base in "$SDK/platforms/android-$d" "/usr/lib/android-sdk/platforms/android-$d"; do
      [ -f "$base/android.jar" ] && { AJAR="$base/android.jar"; break 2; }
    done
  done
fi
[ -n "$AJAR" ] || { echo "找不到 android.jar，请安装 Android SDK platform（android-34 或更高）并设置 ANDROID_HOME"; exit 1; }
echo "android.jar: $AJAR"

# d8.jar 在 build-tools/<version>/lib/ 下，不是 build-tools/lib/
D8JAR=""
for c in $(ls -d "$SDK"/build-tools/*/lib/d8.jar 2>/dev/null | sort -V | tac) \
         $(ls -d /usr/lib/android-sdk/build-tools/*/lib/d8.jar 2>/dev/null | sort -V | tac); do
  [ -f "$c" ] && { D8JAR=$c; break; }
done
[ -n "$D8JAR" ] || { echo "找不到 d8.jar，请安装 Android SDK build-tools 并设置 ANDROID_HOME"; exit 1; }
echo "d8.jar: $D8JAR"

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
# Debian 的 /usr/bin/aapt / aapt2 (0.2/2.19) 读不了新 android.jar 的资源表
# （"entry offsets overlap actual entry data"）；build-tools 里的 aapt2 是
# qemu 包装的新版（2.20），能正确编译 API35 资源。优先用它。
AAPT2=${AAPT2:-}
if [ -z "$AAPT2" ]; then
  for c in $(ls "$SDK"/build-tools/*/aapt2 2>/dev/null | sort -V | tac); do
    [ -f "$c" ] && { AAPT2=$c; break; }
  done
fi
[ -n "$AAPT2" ] || { echo "找不到 aapt2，请安装 Android SDK build-tools"; exit 1; }
echo "aapt2: $AAPT2"
ZIPALIGN=$(pick zipalign)
# apksigner：优先用 SDK build-tools 里的 lib/apksigner.jar，其次系统装的
APKSIGNER_JAR=${APKSIGNER_JAR:-}
if [ -z "$APKSIGNER_JAR" ]; then
  for c in $(ls -d "$SDK"/build-tools/*/lib/apksigner.jar 2>/dev/null | sort -V | tac) \
           $(ls -d /usr/lib/android-sdk/build-tools/*/lib/apksigner.jar 2>/dev/null | sort -V | tac) \
           /usr/share/java/apksigner.jar; do
    [ -f "$c" ] && { APKSIGNER_JAR=$c; break; }
  done
fi
[ -n "$APKSIGNER_JAR" ] || { echo "找不到 apksigner.jar，请安装 Android SDK build-tools"; exit 1; }
KS=${KS:-keys/app.bin}
KSPASS=${KSPASS:?请先设置签名库密码，例如 export KSPASS=你的密码}
KSALIAS=${KSALIAS:-appkey}
OUT=${1:-charlotte.apk}

echo "[1/6] 准备目录"
mkdir -p build/classes build/dex
find build/classes build/dex -mindepth 1 -maxdepth 1 -exec rm -r {} +

echo "[2/6] aapt2 编译 + 链接资源"
mkdir -p build/a2n
find build/a2n -mindepth 1 -maxdepth 1 -exec rm -r {} +
"$AAPT2" compile --dir res -o build/a2n/res.zip
"$AAPT2" link -o build/base.apk -I "$AJAR" \
  --manifest AndroidManifest.xml -A assets build/a2n/res.zip

echo "[3/6] javac 编译 java"
find src -name '*.java' > build/srcs.txt
# 不能用 `javac ... | grep -v '^注:' || true`：管道退出码取 grep 的，
# javac 真失败时 set -e 不会停（曾放过 short() 关键字冲突这种真错误）。
# 捕获退出码：失败就打印完整输出并退出；成功只过滤展示「注: ...」提示。
JLOG=$(mktemp)
if ! $JAVAC -source 8 -target 8 -nowarn -encoding UTF-8 \
     -bootclasspath "$AJAR" -d build/classes @build/srcs.txt > "$JLOG" 2>&1; then
  echo "javac 编译失败，完整输出：" >&2
  cat "$JLOG" >&2
  rm -f "$JLOG"
  exit 1
fi
grep -v '^注:' "$JLOG" || true   # 仅展示过滤，不影响上面的成功判定
rm -f "$JLOG"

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
  --ks-key-alias "$KSALIAS" --out "$OUT" build/aligned.apk
$JAVA -jar "$APKSIGNER_JAR" verify --print-certs "$OUT" | head -4

ls -la "$OUT"
