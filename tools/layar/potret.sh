set -x
adb root || true; sleep 4; adb shell pm disable com.google.android.partnersetup || true; adb shell settings put global hide_error_dialogs 1 || true; adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS || true; sleep 5
adb uninstall id.jernih >/dev/null 2>&1; gradle :app:installDebug :app:installDebugAndroidTest > uji.log 2>&1 || { grep -A8 -E "What went wrong|INSTALL_|^e: " uji.log | head -30 | tr "\n" "~" | sed "s/~/%0A/g;s/^/::error::/"; exit 1; }
mkdir -p shots
adb shell am instrument -w -e class id.jernih.PotretLayar id.jernih.test/androidx.test.runner.AndroidJUnitRunner > shots/am.txt 2>&1
adb shell am instrument -w -e class id.jernih.UjiEncode id.jernih.test/androidx.test.runner.AndroidJUnitRunner > shots/enc.txt 2>&1
adb shell pm list instrumentation >> shots/am.txt
mkdir -p shots
for n in 11gerak 11tab 6d1lain 6c1siap 6c2unggah 6c3proses 6c4sukses 6c5gagal 0pembuka1 0pembuka2 0pembuka3 0pembuka4 10mundur 1tautkan 2beranda 2bberanda 3galeri 4editor 5proses 6hasil 6bputar 7status 8fps 8bpilih 9tentang; do adb pull /sdcard/$n.png shots/ || true; done
adb logcat -d -b crash > shots/log.txt; adb logcat -d AndroidRuntime:E DEBUG:F TestRunner:I POTRET:E *:S | tail -150 >> shots/log.txt || true
adb pull /sdcard/Android/data/id.jernih/files/hasil_uji.txt shots/ || true
for i in 0 1 2 3 4 5 6; do adb pull /sdcard/enc_$i.png shots/ || true; done
