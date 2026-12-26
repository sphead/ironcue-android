#!/bin/bash
# Pictures of every page of the debug app on the CI emulator (test data only). One start per page, so a page that fails
# doesn't stop the others; the emulator is started again if it dies (it sometimes does on GitHub).
P=com.ironcue.app; pm=$(adb shell pm list packages | tr -d '\r' | grep ironcue | head -1 | cut -d: -f2); P=${pm:-$P}; mkdir -p screens
python3 shared/ci/fake_api.py 2> screens/api.log & API=$!
for i in $(seq 30); do curl -sf http://127.0.0.1:8787/test/solo && break; sleep 1; done; THEME=${THEME:-dark}
prep() { adb shell cmd uimode night $([ "$THEME" = light ] && echo no || echo yes); adb shell settings put global hide_error_dialogs 1; adb shell pm grant $P android.permission.POST_NOTIFICATIONS; }
alive() {
  [ "$(timeout 10 adb get-state 2>/dev/null | tr -d '\r')" = device ] && return
  echo "EMULATOR DIED, starting it again"; pkill -9 -f qemu-system; rm -f ~/.android/avd/test.avd/*.lock
  $ANDROID_HOME/emulator/emulator -port 5554 -avd test -no-window -gpu swiftshader_indirect -noaudio -no-boot-anim -no-snapshot -feature -Vulkan -memory 4096 >/dev/null 2>&1 &
  for i in $(seq 60); do sleep 4; [ "$(timeout 10 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; done
  sleep 8; adb install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null; prep
}
pic() { timeout 20 adb exec-out screencap -p > "screens/$1.png"; }
prep
for p in ${PAGES:-warm-up new-home new-you new-history new-community home train progress history community you today adjust avoid workout finish programs quiz routine picker exercise howto own plates ask strength records badges badge level founder goals goal-new muscles recovery month balance review share-week detail settings training look health data help account body privacy notifications invite edit-profile crew crew-pick crew-smaller crew-paused bubble bubble-rest bubble-gone delete welcome recap compete challenges boards friends requests together duel compare make search saved shared report person bell post comments copy join offline celebrate one-set rest composer signin splash-1 splash-2 splash-3 kit1 kit2}; do
  case $p in warm-up|new-*) ;; *) curl -sf http://127.0.0.1:8787/test/full >/dev/null;; esac
  alive; timeout 20 adb logcat -c; timeout 20 adb shell am force-stop com.google.android.apps.nexuslauncher; timeout 20 adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null; timeout 30 adb shell am start -S -W -n $P/com.repwise.app.ui.GalleryActivity --es page "$([ "$p" = warm-up ] && echo new-home || echo "$p")" --es theme "$THEME" >/dev/null
  [ "$p" = warm-up ] && sleep 20
  for i in $(seq 30); do timeout 20 adb logcat -d -s Gallery:I | grep -q "shown" && break; sleep 1; done; sleep 5; pic "$p"; timeout 20 adb logcat -d -s Gallery:I Choreographer:I | grep -E "shown|Skipped" | sed "s/.*: //" | tr "\n" "|" >> screens/times.log; echo >> screens/times.log; timeout 20 adb logcat -d -b crash | grep -v " I " | tail -30 >> screens/crash.log
  case $p in home|train|progress|community|you|today|workout|programs|exercise|strength|records|badges|goals|recovery|month|balance|review|detail|settings|training|look|data|privacy|notifications|invite|edit-profile|crew|compete|boards|compare|person|post|celebrate|composer|kit1|kit2|one-set|comments)
    timeout 20 adb shell input swipe 540 1700 540 500 250; sleep 1.5; pic "$p-2";; esac
done
cat screens/times.log; cat screens/crash.log | tail -60
kill $API
true
