#!/bin/bash
# Runs the app's own Activity code against made-up play histories. Usage: run.sh [commit|.] [histories | file.csv now-in-ms]
# KOTLINC = path to kotlinc (github.com/JetBrains/kotlin/releases). Only the clock calls are swapped.
set -e
here=$(cd "$(dirname "$0")" && pwd); root=$(cd "$here/../.." && pwd); rev=${1:-.}; shift || true
A=lemuroid-app/src/main/java/com/swordfish/lemuroid/app; w=$(mktemp -d)
for f in shared/activity/PlayActivityLog.kt mobile/feature/activity/ActivityViewModel.kt; do
  if [ "$rev" = . ]; then cat "$root/$A/$f"; else git -C "$root" show "$rev:$A/$f"; fi |
    sed 's/System\.currentTimeMillis()/sim.FakeClock.now()/g; s/Calendar\.getInstance()/sim.FakeClock.calendar()/g' > "$w/$(basename $f)"
done
echo 'package com.swordfish.lemuroid.app.mobile.feature.activity
enum class ActivityPeriod { WEEK, MONTH, YEAR, ALL }' > "$w/Period.kt"
K=${KOTLINC:-kotlinc}; C=$(dirname "$(readlink -f "$(command -v "$K")")")/../lib/kotlinx-coroutines-core-jvm.jar
"$K" -nowarn -cp "$C" "$here"/*.kt "$w"/*.kt -include-runtime -d "$w/sim.jar" 2>&1 | grep -v JAVA_TOOL || true
java -cp "$w/sim.jar:$C" sim.SimKt "$@" 2>&1 | grep -v JAVA_TOOL
