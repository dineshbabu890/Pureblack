#!/system/bin/sh
MODDIR="${0%/*}"
OVERLAY_APK="$MODDIR/system/product/overlay/PureBlackOverlay.apk"

if [ -f "$OVERLAY_APK" ]; then
    chmod 0644 "$OVERLAY_APK"
    chcon u:object_r:system_file:s0 "$OVERLAY_APK" 2>/dev/null || true
fi

mkdir -p /data/adb/pureblack
chmod 0755 /data/adb/pureblack
if [ ! -f /data/adb/pureblack/rro_enabled ]; then
    echo "1" > /data/adb/pureblack/rro_enabled
fi
