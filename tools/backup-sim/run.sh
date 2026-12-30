#!/bin/bash
# Runs the app's own backup code on made-up devices: export on one, import on another. Usage: KOTLINC=path run.sh
set -e
here=$(cd "$(dirname "$0")" && pwd); root=$(cd "$here/../.." && pwd); A=$root/lemuroid-app/src/main/java/com/swordfish/lemuroid/app; L=$root/retrograde-app-shared/src/main/java/com/swordfish/lemuroid/lib
w=$(mktemp -d); K=${KOTLINC:-kotlinc}; C=$(dirname "$(readlink -f "$(command -v "$K")")")/../lib/kotlinx-coroutines-core-jvm.jar
cd "$w"
"$K" -nowarn -cp "$C" "$here"/*.kt "$here"/stubs/*.kt "$A"/shared/backup/{BackupPart,LibraryExtras,SavesBackupManager}.kt "$A"/shared/{activity/PlayActivityLog,game/GameSettings,settings/SettingsSnapshot}.kt "$L"/library/DiscNames.kt -include-runtime -d sim.jar 2>&1 | grep -v JAVA_TOOL || true
java -cp "sim.jar:$C" sim.SimKt 2>&1 | grep -v JAVA_TOOL
