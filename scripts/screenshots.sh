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
adb shell am start -S -W -n $PKG --es theme dark --es type ETF --es broker TR
sleep 15
shot etfs-trade-republic

# The README shows the app in dark mode (the light look is kept as ranking.png and detail-light.png).
adb shell am start -S -W -n $PKG --es symbol MSFT --es theme dark
sleep 15
shot detail

# Tap two dates on the chart to show the comparison readout.
adb shell input tap 330 1160
sleep 1
adb shell input tap 900 1160
sleep 2
shot detail-compare
# Hype check, outlook, analysts, earnings, coming up, news and trend: each opened scrolled to its section
# (launch extra "section"), so a new card above doesn't shift the others.
for S in hype:detail-hype outlook:detail-outlook analysts:detail-analysts earnings:detail-earnings coming:detail-coming news:detail-news trend:detail-trend; do
  adb shell am start -S -W -n $PKG --es symbol MSFT --es theme dark --es section "${S%%:*}"
  sleep 10
  shot "${S##*:}"
done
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

# Ranking in dark mode (forced with a launch extra, so it does not depend on the emulator's setting).
adb shell am start -S -W -n $PKG --es tab RANKING --es theme dark
sleep 15
shot ranking-dark
# The whole page scrolls; scrolling back up a little brings search and filters back as a bar, and a ↑ button jumps to the top.
adb shell input swipe 540 1900 540 300 400
sleep 2
adb shell input swipe 540 1900 540 300 400
sleep 2
adb shell input swipe 540 1000 540 1300 300
sleep 2
shot ranking-scrolled
# Fastest growers: where red "Hype" tags show up, if any are hyped tonight.
adb shell am start -S -W -n $PKG --es tab RANKING --es type STOCK --es sort CAGR --es theme dark
sleep 15
shot ranking-hype
adb shell am start -S -W -n $PKG --es symbol MSFT --es theme light
sleep 15
shot detail-light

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
for SYM in EUNL.DE V MSFT AAPL; do
  adb shell am start -S -W -n $PKG --es symbol $SYM
  sleep 12
  adb shell input tap 1005 212
  sleep 1
done
adb shell am start -S -W -n $PKG --es theme dark
sleep 15
shot home
# Settings (also behind the gear on Home): app version and "Check for updates" first.
adb shell am start -S -W -n $PKG --es settings 1 --es theme dark
sleep 15
shot settings
adb shell am start -S -W -n $PKG --es tab COMPARE --es compare EUNL.DE,MSFT,V --es theme dark
sleep 15
shot compare
adb shell am start -S -W -n $PKG --es tab PLAN --es plan savings --es theme dark
sleep 15
shot savings-plan
# Investment helper ("My profile" on the Plan tab): first-time note, the form, the mix, the ways for Risky.
adb shell am start -S -W -n $PKG --es tab PLAN --es advice 1 --es theme dark
sleep 15
shot profile-advice
adb shell am start -S -W -n $PKG --es tab PLAN --es theme dark
sleep 15
shot profile
adb shell input swipe 540 1900 540 500 400
sleep 3
shot profile-mix
adb shell am start -S -W -n $PKG --es tab PLAN --es style RISKY --es theme dark
sleep 15
adb shell input swipe 540 2000 540 300 300
sleep 1
adb shell input swipe 540 2000 540 300 300
sleep 1
adb shell input swipe 540 2000 540 300 300
sleep 3
shot profile-risky
# Bets: both halves, the "can lose more" check, a bet's page (top and payoff table) and the signal types.
adb shell am start -S -W -n $PKG --es tab BETS --es theme dark
sleep 12
shot bets
adb shell am start -S -W -n $PKG --es tab BETS --es bets more --es theme dark
sleep 6
shot bets-more
adb shell am start -S -W -n $PKG --es tab BETS --es bets more --es betgate 1 --es theme dark
sleep 6
shot bets-gate
adb shell am start -S -W -n $PKG --es tab BETS --es bet first --es theme dark
sleep 6
shot bets-detail
adb shell input swipe 540 1900 540 500 400
sleep 2
shot bets-detail-payoff
adb shell am start -S -W -n $PKG --es tab BETS --es bets more --es bet first --es theme dark
sleep 6
shot bets-more-detail
adb shell am start -S -W -n $PKG --es tab BETS --es betsheet 1 --es theme dark
sleep 6
shot bets-signals
adb shell am start -S -W -n $PKG --es symbol MSFT --es crash 1 --es theme dark
sleep 15
shot crash-test

# Broker fees: the fee bar under a Trade Republic filter, and the comparison screen.
adb shell am start -S -W -n $PKG --es broker TR --es theme dark
sleep 15
shot broker-fee-bar
adb shell am start -S -W -n $PKG --es broker TR --es fees 1 --es theme dark
sleep 15
shot broker-fees

# The big ranked list: a price limit with the fractions hint, and the price filter sheet.
adb shell am start -S -W -n $PKG --es maxprice 50 --es theme dark
sleep 15
shot price-filter
adb shell am start -S -W -n $PKG --es pricesheet 1 --es theme dark
sleep 15
shot price-sheet

# Home screen widgets, drawn by the app itself at fixed home screen sizes (a launcher can't be scripted).
adb shell am start -S -W -n $PKG --es widgets 1 --es theme dark
sleep 15
shot widgets
adb shell am start -S -W -n $PKG --es widgets 2 --es theme dark
sleep 12
shot widgets-2
adb shell am start -S -W -n $PKG --es widgets 1 --es widgetbg clear --es theme dark
sleep 12
shot widgets-clear
adb shell am start -S -W -n $PKG --es widgetbg solid --es theme dark
sleep 3

# Collections by calendar quarter: never lost one in 3 years, and the longest runs of rising quarters.
adb shell am start -S -W -n $PKG --es collection NEVER_LOST_QUARTER --es theme dark
sleep 15
shot never-lost-quarter
adb shell am start -S -W -n $PKG --es collection LONGEST_STREAK --es theme dark
sleep 15
shot winning-streaks

# Review fixes: search shows young listings (amber tag), one fund per index, and a history that looks wrong.
adb shell am start -S -W -n $PKG --es query arm --es theme dark
sleep 15
shot search-young
# A search that finds nothing: not in the list (Yahoo's matches), hidden by filters, partly hidden, and a typo.
adb shell am start -S -W -n $PKG --es tab RANKING --es query samsung --es theme dark
sleep 18
shot search-missing
adb shell am start -S -W -n $PKG --es tab RANKING --es query rheinmetall --es collection NEVER_LOST_QUARTER --es maxprice 500 --es theme dark
sleep 18
shot search-hidden
adb shell am start -S -W -n $PKG --es tab RANKING --es query siemens --es collection NEVER_LOST_5Y --es theme dark
sleep 18
shot search-more-hidden
adb shell am start -S -W -n $PKG --es tab RANKING --es query reinmetall --es theme dark
sleep 18
shot search-typo
adb shell am start -S -W -n $PKG --es oneper 1 --es theme dark
sleep 15
shot one-per-index
adb shell am start -S -W -n $PKG --es symbol DHY --es theme dark
sleep 20
shot wrong-data

# An ETF's holdings: the What's inside screen.
adb shell am start -S -W -n $PKG --es symbol EUNL.DE --es inside 1 --es theme dark
sleep 20
shot etf-inside

# Gold, crypto and currencies: the Commodities chip and Bitcoin's page with its risk card.
adb shell am start -S -W -n $PKG --es tab RANKING --es type COMMODITY --es theme dark
sleep 15
shot commodities
adb shell am start -S -W -n $PKG --es symbol BTC-EUR --es theme dark
sleep 15
shot crypto-detail

# A short demo video for the README: scroll the ranking, open the top asset, read the chart, visit the tabs.
# Recorded with the emulator's screenrecord, turned into a small GIF with ffmpeg (installed by the workflow).
adb shell am start -S -W -n $PKG --es tab RANKING --es theme dark
sleep 12
adb shell rm -f /sdcard/demo.mp4
adb shell screenrecord --size 540x1200 --bit-rate 6000000 --time-limit 34 /sdcard/demo.mp4 &
REC=$!
sleep 2
adb shell input swipe 540 1800 540 1000 900
sleep 1.5
adb shell input swipe 540 1000 540 1800 900
sleep 1.5
adb shell input tap 400 1080          # first row
sleep 3.5
adb shell input swipe 250 1160 950 1160 2500   # drag along the chart to read prices
sleep 1
adb shell input tap 330 1160
sleep 1
adb shell input tap 900 1160
sleep 2.5
adb shell input swipe 540 1900 540 700 900
sleep 2.5
adb shell input keyevent KEYCODE_BACK
sleep 2
adb shell input tap 127 2232          # Home tab
sleep 3.5
adb shell input tap 952 2232          # Plan tab
sleep 4
wait $REC || true
sleep 2
if adb pull /sdcard/demo.mp4 /tmp/demo.mp4 && command -v ffmpeg > /dev/null; then
  ffmpeg -y -loglevel error -i /tmp/demo.mp4 -vf "fps=12,scale=320:-2:flags=lanczos,split[a][b];[a]palettegen=max_colors=128:stats_mode=diff[p];[b][p]paletteuse=dither=bayer:bayer_scale=5:diff_mode=rectangle" "$OUT/demo.gif" || echo "Demo GIF failed"
else
  echo "No demo recording"
fi

# Help: the welcome pages of a first start, the Help screen, and the ⓘ explanation of a number.
adb shell am start -S -W -n $PKG --es welcome 1 --es theme dark
sleep 10
shot welcome
adb shell am start -S -W -n $PKG --es help 1 --es theme dark
sleep 10
shot help
adb shell am start -S -W -n $PKG --es symbol MSFT --es explain MAX_DROP --es theme dark
sleep 15
shot explain
# Beginner words: the word list, one word's sheet, and the "Good to know" tips on a stock.
adb shell am start -S -W -n $PKG --es words 1 --es theme dark
sleep 10
shot words
adb shell am start -S -W -n $PKG --es symbol VUSA.DE --es word DIST --es theme dark
sleep 15
shot word
adb shell am start -S -W -n $PKG --es symbol GOOGL --es theme dark
sleep 15
# The tips card sits under the chart and the three tiles: scroll it into view.
adb shell input swipe 540 1900 540 750 800
sleep 2
shot tips
ls -la "$OUT"

# Print any download or scoring failures into the CI log, so a failing asset is named there.
adb logcat -d -s VibeStocks:W || true
# Dividend figures per asset (info level), to check them against the broker apps.
adb logcat -d -s VibeStocks:I | grep "dividend yield" || true
adb logcat -d -s VibeStocks:I | grep "ranked list" || true
adb logcat -d -s VibeStocks:I | grep -E "insights|crumb|consent" || true
