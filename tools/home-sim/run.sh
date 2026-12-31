# Checks Home: how many games fit (Fit.kt), New games (New.kt), its queries (sql.py), and that the scanner keeps a game's date.
# Needs kotlinc in /tmp/kt. bash tools/home-sim/run.sh, from the fork's folder.
K=/tmp/kt/kotlinc; export J=$K/lib/kotlinx-coroutines-core-jvm.jar; A=lemuroid-app/src/main/java/com/swordfish/lemuroid/app
$K/bin/kotlinc tools/home-sim/Fit.kt $A/mobile/feature/home/HomeFit.kt -include-runtime -d /tmp/fit.jar 2>&1 | grep error; java -cp /tmp/fit.jar FitKt
$K/bin/kotlinc -cp $J tools/home-sim/New.kt tools/home-sim/stubs/*.kt $A/shared/library/NewGames.kt -include-runtime -d /tmp/new.jar 2>&1 | grep error; java -cp /tmp/new.jar:$J NewKt
python3 tools/home-sim/sql.py
AGE=1 bash tools/scan-sim/run.sh | grep -v "#cost"; tail -2 /tmp/cmp/new.txt
