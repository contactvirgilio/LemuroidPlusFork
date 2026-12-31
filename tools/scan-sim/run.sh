# Runs the scanner of commit OLD and the one in the working copy on the same made-up library and prints what differs.
# Needs kotlinc in /tmp/kt and J=its kotlinx-coroutines-core-jvm.jar. OLD=<commit> bash tools/scan-sim/run.sh
R=/home/claude/lemuroidplusfork; S=$R/retrograde-app-shared/src/main/java/com/swordfish/lemuroid/lib; U=$R/retrograde-util/src/main/java/com/swordfish/lemuroid/common; M=$R/lemuroid-metadata-libretro-db/src/main/java/com/swordfish/lemuroid/metadata/libretrodb
for V in old new; do D=/tmp/cmp/$V; mkdir -p $D
cp $S/library/{StorageFilesMerger,DiscNames,UnsureDiscs,ArcadeFolders,SystemID}.kt $S/library/metadata/GameMetadata.kt $S/library/metadata/GameMetadataProvider.kt $S/storage/{BaseStorageFile,StorageFile,GroupedStorageFiles}.kt $S/storage/scanner/{SerialScanner,ChdFile,Lzma,DiscIdentifier}.kt $M/DiscTitles.kt $U/files/{FileUtils,InputStreamUtils}.kt $U/coroutines/FlowUtils.kt $U/kotlin/{NullableUtils,ByteArrayKt,StringsUtils,Utils,IntKt,LongKt}.kt $D/ 2>/dev/null
if [ $V = old ]; then for f in $S/library/{LemuroidLibrary,HiddenGamesStash}.kt $S/storage/local/DocumentFileParser.kt $M/LibretroDBMetadataProvider.kt; do git -C $R show ${OLD:-HEAD~1}:${f#$R/} > $D/$(basename $f); done; else cp $S/library/{LemuroidLibrary,HiddenGamesStash}.kt $S/storage/local/DocumentFileParser.kt $M/LibretroDBMetadataProvider.kt $D/; fi
cp /home/claude/lemuroidplusfork/retrograde-app-shared/src/main/java/com/swordfish/lemuroid/lib/storage/scanner/MagicNumber.kt $D/; cp $R/tools/scan-sim/stubs/*.kt $D/
grep -q 'unknownFiles: UnknownFiles' $D/LemuroidLibrary.kt && sed -i 's#/\*UNKNOWN\*/#,UnknownFiles()#' $D/Main.kt
/tmp/kt/kotlinc/bin/kotlinc -Xopt-in=kotlinx.coroutines.InternalCoroutinesApi -opt-in=kotlinx.coroutines.InternalCoroutinesApi -cp $J $D/*.kt -include-runtime -d /tmp/cmp/$V.jar 2>&1 | grep -E "error:" | head -20
java -cp /tmp/cmp/$V.jar:$J MainKt 2>/tmp/cmp/$V.err > /tmp/cmp/$V.txt; done
diff <(grep -v "^#cost" /tmp/cmp/old.txt) <(grep -v "^#cost" /tmp/cmp/new.txt); grep -H "^#cost" /tmp/cmp/old.txt /tmp/cmp/new.txt
