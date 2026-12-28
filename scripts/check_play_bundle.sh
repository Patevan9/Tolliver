#!/bin/bash
# Checks a signed Google Play bundle before anyone uploads it.
# usage: check_play_bundle.sh <bundle.aab> <bundletool.jar> <expected upload cert SHA-256, no colons>
set -u
AAB=$1; TOOL=$2; CERT=$(echo "$3" | tr -d ':' | tr a-f A-F); BAD=0
ok() { echo "PASS $1"; }; no() { echo "FAIL $1"; BAD=1; }
M=$(java -jar "$TOOL" dump manifest --bundle="$AAB" 2>/dev/null)
echo "$M" | grep -oE 'package="[^"]*"|android:version(Code|Name)="[^"]*"' | sort -u
echo "$M" | grep -q 'package="com.lippyrobotics.tolliver"' && ok "package ID" || no "package ID"
echo "$M" | grep -q 'android:targetSdkVersion="36"' && ok "targets Android 16" || no "targets Android 16"
echo "$M" | grep -q 'android:debuggable="true"' && no "not debuggable" || ok "not debuggable"
echo "$M" | grep -qE 'BenchmarkActivity|ChatDiagnosticActivity' && no "developer screens absent" || ok "developer screens absent"
P=$(echo "$M" | grep -oE 'uses-permission[^>]*android:name="[^"]*"' | grep -oE '[A-Z_]+"$' | tr -d '"' | sort | tr '\n' ' ')
WANT="ACCESS_COARSE_LOCATION ACCESS_NETWORK_STATE CAMERA DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION INTERNET READ_CALENDAR RECEIVE_BOOT_COMPLETED RECORD_AUDIO WAKE_LOCK "
[ "$P" = "$WANT" ] && ok "permissions" || no "permissions: $P"
jarsigner -verify "$AAB" 2>/dev/null | grep -q "jar verified" && keytool -printcert -jarfile "$AAB" 2>/dev/null | tr -d ':' | grep -q "$CERT" && ok "signed with the upload key" || no "signed with the upload key"
D=$(mktemp -d); unzip -qo "$AAB" 'base/lib/*' -d "$D"; N=0
while read -r f; do N=$((N+1)); for a in $(readelf -lW "$f" | awk '$1=="LOAD"{print $NF}' | sort -u); do [ $((a)) -ge 16384 ] || no "16 KB pages: ${f##*/}"; done; done < <(find "$D" -name '*.so')
[ $N -gt 0 ] && ok "checked $N native libraries"; rm -rf "$D"
[ $BAD = 0 ] && echo "READY" || echo "NOT READY"; exit $BAD
