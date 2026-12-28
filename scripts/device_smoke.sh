#!/usr/bin/env bash
# Runs on a booted emulator (see .github/workflows/device-smoke.yml).
# usage: device_smoke.sh <old.apk> <new.apk> <output dir>
# PART=update  update over the old app, memories, fold sizes
# PART=brain   first run: interrupted download, load the brain, show the face
# Proves: the update installs over the old app, saved memories survive it, the app
# opens without crashing, and it survives the screen changing size like a fold.
set -uo pipefail
OLD=$1; NEW=$2; OUT=$3; PKG=com.example.scoutface; FAIL=0
mkdir -p "$OUT"
ADB=$(command -v adb)
[ -s "$OLD" ] && [ -s "$NEW" ] || { echo "Missing APK: nothing was tested"; exit 2; }
PART=${PART:-update}
# Every device call is time-limited: a dead emulator must fail the test, not hang it.
adb()  { timeout 90 "$ADB" "$@"; }
host() { echo "HOST| $(date -u +%T) $(free -m | awk '/Mem/{print "mem_avail="$7"MB"}') $(df -m / | awk 'NR==2{print "disk_free="$4"MB"}') emulator=$(pgrep -c qemu-system)"; }
online() { [ "$(adb get-state 2>/dev/null)" = device ]; }
front(){ adb shell dumpsys activity activities | grep topResumedActivity | head -1 | tr -d '\r'; }
say()  { echo "== $*" | tee -a "$OUT/result.txt"; }
check(){ if eval "$2"; then say "PASS $1"; else say "FAIL $1"; FAIL=1; fi; }
db()   { adb shell "run-as $PKG sqlite3 databases/scout_truth.db \"$1\"" 2>&1 | tr -d '\r'; }
shot() { adb exec-out screencap -p > "$OUT/$1.png"; }
crashes() { adb logcat -d -b crash | grep -c "$PKG"; }
# A restarted, empty process does not count: one of our screens (or a permission
# prompt we raised) must be in front.
alive()   { [ -n "$(adb shell pidof $PKG)" ] && adb shell dumpsys activity activities | grep topResumedActivity | grep -qE "$PKG|permissioncontroller"; }
onboarded() { adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs; cat > shared_prefs/scout_prefs.xml'" <<X
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map><boolean name="$1" value="true" /></map>
X
}
KEY=$(grep -oP 'PREF_ONBOARDING_DONE\s*=\s*"\K[^"]+' app/src/main/java/com/example/scoutface/OnboardingActivity.kt)

onboard_start() { onboarded "$KEY"; adb shell am start -W -n $PKG/.MainActivity >/dev/null; }

adb logcat -G 16M; adb logcat -c; adb shell settings put system accelerometer_rotation 1
say "Device: $(adb shell getprop ro.build.version.release) $(adb shell getprop ro.product.cpu.abilist)"
host
if [ "$PART" = update ]; then
check "previous version installs" "adb install -g '$OLD' | grep -q Success"
onboarded "$KEY"
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 20
# Baseline, not a pass/fail: tells an emulator limitation from a new fault.
alive && say "INFO previous version is running" || say "INFO previous version is NOT running"
say "INFO previous version crashes: $(crashes)"
adb logcat -d -b crash | tail -45 | sed 's/^/OLD| /' | tee "$OUT/crash_old.txt"
adb shell am force-stop $PKG
# A name the old app wrote itself, plus a taught memory that must survive.
db "INSERT OR REPLACE INTO entity_memory(entity,fact_key,value,confidence,source,last_confirmed,created_at,updated_at) VALUES('scout','name','Scout',1.0,'system_default',1,1,1),('test_friend','favorite_color','teal',1.0,'spoken_teach',1,1,1);"
db "SELECT entity,fact_key,value,source FROM entity_memory;" | tee "$OUT/db_before.txt"
check "test memories written" "grep -q teal '$OUT/db_before.txt'"

check "new version updates over it" "adb install -r -g '$NEW' | grep -q Success"
adb logcat -c
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 20; shot 1_after_update
db "SELECT entity,fact_key,value,source FROM entity_memory;" | tee "$OUT/db_after.txt"
check "taught memory survived the update" "grep -q 'test_friend|favorite_color|teal' '$OUT/db_after.txt'"
check "old default name became Tolliver"  "grep -q 'scout|name|Tolliver' '$OUT/db_after.txt'"
check "app is running after update" alive

PID=$(adb shell pidof $PKG | tr -d '\r')
adb shell wm size 2184x1968; sleep 5; shot 2_unfolded
adb shell wm size 2520x1080; sleep 5; shot 3_folded
adb shell wm size reset; sleep 4
check "same process survives fold and unfold" "[ -n '$PID' ] && [ '$PID' = \"\$(adb shell pidof $PKG | tr -d '\r')\" ]"

fi

if [ "$PART" = brain ]; then
  check "new version installs" "adb install -g '$NEW' | grep -q Success"
  # Streamed to the host as it happens, so it survives the emulator dying.
  "$ADB" logcat -v threadtime > "$OUT/live.log" 2>/dev/null & LIVE=$!
  onboard_start; sleep 25; host
  # Closed and reopened mid-download: must carry on, not reject a partial file.
  adb shell am force-stop $PKG; sleep 2
  adb shell am start -W -n $PKG/.MainActivity >/dev/null
  for i in $(seq 1 50); do
    sleep 10; [ $((i % 3)) = 0 ] && host
    [ "$(adb get-state 2>/dev/null)" = device ] || { say "INFO emulator stopped responding"; break; }
    front | grep -qE "\.MainActivity|permissioncontroller|settings" && break
    alive || break
  done
  if ! online; then
    grep -hE " ScoutBrain" "$OUT/live.log" | cut -c1-200 | sed 's/^/KEY| /'
    say "FAIL emulator died; last things the phone logged:"
    grep -E " (ScoutBrain|LlamaEngine|ScoutLlama|ScoutLlamaController|ScoutStartup|CameraX|AndroidRuntime)" "$OUT/live.log" | tail -35 | cut -c1-210 | sed 's/^/BRN| /'
    tail -20 "$OUT/live.log" | cut -c1-210 | sed 's/^/END| /'
    host; exit 1
  fi
  say "INFO screen in front: $(front)"
  adb logcat -d -s ScoutBrain:* LlamaEngine:* ScoutLlamaController:* ScoutLlama:* | tail -40 | cut -c1-220 | sed 's/^/BRN| /' | tee "$OUT/brain.txt"
  check "emulator still alive" online
  for i in 1 2 3 4; do sleep 10; online || break; done; host; shot 4_face; adb shell input keyevent KEYCODE_BACK; sleep 8; shot 5_face
  adb shell wm size 2184x1968; sleep 8; shot 6_face_unfolded; adb shell wm size reset; sleep 5; shot 7_face_folded
  check "interrupted download was resumed" "grep -q 'Resuming unfinished download' '$OUT/live.log'"
  check "brain file accepted" "online && ! adb logcat -d -s ScoutBrain:* | grep -q 'failed SHA-256'"
  check "brain loaded" "grep -q 'Offline brain ready' '$OUT/live.log'"
  check "face screen is in front" "front | grep -q '\.MainActivity'"
fi

adb logcat -d -b crash > "$OUT/crash.txt"; head -90 "$OUT/crash.txt" | sed 's/^/NEW| /'
adb logcat -d | grep -E "ActivityTaskManager: (START|Displayed)|ActivityManager: (Process|Killing)" | grep scoutface | head -20 | sed 's/^/ACT| /'
 adb logcat -d | grep -iE "scout|tolliver|AndroidRuntime" | tail -400 > "$OUT/app_log.txt"
check "no crashes" "online && [ \$(crashes) = 0 ]"
host
exit $FAIL
