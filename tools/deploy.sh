#!/usr/bin/env bash
set -euo pipefail

# Build WeatherUnlock, install it, point LSPosed's module record at the new APK
# path (adb install -r changes the randomised /data/app directory), then apply it
# with a KernelSU soft reboot so temporary root survives.
#
# Usage:  ANDROID_SERIAL=<serial> bash tools/deploy.sh

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ADB="${ADB:-adb}"

bash "$ROOT/tools/build.sh" > "$ROOT/build_last.log" 2>&1 || {
    tail -20 "$ROOT/build_last.log"; echo "build failed" >&2; exit 1
}
echo "[deploy] built $(ls -la "$ROOT/dist/"*.apk | awk '{print $NF, $5"b"}')"

APK="$(ls -1t "$ROOT"/dist/WeatherUnlock-v*.apk | head -1)"
# adb needs a Windows path for the local file and an Android path for the remote
# one, so conversion is disabled per argument instead of globally.
"$ADB" install -r "$(cygpath -w "$APK")" | tail -1

NEW_PATH="$(MSYS_NO_PATHCONV=1 "$ADB" shell 'pm path com.weatherunlock' | head -1 | cut -d: -f2 | tr -d '\r')"
if [ -z "$NEW_PATH" ]; then
    echo "[deploy] module package not found after install" >&2; exit 1
fi
echo "[deploy] apk path: $NEW_PATH"

TMP="$ROOT/build_lspd.db"
MSYS_NO_PATHCONV=1 "$ADB" exec-out "su -c 'cat /data/adb/lspd/config/modules_config.db'" > "$TMP"
"$ROOT/../_tools/../aicore-bridge/../../Tools/sqlite/sqlite3.exe" 2>/dev/null || true
SQLITE="${SQLITE:-X:/Tools/sqlite/sqlite3.exe}"
"$SQLITE" "$TMP" "UPDATE modules SET apk_path='$NEW_PATH' WHERE module_pkg_name='com.weatherunlock';"
MSYS_NO_PATHCONV=1 "$ADB" push "$(cygpath -w "$TMP")" /data/local/tmp/mc.db | tail -1
MSYS_NO_PATHCONV=1 "$ADB" shell "su -c 'cp /data/local/tmp/mc.db /data/adb/lspd/config/modules_config.db && rm -f /data/adb/lspd/config/modules_config.db-wal /data/adb/lspd/config/modules_config.db-shm && chmod 600 /data/adb/lspd/config/modules_config.db'"
rm -f "$TMP"

echo "[deploy] soft reboot"
MSYS_NO_PATHCONV=1 "$ADB" shell "su -c '/data/adb/ksud soft-reboot'" > /dev/null 2>&1 || true

for _ in $(seq 1 60); do
    if [ "$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" = "1" ]; then break; fi
    sleep 5
done
sleep 20
echo "[deploy] back up; root: $(MSYS_NO_PATHCONV=1 "$ADB" shell 'su -c id' 2>&1 | head -1)"
