#!/usr/bin/env bash
set -euo pipefail

APP_DIR="/home/ttolmany/android-projects/HojakPortal"
PAGES_DIR="/home/ttolmany/android-projects/HojakPortal"
GH="/home/ttolmany/.local/bin/gh"
NOTES="${1:-기능 개선 및 버그 수정}"

cd "$APP_DIR"
VER_CODE=$(grep 'versionCode =' app/build.gradle.kts | awk '{print $3}')
VER_NAME=$(grep 'versionName =' app/build.gradle.kts | sed -E 's/.*"([^"]+)".*/\1/')
APK_FILE="$APP_DIR/app/build/outputs/apk/release/Hojak-v${VER_NAME}.apk"

echo "[1/4] Building Hojak-v${VER_NAME}.apk (versionCode=${VER_CODE})..."
JAVA_HOME=/home/ttolmany/android-build/jdk ./gradlew assembleRelease

if [ ! -f "$APK_FILE" ]; then
  echo "ERROR: APK not found at $APK_FILE"
  exit 1
fi

echo "[2/4] Publishing GitHub Release v${VER_NAME}..."
if "$GH" release view "v${VER_NAME}" --repo jkeolham/hojak-portal >/dev/null 2>&1; then
  "$GH" release upload "v${VER_NAME}" "$APK_FILE" --repo jkeolham/hojak-portal --clobber
else
  "$GH" release create "v${VER_NAME}" "$APK_FILE" --repo jkeolham/hojak-portal \
    --title "호작 포털 앱 v${VER_NAME}" --notes "$NOTES"
fi

echo "[3/4] Updating version.json in $PAGES_DIR..."
python3 - <<EOF
import json
data = {
    "versionCode": int("${VER_CODE}"),
    "versionName": "${VER_NAME}",
    "apkUrl": "https://github.com/jkeolham/hojak-portal/releases/download/v${VER_NAME}/Hojak-v${VER_NAME}.apk",
    "releaseNotes": """${NOTES}"""
}
with open("${PAGES_DIR}/version.json", "w", encoding="utf-8") as f:
    json.dump(data, f, ensure_ascii=False, indent=2)
EOF

echo "[4/4] Pushing version.json to GitHub Pages..."
cd "$PAGES_DIR"
git add version.json index.html
git commit -m "release: v${VER_NAME}" || true
git push origin master

cp "$APK_FILE" "/home/ttolmany/gdrive/Hojak-v${VER_NAME}.apk"
echo "✅ Release v${VER_NAME} complete!"
