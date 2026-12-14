#!/bin/sh
# Installs the APK on a running emulator and captures README screenshots.
# Usage: scripts/screenshots.sh path/to/app.apk
set -e
APK="$1"
OUT=docs/screenshots
PKG=com.vibestocks.app/.MainActivity
mkdir -p "$OUT"

adb install -r "$APK"
# Clean status bar (fixed clock, full battery, no notifications).
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0900
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false

# First launch downloads all prices; give it time, then capture the ranking.
adb shell am start -W -n $PKG
sleep 150
adb exec-out screencap -p > "$OUT/ranking.png"

# Later launches read the 24 h cache, so they are quick.
adb shell am start -S -W -n $PKG --es type ETF --es broker TR
sleep 15
adb exec-out screencap -p > "$OUT/etfs-trade-republic.png"

adb shell am start -S -W -n $PKG --es symbol MSFT
sleep 15
adb exec-out screencap -p > "$OUT/detail.png"

# Tap two dates on the chart to show the comparison readout.
adb shell input tap 330 1160
sleep 1
adb shell input tap 900 1160
sleep 2
adb exec-out screencap -p > "$OUT/detail-compare.png"
adb shell input swipe 540 1900 540 300 400
sleep 2
adb shell input swipe 540 1900 540 300 400
sleep 2
adb exec-out screencap -p > "$OUT/detail-years.png"
adb shell input swipe 540 1900 540 300 400
sleep 2
adb shell input swipe 540 1900 540 300 400
sleep 2
adb exec-out screencap -p > "$OUT/detail-months.png"

# Dark mode (forced with a launch extra, so it does not depend on the emulator's setting).
adb shell am start -S -W -n $PKG --es theme dark
sleep 15
adb exec-out screencap -p > "$OUT/ranking-dark.png"
adb shell am start -S -W -n $PKG --es symbol MSFT --es theme dark
sleep 15
adb exec-out screencap -p > "$OUT/detail-dark.png"
ls -la "$OUT"
