"""A04 text-fit check (C1). Measures strings with the app's real Space Grotesk files and Roboto 2
(stand-in for the Android system font; Android 14 ships Roboto/Roboto Flex, widths within a few %).
SemiBold (600) is approximated with Roboto Medium (500) -> real widths slightly LARGER than shown.
Widths in dp: 1 sp = 1 dp at font scale 1.0. Available widths derived from the Compose source (file:line in output)."""
import sys
from PIL import ImageFont
ROOT = sys.argv[1]
F = {
 'SG-Bold': ROOT + '/app/src/main/res/font/space_grotesk_bold.ttf',
 'R-Reg': ROOT + '/project-audit/tools/fonts/Roboto-Regular.ttf',
 'R-Med': ROOT + '/project-audit/tools/fonts/Roboto-Medium.ttf',
 'R-Bold': ROOT + '/project-audit/tools/fonts/Roboto-Bold.ttf',
}
def w(text, font, sp, scale, tracking_sp=0.0):
    size = sp * scale * 20
    f = ImageFont.truetype(F[font], int(round(size)))
    px = f.getlength(text) / 20 * (size / int(round(size)))
    return px + tracking_sp * scale * len(text)
W = 411.43  # Pixel 6 width in dp
cases = [
 # (where, text, font, sp, available_dp, tracking)
 ('DetailScreen.kt:185-186 StatTile value (3 tiles)', '+38.2 %', 'SG-Bold', 20, (W-32-16)/3-24, 0),
 ('DetailScreen.kt:185 StatTile label', 'Growth / yr', 'R-Reg', 12, (W-32-16)/3-24, 0),
 ('RankingScreen.kt:101 top bar title (actions 3x48+40+8dp, start inset 16)', 'VibeStocks', 'SG-Bold', 28, W-16-192-4, -0.5),
 ('RankingScreen.kt:309 card stat under sparkline (col min 60dp)', '+38.2 %/yr', 'R-Med', 12, 60, 0),
 ('RankingScreen.kt:309 card stat, sort=POS_5Y', '100 % 5y up', 'R-Med', 12, 60, 0),
 ('CrashScreen.kt:109 crash card right text', '-30 % · not back yet, 1.4 y', 'R-Med', 14, W-64, 0),
 ('CrashScreen.kt:241 BarLine label (84dp)', 'MSCI World', 'R-Reg', 13, 84, 0),
 ('CrashScreen.kt:245 BarLine value (60dp)', '-100 %', 'R-Med', 13, 60, 0),
 ('CrashScreen.kt:245 BarLine value (60dp)', '14.6 y', 'R-Med', 13, 60, 0),
 ('CrashScreen.kt:188-191 legend row (no scroll)', 'MSFT      MSCI World      Time to recover', 'R-Med', 12, W-64, 0),
 ('DetailScreen.kt:231 Breakdown label (150dp)', 'Positive 5-yr periods', 'R-Reg', 12, 150, 0),
 ('DetailScreen.kt:235 Breakdown value (64dp)', '30.0 / 30', 'R-Reg', 12, 64, 0),
 ('DetailScreen.kt:258 YearBars value (50dp)', '+115 %', 'R-Reg', 12, 50, 0),
 ('MonthlyTable.kt:69 month cell (22dp)', '+41', 'R-Reg', 9, 22, 0),
 ('MonthlyTable.kt:69 month cell (22dp)', '-34', 'R-Reg', 9, 22, 0),
 ('MonthlyTable.kt:48 year-total cell (36dp)', '+115', 'R-Bold', 9, 36, 0),
 ('CompareScreen.kt:234 value col, 4 assets', '+24.4 %', 'R-Bold', 13, (W-64)/5.5, 0),
 ('CompareScreen.kt:234 value col, 4 assets', '128,209', 'R-Bold', 13, (W-64)/5.5, 0),
 ('CompareScreen.kt:234 value col, 3 assets', '+24.4 %', 'R-Bold', 13, (W-64)/4.5, 0),
 ('CompareScreen.kt:232 label col, 4 assets', 'Growth per year', 'R-Reg', 13, (W-64)*1.5/5.5, 0),
 ('SavingsScreen.kt:145 PlanTile value', '-23 % in Mar 2009', 'R-Med', 15, (W-40)/2-28, 0),
 ('SavingsScreen.kt:144 PlanTile label (no ellipsis)', 'Months below paid-in', 'R-Reg', 12, (W-40)/2-28, 0),
 ('SavingsScreen.kt:54 Segmented', '10 years', 'R-Med', 13, (W-72)/4, 0),
 ('PriceChart.kt:131 Segmented 7 ranges', 'Max', 'R-Med', 13, (W-72)/7, 0),
 ('PriceChart.kt:247 header readout', '+451,778 % since Mar 1986 (0.10 USD) · +22.9 %/yr', 'R-Med', 14, W-64, 0),
 ('HomeScreen.kt:92 WatchCard name (160dp card)', 'iShares Core MSCI World', 'R-Med', 15, 160-28-6-30, 0),
 ('HomeScreen.kt:92 WatchCard name', 'Vanguard FTSE All-World (Acc)', 'R-Med', 15, 160-28-6-30, 0),
]
# ranking card name width: 379.4 - 26 pad - 28 rank - 10 - max(60, stat) - 10 - 46
for scale in (1.0, 1.3):
    stat = max(60, w('+38.2 %/yr', 'R-Med', 12, scale))
    avail = W-32-26-28-10-stat-10-46
    for name in ['Vanguard FTSE All-World (Acc)', 'Vanguard Dividend Appreciation (US-listed)', 'iShares Core MSCI World', 'iShares S&P 500 Information Technology']:
        cases.append((f'RankingScreen.kt:292 card name @scale{scale} (avail {avail:.0f})', name, 'R-Med', 15, avail, 0, scale))
print(f"{'where':72} {'text':45} {'x1.0':>7} {'x1.3':>7} {'avail':>6}  result")
for c in cases:
    where, text, font, sp, avail, tr = c[:6]
    only = c[6] if len(c) > 6 else None
    a = w(text, font, sp, 1.0, tr); b = w(text, font, sp, 1.3, tr)
    if only == 1.0: b = float('nan')
    if only == 1.3: a = float('nan')
    res = []
    if a == a and a > avail: res.append('OVER@1.0')
    if b == b and b > avail: res.append('OVER@1.3')
    print(f"{where[:72]:72} {text[:45]:45} {a:7.1f} {b:7.1f} {avail:6.1f}  {' '.join(res) or 'fits'}")
