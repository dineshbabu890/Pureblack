#!/usr/bin/env sh
# Pure shell packager for PureBlack KernelSU module zip (POSIX sh + zip only).
set -eu

ROOT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
VERSION="${1:-0.1.0}"
OUT_DIR="$ROOT_DIR/dist"
STAGE_DIR="$OUT_DIR/ksu-stage"
OVERLAY_APK="$ROOT_DIR/overlay/build/outputs/apk/release/overlay-release.apk"

if [ ! -f "$OVERLAY_APK" ]; then
    OVERLAY_APK="$ROOT_DIR/overlay/build/outputs/apk/debug/overlay-debug.apk"
fi

if [ ! -f "$OVERLAY_APK" ]; then
    echo "ERROR: Built overlay APK not found. Run ':overlay:assembleRelease' first." >&2
    exit 1
fi

rm -rf "$STAGE_DIR"
mkdir -p "$STAGE_DIR" "$OUT_DIR"

cp -R "$ROOT_DIR/ksu-module/." "$STAGE_DIR/"
mkdir -p "$STAGE_DIR/system/product/overlay"
rm -f "$STAGE_DIR/system/product/overlay/.gitkeep"
cp "$OVERLAY_APK" "$STAGE_DIR/system/product/overlay/PureBlackOverlay.apk"

chmod 0755 "$STAGE_DIR/post-fs-data.sh" "$STAGE_DIR/service.sh"
chmod 0644 "$STAGE_DIR/module.prop" "$STAGE_DIR/sepolicy.rule" "$STAGE_DIR/system/product/overlay/PureBlackOverlay.apk"

ZIP_OUT="$OUT_DIR/PureBlack-KSU-v${VERSION}.zip"
rm -f "$ZIP_OUT"

(
    cd "$STAGE_DIR"
    zip -r9 "$ZIP_OUT" .
)

echo "Packaged KernelSU module: $ZIP_OUT"
