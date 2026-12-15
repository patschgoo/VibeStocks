#!/bin/sh
# Installs the APK on a running emulator and captures README screenshots.
# Usage: scripts/screenshots.sh path/to/app.apk
set -e
APK="$1"
OUT=docs/screenshots
PKG=com.vibestocks.app/.MainActivity
mkdir -p "$OUT"

adb install -r "$APK"
# Never let a system "isn't responding" dialog (the emulator's launcher is slow) land in a screenshot.
adb shell settings put global hide_error_dialogs 1
shot() {
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null
  sleep 1
  adb exec-out screencap -p > "$OUT/$1.png"
}
# Clean status bar (fixed clock, full battery, no notifications).
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0900
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false

# First launch downloads all prices; give it time, then capture the ranking.
adb shell am start -W -n $PKG --es tab RANKING
sleep 150
shot ranking

# Later launches read the 24 h cache, so they are quick.
adb shell am start -S -W -n $PKG --es type ETF --es broker TR
sleep 15
shot etfs-trade-republic

adb shell am start -S -W -n $PKG --es symbol MSFT
sleep 15
shot detail

# Tap two dates on the chart to show the comparison readout.
adb shell input tap 330 1160
sleep 1
adb shell input tap 900 1160
sleep 2
shot detail-compare
adb shell input swipe 540 1900 540 300 400
sleep 2
shot detail-crash-card
adb shell input swipe 540 1900 540 300 400
sleep 2
adb shell input swipe 540 1500 540 850 400
sleep 2
shot detail-years
adb shell input swipe 540 1900 540 300 400
sleep 2
adb shell input swipe 540 1900 540 300 400
sleep 2
shot detail-months

# Dark mode (forced with a launch extra, so it does not depend on the emulator's setting).
adb shell am start -S -W -n $PKG --es tab RANKING --es theme dark
sleep 15
shot ranking-dark
adb shell am start -S -W -n $PKG --es symbol MSFT --es theme dark
sleep 15
shot detail-dark

# Dividends: the ranking sorted by yield, and the dividend card on Coca-Cola's page.
adb shell am start -S -W -n $PKG --es tab RANKING --es sort DIV_YIELD --es theme dark
sleep 15
shot dividends-ranking
adb shell am start -S -W -n $PKG --es symbol KO --es theme dark
sleep 15
adb shell input swipe 540 1900 540 300 400
sleep 2
shot dividends-detail

# The other tabs. Star two assets first so the Home watchlist has cards (stars are remembered).
for SYM in EUNL.DE V; do
  adb shell am start -S -W -n $PKG --es symbol $SYM
  sleep 12
  adb shell input tap 1005 212
  sleep 1
done
adb shell am start -S -W -n $PKG
sleep 15
shot home
adb shell am start -S -W -n $PKG --es tab COMPARE --es compare EUNL.DE,MSFT,V
sleep 15
shot compare
adb shell am start -S -W -n $PKG --es tab PLAN
sleep 15
shot savings-plan
adb shell am start -S -W -n $PKG --es symbol MSFT --es crash 1
sleep 15
shot crash-test

# Broker fees: the fee bar under a Trade Republic filter, and the comparison screen.
adb shell am start -S -W -n $PKG --es broker TR --es theme dark
sleep 15
shot broker-fee-bar
adb shell am start -S -W -n $PKG --es broker TR --es fees 1 --es theme dark
sleep 15
shot broker-fees
ls -la "$OUT"

# Print any download or scoring failures into the CI log, so a failing asset is named there.
adb logcat -d -s VibeStocks:W || true
# Dividend figures per asset (info level), to check them against the broker apps.
adb logcat -d -s VibeStocks:I | grep "dividend yield" || true
