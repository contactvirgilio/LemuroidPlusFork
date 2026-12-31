#!/bin/bash
# Tries DiscIdentifier on discs made here. CHDMAN=path (npm i chdman) KOTLINC=path run.sh
F=$(cd "$(dirname "$0")/../.." && pwd); S=$F/retrograde-app-shared/src/main/java/com/swordfish/lemuroid/lib; U=$F/retrograde-util/src/main/java/com/swordfish/lemuroid/common
w=${W:-$(mktemp -d)}; cd "$w"; [ -f junk.bin ] || python3 "$F/tools/disc-sim/make.py" "$CHDMAN" || exit 1
mkdir -p st; printf 'package timber.log\nobject Timber { fun d(s: String) {}; fun i(s: String) {}; fun e(s: String) {} }' > st/t.kt
"$KOTLINC" -nowarn $S/storage/scanner/{ChdFile,Lzma,DiscIdentifier,SerialScanner,MagicNumber}.kt $S/library/SystemID.kt $U/files/FileUtils.kt $(grep -L "^import android" $U/kotlin/*.kt) "$F/tools/disc-sim/Sim.kt" st/t.kt -include-runtime -d sim.jar 2>&1 | grep -v JAVA_TOOL
java -cp sim.jar SimKt *.iso *.bin *.chd *.cso *.rvz *.gcz *.ciso 2>&1 | grep -v JAVA_
