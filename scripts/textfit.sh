#!/bin/sh
# Text-fit check: the same screens at several font scales / display sizes / German locale.
# Usage: scripts/textfit.sh app.apk outdir
set -e
APK="$1"; OUT="$2"; PKG=com.vibestocks.app/.MainActivity
adb install -r "$APK"
adb shell settings put global hide_error_dialogs 1
adb shell am start -W -n $PKG --es tab RANKING
sleep 150
shot() { adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null; sleep 1; adb exec-out screencap -p > "$DIR/$1.png"; }
go() { adb shell am start -S -W -n $PKG --es theme dark "$@" > /dev/null; sleep 9; }
up() { adb shell input swipe 540 1900 540 500 400; sleep 2; }
run() {
  DIR="$OUT/$1"; mkdir -p "$DIR"
  adb shell settings put system font_scale "$2"
  adb shell wm density "$3"
  sleep 3
  go; shot home; up; shot home-2
  go --es tab RANKING; shot ranking; up; shot ranking-2
  go --es symbol MSFT; shot detail; up; shot detail-2; up; shot detail-3; up; shot detail-4; up; shot detail-5; up; shot detail-6
  go --es symbol EUNL.DE; shot detail-etf; up; shot detail-etf-2
  go --es tab COMPARE --es compare EUNL.DE,MSFT,V,VWCE.DE; shot compare; up; shot compare-2
  go --es tab PLAN --es plan savings; shot savings; up; shot savings-2
  go --es tab PLAN; shot profile; up; shot profile-2; up; shot profile-3
  go --es tab PLAN --es advice 1; shot profile-advice
  go --es tab BETS; shot bets; up; shot bets-2
  go --es tab BETS --es bets more; shot bets-more
  go --es tab BETS --es bet first; shot bet-detail; up; shot bet-detail-2; up; shot bet-detail-3
  go --es tab BETS --es betsheet 1; shot bets-signals
  go --es tab BETS --es bets more --es betgate 1; shot bets-gate
  go --es symbol MSFT --es crash 1; shot crash
  go --es broker TR --es fees 1; shot fees
  go --es pricesheet 1; shot price-sheet
  go --es settings 1; shot settings
  go --es help 1; shot help; up; shot help-2
  go --es welcome 1; shot welcome
  go --es words 1; shot words
  go --es widgets 1; shot widgets
  go --es collection NEVER_LOST_QUARTER; shot quarter
}
if [ "${MODE:-all}" = fixed ]; then
run fix115 1.15 480
run fix130 1.3 480
run fix200 2.0 420
adb shell wm density reset; adb shell settings put system font_scale 1.0
exit 0
fi
if [ "${MODE:-all}" = german ]; then
adb shell cmd locale set-app-locales com.vibestocks.app --locales de-DE --user 0 || true
run dede115 1.15 480
run dede130 1.3 480
adb shell wm density reset; adb shell settings put system font_scale 1.0
exit 0
fi
if [ "${MODE:-all}" = all ]; then
run base 1.0 420
run font130 1.3 420
run phone115 1.15 480
run big130 1.3 480
run huge200 2.0 420
fi
# German phone: the app's own language set to German (Android 13+ per-app language), at the user's likely look.
adb shell cmd locale set-app-locales com.vibestocks.app --locales de-DE --user 0 || true
adb shell cmd locale get-app-locales com.vibestocks.app --user 0 || true
run de 1.15 480
adb shell wm density reset; adb shell settings put system font_scale 1.0
