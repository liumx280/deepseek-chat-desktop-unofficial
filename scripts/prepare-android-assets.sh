#!/usr/bin/env bash
# 把前端产物 + 覆盖层塞进 Android assets，并注入 theme/mobile CSS 与 about.js
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
WEB="$ROOT/android/app/src/main/assets/web"

rm -rf "$WEB"
mkdir -p "$WEB"
cp -r "$ROOT/repo/dist/." "$WEB/"
cp "$ROOT/desktop/web-overlay/theme.css" "$ROOT/desktop/web-overlay/logo.svg" "$WEB/"
cp "$ROOT/android/mobile.css" "$ROOT/android/mobile-camera.js" "$ROOT/desktop/web-overlay/about.js" "$WEB/"
cp "$ROOT/android/diagnose.js" "$WEB/"

sed -i 's#<meta charset="utf-8">#<meta charset="utf-8"><script src="diagnose.js"></script>#' "$WEB/index.html"

sed -i 's#</head>#<link rel="stylesheet" href="theme.css?v=103"><link rel="stylesheet" href="mobile.css?v=103"></head>#' "$WEB/index.html"
sed -i 's#</body>#<script src="mobile-camera.js?v=103"></script><script src="about.js?v=103"></script></body>#' "$WEB/index.html"

echo "android assets ready: $(find "$WEB" -type f | wc -l) files"
