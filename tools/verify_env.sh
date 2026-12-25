#!/system/bin/sh
# One-shot environment + module self-check for the weather wallpaper unlock.
# Run as root:  adb shell su -c 'sh /data/local/tmp/verify_env.sh'
#
# After a full reboot the temporary KernelSU root is gone, so this script only
# works once root has been re-applied; re-apply root, run `ksud soft-reboot`,
# then run this.

KSU=/data/adb/ksu/bin/ksud
[ -x "$KSU" ] || KSU=/data/adb/ksud

echo "=== 1. root ==="
id

echo "=== 2. zygisk provider (must be exactly one enabled) ==="
for d in zygisksu zygisknextsu; do
    if [ -d "/data/adb/modules/$d" ]; then
        if [ -f "/data/adb/modules/$d/disable" ]; then
            echo "  $d : disabled"
        else
            echo "  $d : ENABLED  <- only one of these may be enabled"
        fi
    fi
done

echo "=== 3. lsposed module + daemon ==="
if [ -f /data/adb/modules/zygisk_lsposed/disable ]; then
    echo "  zygisk_lsposed : DISABLED - fix this"
else
    echo "  zygisk_lsposed : enabled"
fi
echo "  lspd pid: $(pidof lspd || echo 'NOT RUNNING - zygisk is not injecting')"

echo "=== 4. framework status (needs zygote BOOTCLASSPATH) ==="
ZPID=$(pidof zygote64 | awk '{print $1}')
if [ -n "$ZPID" ]; then
    eval "export $(tr '\0' '\n' < /proc/$ZPID/environ | grep '^BOOTCLASSPATH=' | head -1)"
    /data/adb/modules/zygisk_lsposed/lspctl status 2>&1 | head -8
else
    echo "  no zygote64 yet"
fi

echo "=== 5. module registration and scope ==="
"$KSU" module list 2>/dev/null | grep -E '"id"|"enabled"|"mount"' | head -12

echo "=== 6. hook hits in dressroom (last boot) ==="
grep -ah "WeatherUnlock" /data/adb/lspd/log/verbose_*.log 2>/dev/null \
    | sed 's/.*WeatherUnlock/WeatherUnlock/' | tail -8

echo "=== 7. weather wallpaper service bound? ==="
dumpsys activity services com.samsung.android.wallpaper.live 2>/dev/null \
    | grep -cE "WeatherWallpaperService" | sed 's/^/  WeatherWallpaperService records: /'
echo "  photo_ambient flag: $(settings get system photo_ambient_wallpaper_enable)"

echo "=== verdict ==="
if pidof lspd >/dev/null 2>&1; then
    echo "  framework process present; confirm 'System server: connected' in section 4"
else
    echo "  FAIL: no lspd -> zygisk not injecting. Re-apply root, then ksud soft-reboot."
fi
