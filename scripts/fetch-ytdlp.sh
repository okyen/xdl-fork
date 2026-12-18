#!/usr/bin/env bash
# 把最新 yt-dlp nightly 拉到 assets，供 UpdateUtil.applyBundledYtDlp 首启覆盖库自带的 2024.09.27。
# 构建前必须跑（CI 已内置同名步骤）；缺失时 :app:preBuild 会直接失败，避免静默产出下不了 X 的包。
set -euo pipefail
DEST="$(dirname "$0")/../app/src/main/assets/ytdlp"
mkdir -p "$DEST"
curl -fL --retry 3 -o "$DEST/yt-dlp" \
  https://github.com/yt-dlp/yt-dlp-nightly-builds/releases/latest/download/yt-dlp
ls -l "$DEST/yt-dlp"
