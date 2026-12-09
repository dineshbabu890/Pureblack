#!/system/bin/sh
MODDIR="${0%/*}"
OVERLAY_PKG="com.dinesh.pureblack.overlay"
STATE_FILE="/data/adb/pureblack/rro_enabled"

# Wait for Android boot completion
while [ "$(getprop sys.boot_completed)" != "1" ]; do
    sleep 2
done

# Give OverlayManagerService a moment to index product overlays
sleep 3

ENABLED="1"
if [ -f "$STATE_FILE" ]; then
    ENABLED="$(cat "$STATE_FILE" | tr -d '[:space:]')"
fi

if [ "$ENABLED" = "1" ]; then
    cmd overlay enable --user 0 "$OVERLAY_PKG" 2>/dev/null || cmd overlay enable "$OVERLAY_PKG" 2>/dev/null
    cmd overlay set-priority --user 0 "$OVERLAY_PKG" highest 2>/dev/null || true
else
    cmd overlay disable --user 0 "$OVERLAY_PKG" 2>/dev/null || cmd overlay disable "$OVERLAY_PKG" 2>/dev/null
fi
