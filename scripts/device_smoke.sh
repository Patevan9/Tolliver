#!/usr/bin/env bash
# Runs on a booted emulator (see .github/workflows/device-smoke.yml).
# usage: device_smoke.sh <old.apk> <new.apk> <output dir>
# PART=update  update over the old app, memories, fold sizes
# PART=reset   Reset Memory through its real buttons
# PART=memories  save memories to a file and bring them back, through the real buttons
# PART=brain   first run: interrupted download, load the brain, show the face
# Proves: the update installs over the old app, saved memories survive it, the app
# opens without crashing, and it survives the screen changing size like a fold.
set -uo pipefail
OLD=$1; NEW=$2; OUT=$3; PKG=com.example.scoutface; FAIL=0
mkdir -p "$OUT"
ADB=$(command -v adb)
[ -s "$OLD" ] && [ -s "$NEW" ] || { echo "Missing APK: nothing was tested"; exit 2; }
PART=${PART:-update}
[ "${BASELINE:-0}" = 0 ] || NEW=$OLD
# Every device call is time-limited: a dead emulator must fail the test, not hang it.
adb()  { timeout 90 "$ADB" "$@"; }
host() { echo "HOST| $(date -u +%T) $(free -m | awk '/Mem/{print "mem_avail="$7"MB"}') $(df -m / | awk 'NR==2{print "disk_free="$4"MB"}') emulator=$(pgrep -c qemu-system)"; }
online() { [ "$(adb get-state 2>/dev/null)" = device ]; }
# Ends the test with whatever the phone logged before its emulator went away.
died() {
  say "FAIL emulator died; last things the phone logged:"
  grep -hE " (ScoutBrain|ScoutStartupTiming)" "$OUT/live.log" | tail -30 | cut -c1-200 | sed 's/^/KEY| /'
  grep -iE "camera|AudioRecord|AudioFlinger|SpeechRecog|goldfish|ranchu|EGL|FATAL" "$OUT/live.log" | tail -25 | cut -c1-200 | sed 's/^/DEV| /'
  tail -8 "$OUT/live.log" | cut -c1-200 | sed 's/^/END| /'
  # A dump here means the emulator program itself crashed.
  ls -lh /var/crash /var/lib/systemd/coredump core* 2>/dev/null | sed 's/^/DUMP| /'
  sudo dmesg 2>/dev/null | tail -5 | cut -c1-220 | sed 's/^/DUMP| /'
  host; exit 1
}
# The face is a slate-blue field with near-white eyes (colours in ScoutFaceView).
face_drawn() {
  python3 - "$1" <<'PY'
import sys
from PIL import Image
im=Image.open(sys.argv[1]).convert('RGB'); im.thumbnail((400,400)); px=list(im.getdata())
near=lambda t:sum(all(abs(a-b)<14 for a,b in zip(p,t)) for p in px)/len(px)
bg,eye=near((0x44,0x58,0x6A)),near((0xFB,0xFA,0xF8))
print(f"== INFO {sys.argv[1]} size={im.size} slate={bg:.0%} eye_white={eye:.1%}")
if bg>.3 and eye>.005: sys.exit(0)
import base64,io
im.thumbnail((200,200)); b=io.BytesIO(); im.save(b,'JPEG',quality=60)
print("IMG|"+base64.b64encode(b.getvalue()).decode())
sys.exit(1)
PY
}
# A blink or a screen change can fall on one picture, so up to four are taken.
face_shows() {
  for n in 1 2 3 4; do shot "$1_$n"; face_drawn "$OUT/$1_$n.png" && return 0; sleep 1; done; return 1
}
front(){ adb shell dumpsys activity activities | grep topResumedActivity | head -1 | tr -d '\r'; }
say()  { echo "== $*" | tee -a "$OUT/result.txt"; }
check(){ if eval "$2"; then say "PASS $1"; else say "FAIL $1"; FAIL=1; fi; }
db()   { adb shell "run-as $PKG sqlite3 databases/scout_truth.db \"$1\"" 2>&1 | tr -d '\r'; }
faces() { adb shell "run-as $PKG sqlite3 databases/scout_people.db \"$1\"" 2>&1 | tr -d '\r'; }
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
# The old app only makes its face list when it first sees a face, so make it the same way.
faces "CREATE TABLE IF NOT EXISTS people (id INTEGER PRIMARY KEY, name TEXT, face_hash TEXT UNIQUE, first_met INTEGER, last_seen INTEGER, embedding BLOB); CREATE TABLE IF NOT EXISTS person_embeddings (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, embedding BLOB NOT NULL); INSERT INTO people(name,face_hash,first_met,last_seen,embedding) VALUES('Testy','h1',1,1,x'00'); INSERT INTO person_embeddings(name,embedding) VALUES('Testy',x'00'); PRAGMA user_version=4;"
faces "SELECT name, embedding IS NULL, (SELECT count(*) FROM person_embeddings) FROM people;" | tee "$OUT/faces_before.txt"
check "old face data written" "grep -q 'Testy|0|1' '$OUT/faces_before.txt'"
check "test memories written" "grep -q teal '$OUT/db_before.txt'"

check "new version updates over it" "adb install -r -g '$NEW' | grep -q Success"
adb logcat -c
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 20; shot 1_after_update
db "SELECT entity,fact_key,value,source FROM entity_memory;" | tee "$OUT/db_after.txt"
check "taught memory survived the update" "grep -q 'test_friend|favorite_color|teal' '$OUT/db_after.txt'"
faces "SELECT name, embedding IS NULL, (SELECT count(*) FROM person_embeddings) FROM people WHERE face_hash='h1';" | tee "$OUT/faces_after.txt"
check "a person's name is kept, their old face data is gone" "grep -q 'Testy|1|0' '$OUT/faces_after.txt'"
adb logcat -d -s ScoutFace:* | grep "Face model" | cut -c1-160 | sed 's/^/KEY| /' | tee "$OUT/face_model.txt"
check "face model runs" "grep -q 'Face model ready' '$OUT/face_model.txt'"
check "old default name became Tolliver"  "grep -q 'scout|name|Tolliver' '$OUT/db_after.txt'"
check "app is running after update" alive

PID=$(adb shell pidof $PKG | tr -d '\r')
adb shell wm size 2184x1968; sleep 5; shot 2_unfolded
adb shell wm size 2520x1080; sleep 5; shot 3_folded
adb shell wm size reset; sleep 4
check "a safety copy of his memories was made" "adb shell run-as $PKG ls no_backup/memory_copy | grep -q scout_truth.db"
check "same process survives fold and unfold" "[ -n '$PID' ] && [ '$PID' = \"\$(adb shell pidof $PKG | tr -d '\r')\" ]"

# Damage the memory file. Android alone would delete it and start empty.
adb shell am force-stop $PKG
adb shell "run-as $PKG sh -c 'rm -f databases/scout_truth.db-*; dd if=/dev/urandom of=databases/scout_truth.db bs=1024 count=16'" >/dev/null 2>&1
check "memory file is really damaged" "! db 'SELECT value FROM entity_memory;' | grep -q teal"
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 15
db "SELECT entity,fact_key,value,source FROM entity_memory;" | tee "$OUT/db_restored.txt"
check "damaged memories were restored" "grep -q 'test_friend|favorite_color|teal' '$OUT/db_restored.txt'"
check "app is running after the restore" alive

fi

if [ "$PART" = brain ]; then
  check "new version installs" "adb install -g '$NEW' | grep -q Success"
  # Streamed to the host as it happens, so it survives the emulator dying.
  "$ADB" logcat -v threadtime > "$OUT/live.log" 2>/dev/null & LIVE=$!
  if [ -n "${DAMAGED:-}" ]; then
    # A brain file of the right size with damaged parts: only those may be fetched again.
    adb push "$DAMAGED" /data/local/tmp/b.gguf >/dev/null; adb shell chmod 644 /data/local/tmp/b.gguf
    adb shell "run-as $PKG sh -c 'mkdir -p files; cp /data/local/tmp/b.gguf files/qwen2.5-1.5b-instruct-q4_k_m.gguf'"
    adb shell rm /data/local/tmp/b.gguf
    onboard_start
  else
  onboard_start; sleep 25; host
  # Closed and reopened mid-download: must carry on, not reject a partial file.
  # The old version is known to fail that, so as a baseline it runs uninterrupted.
  if [ "${BASELINE:-0}" = 0 ]; then
    adb shell am force-stop $PKG; sleep 2
    adb shell am start -W -n $PKG/.MainActivity >/dev/null
  fi
  # Lose the internet part-way, as home Wi-Fi does.
  if [ "${BASELINE:-0}" = 0 ]; then
    sleep 12; adb shell cmd connectivity airplane-mode enable; sleep 25
    adb shell cmd connectivity airplane-mode disable
    say "INFO internet was cut for 25 seconds"
  fi
  fi
  for i in $(seq 1 200); do
    sleep 4; [ $((i % 8)) = 0 ] && host
    [ "$(adb get-state 2>/dev/null)" = device ] || { say "INFO emulator stopped responding"; break; }
    front | grep -qE "\.MainActivity|permissioncontroller|settings" && break
    alive || break
  done
  if ! online; then
    died
  fi
  say "INFO screen in front: $(front)"
  grep -hE " ScoutBrain" "$OUT/live.log" | tail -14 | cut -c1-200 | sed 's/^/KEY| /'
  adb logcat -d -s ScoutBrain:* LlamaEngine:* ScoutLlamaController:* ScoutLlama:* | tail -40 | cut -c1-220 | sed 's/^/BRN| /' | tee "$OUT/brain.txt"
  check "emulator still alive" online
  [ -z "${DAMAGED:-}" ] || check "damaged brain file was mended" "grep -q 'Brain mending result: MENDED' '$OUT/live.log'"
  if [ "${BASELINE:-0}" = 0 ]; then
    check "face is drawn" "face_shows 3a_face"
    adb shell wm size 2184x1968; sleep 2
    check "face is drawn unfolded" "face_shows 3b_unfolded"
    adb shell wm size reset
    grep -qE "FATAL EXCEPTION|Fatal signal" "$OUT/live.log" && { say "FAIL app crash logged"; FAIL=1; } || say "PASS no app crash logged"
  fi
  for i in 1 2 3 4 5 6; do sleep 6; online || died; done; host; shot 4_face; adb shell input keyevent KEYCODE_BACK; sleep 8; shot 5_face
  adb shell wm size 2184x1968; sleep 8; shot 6_face_unfolded; adb shell wm size reset; sleep 5; shot 7_face_folded
  online || died
  [ -n "${DAMAGED:-}" ] || [ "${BASELINE:-0}" = 1 ] || check "interrupted download was resumed" "grep -q 'Resuming unfinished download' '$OUT/live.log'"
  check "brain file accepted" "online && ! adb logcat -d -s ScoutBrain:* | grep -q 'failed SHA-256'"
  check "brain loaded" "grep -q 'Offline brain ready' '$OUT/live.log'"
  check "face screen is in front" "front | grep -q '\.MainActivity'"
fi

seen() { adb shell rm -f /sdcard/ui.xml; adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml > "$OUT/seen.xml"; grep -oE ' text="[^"]+"' "$OUT/seen.xml" | sed 's/^/TXT| /'; }
tap() {
  local xy want
  for n in 1 2 3 4 5 6; do
    # Removed first: a failed dump must not leave the previous screen to be tapped.
    adb shell rm -f /sdcard/ui.xml; adb shell uiautomator dump /sdcard/ui.xml > "$OUT/dump.txt" 2>&1
    adb shell cat /sdcard/ui.xml > "$OUT/ui.xml" 2>/dev/null
    # The emulator's own home screen sometimes freezes and covers ours. Only that one is
    # closed: a freeze in our app must still fail the test.
    want="$1"; grep -q "Pixel Launcher isn.t responding" "$OUT/ui.xml" && { say "INFO closing the emulator's own frozen home screen pop-up"; want=Wait; }
    xy=$(python3 - "$want" "$OUT/ui.xml" <<'PY'
import re,sys
for n in re.findall(r"<node [^>]*>", open(sys.argv[2]).read()):
    t=re.search(r' text="([^"]*)"',n); b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
    if t and b and t.group(1).lower()==sys.argv[1].lower():
        x1,y1,x2,y2=map(int,b.groups())
        if y2>y1: print((x1+x2)//2,(y1+y2)//2); break
PY
)
    [ -n "$xy" ] && { say "INFO tapping $want at $xy"; adb shell input tap $xy; sleep 3; [ "$want" = "$1" ] && return 0; continue; }
    # Half-way up the real screen, whatever its size (the emulator's is only 640x320).
    read -r W H < <(python3 -c "import sys; from PIL import Image; print(*Image.open(sys.argv[1]).size)" "$OUT/8_settings.png")
    adb shell input swipe $((W/2)) $((H*85/100)) $((W/2)) $((H*40/100)) 500; sleep 2
  done
  say "INFO button not found: $1; in front: $(front); $(tr '\n' ' ' < "$OUT/dump.txt" | cut -c1-150)"
  grep -oE ' text="[^"]+"' "$OUT/ui.xml" | head -30 | sed 's/^/TXT| /'
  shot lost; python3 - "$OUT/lost.png" <<'PY'
import sys,base64,io
from PIL import Image
im=Image.open(sys.argv[1]).convert('RGB'); im.thumbnail((640,640)); b=io.BytesIO(); im.save(b,'JPEG',quality=60)
print("LOST|"+base64.b64encode(b.getvalue()).decode())
PY
  return 1
}
if [ "$PART" = report ]; then
# Report a Reply, through the real buttons, without ever leaving the app. The internet is
# off, so nothing can reach the real form; sending must then fail honestly.
check "new version installs" "adb install -g '$NEW' | grep -q Success"
onboard_start; sleep 16; adb shell am force-stop $PKG
# The chat file is only made when first used, so make it the way the app does.
adb shell "run-as $PKG sqlite3 databases/scout_convo.db \"CREATE TABLE IF NOT EXISTS conversation_log (id INTEGER PRIMARY KEY, role TEXT, text TEXT, created_at INTEGER); INSERT INTO conversation_log(role,text,created_at) VALUES('scout','A test reply',1),('user','My private words',2); PRAGMA user_version=2;\""
check "practice reply was saved" "adb shell \"run-as $PKG sqlite3 databases/scout_convo.db 'SELECT text FROM conversation_log;'\" | grep -q 'A test reply'"
# Room for the whole dialog, as on a real phone; the emulator is only 640x320.
adb shell wm size 720x1280; adb shell wm density 160
adb shell cmd connectivity airplane-mode enable; adb shell svc wifi disable; adb shell svc data disable; sleep 3
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 12
adb shell su 0 am start -n $PKG/.SettingsActivity 2>&1 | tail -2; sleep 4; shot 8_settings
tap "Privacy &amp; Data" && tap "Report a Reply"; seen | tee "$OUT/list.txt"
check "his reply is listed, not the person's words" "grep -q 'A test reply' '$OUT/list.txt' && ! grep -q 'My private words' '$OUT/list.txt'"
tap "A test reply" && tap "Something else"; seen | tee "$OUT/preview.txt"; shot 9_preview
check "preview shows what will be sent" "grep -q 'A test reply' '$OUT/preview.txt' && grep -qi 'Send report' '$OUT/preview.txt'"
check "internet is off" "! adb shell ping -c1 -W3 8.8.8.8 | grep -q ' 0% packet loss'"
adb shell input keyevent KEYCODE_BACK; sleep 1; seen > "$OUT/back.txt"
grep -qi 'Send report' "$OUT/back.txt" || { tap "Report a Reply" && tap "A test reply" && tap "Something else"; }
tap "Send report"; sleep 6; seen | tee "$OUT/failed.txt"
check "a failed send says so and keeps the text" "grep -qi 'Try again' '$OUT/failed.txt' && grep -q 'A test reply' '$OUT/failed.txt'"
check "never left the app" "front | grep -q '$PKG/.SettingsActivity'"
fi

if [ "$PART" = reset ]; then
# Reset Memory, through the real buttons in Settings.
check "new version installs" "adb install -g '$NEW' | grep -q Success"
"$ADB" logcat -v threadtime > "$OUT/live.log" 2>/dev/null &
onboard_start; sleep 16
adb shell am force-stop $PKG
db "INSERT OR REPLACE INTO entity_memory(entity,fact_key,value,confidence,source,last_confirmed,created_at,updated_at) VALUES('scout','name','Buddy',1.0,'user_setting',1,1,1),('test_friend','favorite_color','teal',1.0,'spoken_teach',1,1,1);"
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 14; PID=$(adb shell pidof $PKG | tr -d '\r')
adb shell "run-as $PKG sh -c 'echo {} > files/scout_export_1.json; echo {} > files/scout_habits.json'"
check "memories, export and safety copy exist first" "db 'SELECT value FROM entity_memory;' | grep -q teal && adb shell run-as $PKG ls files no_backup/memory_copy | tr '\n' ' ' | grep -q 'scout_export_1.*scout_truth.db'"
adb shell su 0 am start -n $PKG/.SettingsActivity 2>&1 | tail -2; sleep 4; shot 8_settings
tap "My Household" && tap "Reset Memory" && tap "Continue"; REACHED=$?
check "both warnings were shown" "[ $REACHED = 0 ]"
check "nothing is erased before the last button" "db 'SELECT value FROM entity_memory;' | grep -q teal"
[ $REACHED = 0 ] && tap "Erase everything"
# Looked at right away and repeatedly: the emulator sometimes dies when an app restarts.
for n in $(seq 1 10); do
  NEWPID=$(adb shell pidof $PKG | tr -d '\r')
  db "SELECT entity,fact_key,value FROM entity_memory;" > "$OUT/db_reset.txt"
  adb shell "run-as $PKG sh -c 'ls files; echo LISTED'" > "$OUT/files_reset.txt" 2>&1
  [ -n "$NEWPID" ] && [ "$NEWPID" != "$PID" ] && grep -q 'scout|name' "$OUT/db_reset.txt" && grep -q LISTED "$OUT/files_reset.txt" && break
  sleep 2
done
cat "$OUT/db_reset.txt"; grep -h "MemoryReset" "$OUT/live.log" | cut -c1-160 | sed 's/^/RST| /'
online && say "INFO emulator is still running" || say "INFO emulator died; anything it did not answer counts as FAIL"
check "app restarted by itself" "[ -n '$NEWPID' ] && [ '$NEWPID' != '$PID' ]"
check "taught memory was erased" "grep -q 'scout|name' '$OUT/db_reset.txt' && ! grep -q teal '$OUT/db_reset.txt'"
check "the name he was given was kept" "grep -q 'scout|name|Buddy' '$OUT/db_reset.txt'"
check "export file was erased" "grep -q LISTED '$OUT/files_reset.txt' && ! grep -q scout_export '$OUT/files_reset.txt'"
fi

if [ "$PART" = memories ]; then
check "new version installs" "adb install -g '$NEW' | grep -q Success"
# Pictures of Setup and Settings at a phone's real proportions, printed in the log to be looked at.
picture() { shot "look_$1"; python3 - "$OUT/look_$1.png" "$1" <<'PY'
import sys,base64,io
from PIL import Image
im=Image.open(sys.argv[1]).convert('RGB'); im.thumbnail((900,900)); b=io.BytesIO(); im.save(b,'JPEG',quality=60)
print("LOOK|"+sys.argv[2]+"|"+base64.b64encode(b.getvalue()).decode())
PY
}
adb shell wm size 720x1600; adb shell wm density 320; sleep 2
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 6; picture setup; seen | tee "$OUT/setup.txt"
check "setup button is in normal letters" "grep -q 'text=\"Next\"' '$OUT/setup.txt'"
adb shell su 0 am start -n $PKG/.SettingsActivity 2>&1 | tail -1; sleep 4; picture settings; cp "$OUT/look_settings.png" "$OUT/8_settings.png"
tap "My Household"; sleep 1; picture household
adb shell am force-stop $PKG
"$ADB" logcat -v threadtime > "$OUT/live.log" 2>/dev/null &
onboard_start; sleep 16
adb shell am force-stop $PKG
teach() { db "INSERT OR REPLACE INTO entity_memory(entity,fact_key,value,confidence,source,last_confirmed,created_at,updated_at) VALUES('test_friend','favorite_color','$1',1.0,'spoken_teach',1,1,1);"; }
colour() { db "SELECT value FROM entity_memory WHERE entity='test_friend';"; }
saved() { adb shell 'ls /sdcard/Download /sdcard/Documents 2>/dev/null' | grep -i tolliver | head -1 | tr -d '\r'; }
open_page() { adb shell su 0 am start -n $PKG/.MemoryFileActivity 2>&1 | tail -1; sleep 4; }
# No Back here: when no keyboard is showing, Back closes the question itself. The larger
# screen leaves room for the buttons above a keyboard.
keys_away() { sleep 2; }
adb shell wm size 720x1280; adb shell wm density 160
adb shell settings put secure show_ime_with_hard_keyboard 0
NAME="Memories $(adb shell date +%F | tr -d '\r').tolliver"
teach teal
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 8
open_page; shot m1_page; cp "$OUT/m1_page.png" "$OUT/8_settings.png" # tap() reads the screen size from this
 seen | tee "$OUT/m1.txt"
tap "Save his memories"; sleep 2; shot m2_password
tap "Choose a password"; adb shell input text blueriver7; keys_away; shot m3_typed
tap "Next"; sleep 2; seen > "$OUT/m3.txt"; check "he shows the password to write down" "grep -q blueriver7 '$OUT/m3.txt'"
tap "I wrote it down"; sleep 6; shot m4_place; seen > "$OUT/m4.txt"
tap "SAVE"; sleep 6; shot m5_saved; seen | tee "$OUT/m5.txt"
check "he says the file was saved" "grep -qi 'are saved' '$OUT/m5.txt'"
check "the file is there" "[ -n \"$(saved)\" ]"
tap "OK"
teach red; check "the memory was changed afterwards" "colour | grep -q red"
PID=$(adb shell pidof $PKG | tr -d '\r')
tap "Bring memories back"; sleep 5; shot m6_pick; seen > "$OUT/m6.txt"
tap "$NAME"; sleep 3
tap "Password"; adb shell input text wrongpass1; keys_away; tap "Open"; sleep 6
seen | tee "$OUT/m7.txt"; check "a wrong password changes nothing" "grep -qi 'did not open' '$OUT/m7.txt' && colour | grep -q red"
tap "OK"; tap "Bring memories back"; sleep 5; tap "$NAME"; sleep 3
tap "Password"; adb shell input text blueriver7; keys_away; tap "Open"; sleep 7
shot m8_confirm; seen | tee "$OUT/m8.txt"
check "he asks before changing anything" "grep -qi 'replace what he remembers' '$OUT/m8.txt' && colour | grep -q red"
tap "Bring them back"
for n in $(seq 1 10); do sleep 2; NEWPID=$(adb shell pidof $PKG | tr -d '\r'); [ -n "$NEWPID" ] && [ "$NEWPID" != "$PID" ] && colour | grep -q teal && break; done
grep -h "MemoryTransfer" "$OUT/live.log" | cut -c1-160 | sed 's/^/MEM| /'
online && say "INFO emulator is still running" || say "INFO emulator died; anything it did not answer counts as FAIL"
check "app restarted by itself" "[ -n '$NEWPID' ] && [ '$NEWPID' != '$PID' ]"
check "the saved memory is back" "colour | grep -q teal"
check "nothing is left waiting" "! adb shell run-as $PKG ls no_backup cache | grep -qE 'memory_restore|memory_saving|memories_to_save'"
fi

adb logcat -d -b crash > "$OUT/crash.txt"; head -90 "$OUT/crash.txt" | sed 's/^/NEW| /'
adb logcat -d | grep -E "ActivityTaskManager: (START|Displayed)|ActivityManager: (Process|Killing)" | grep scoutface | head -20 | sed 's/^/ACT| /'
 adb logcat -d | grep -iE "scout|tolliver|AndroidRuntime" | tail -400 > "$OUT/app_log.txt"
check "no crashes" "online && [ \$(crashes) = 0 ]"
host
exit $FAIL
