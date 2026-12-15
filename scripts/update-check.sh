#!/bin/sh
# Installs the version from the Releases page, then the new APK over it (as the in-app updater does), and
# checks that the new version starts without crashing. Fails the build otherwise, so no broken or
# wrongly signed version is ever offered as an update.
# Usage: scripts/update-check.sh [previous.apk] new.apk
set -e
OLD="$1"
NEW="$2"
APP=com.vibestocks.app
PKG=$APP/.MainActivity

started() {
  # $1: what is being checked. Opens the app, waits, then looks for a crash.
  adb logcat -c
  adb shell am start -W -n $PKG > /dev/null
  sleep 25
  if adb logcat -d -b crash | grep -q "$APP"; then
    echo "::error::$1: the app crashed on start"
    adb logcat -d -b crash | tail -n 60
    exit 1
  fi
  if [ -z "$(adb shell pidof $APP | tr -d '\r')" ]; then
    echo "::error::$1: the app isn't running after start"
    adb logcat -d | grep -i "$APP" | tail -n 60
    exit 1
  fi
  echo "$1: started fine"
}

if [ -n "$OLD" ] && [ -f "$OLD" ]; then
  adb install "$OLD"
  started "Previous release"
  # Watchlist written by the old version must survive the update.
  adb shell am force-stop $APP
  if ! adb install -r "$NEW"; then
    echo "::error::The new APK doesn't install over the previous release (different signing key or lower version)."
    exit 1
  fi
  started "Update over the previous release"
else
  adb install -r "$NEW"
  started "Fresh install"
fi

# Screenshots expect a first start.
adb shell pm clear $APP > /dev/null
