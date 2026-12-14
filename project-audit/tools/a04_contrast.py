"""A04 contrast check: WCAG 2.x ratios for color pairs taken from ui/Theme.kt, Format.kt, MonthlyTable.kt, CompareScreen.kt, SavingsScreen.kt."""
def h(c): c=c.lstrip('#'); return tuple(int(c[i:i+2],16)/255 for i in (0,2,4))
def lin(v): return v/12.92 if v<=0.03928 else ((v+0.055)/1.055)**2.4
def L(c): r,g,b=[lin(x) for x in c]; return 0.2126*r+0.7152*g+0.0722*b
def blend(fg,a,bg): return tuple(f*a+b*(1-a) for f,b in zip(fg,bg))
def cr(a,b): la,lb=L(a),L(b); return (max(la,lb)+0.05)/(min(la,lb)+0.05)
W=h('#FFFFFF'); BGL=h('#F3F5F9'); BK=h('#000000'); SCD=h('#0E131C'); SCH=h('#182131'); INK=h('#0F172A')
rows=[
 ('L text onSurfaceVariant on background', h('#5B6577'), BGL, 4.5),
 ('L text onSurfaceVariant on card (white)', h('#5B6577'), W, 4.5),
 ('L Positive text #0A7F5F on white', h('#0A7F5F'), W, 4.5),
 ('L Negative text #C0362C on white', h('#C0362C'), W, 4.5),
 ('L onPrimaryContainer on primaryContainer (chips, score chip)', h('#06402F'), h('#D9F2E9'), 4.5),
 ('L Segmented unselected #5B6577 on surface #F3F5F9', h('#5B6577'), BGL, 4.5),
 ('L Segmented selected white on primary', W, h('#0A7F5F'), 4.5),
 ('L Classic score box white on amber #B26A00', W, h('#B26A00'), 4.5),
 ('L Classic score box white on #4F8A10', W, h('#4F8A10'), 4.5),
 ('L Score ring amber #B26A00 vs track #E3E7EE (non-text)', h('#B26A00'), h('#E3E7EE'), 3.0),
 ('L Crash MSCI bar outline #9AA3B2 vs track #E3E7EE (non-text)', h('#9AA3B2'), h('#E3E7EE'), 3.0),
 ('L Compare orange #E08A1E header text on white', h('#E08A1E'), W, 4.5),
 ('L Compare purple #B45BD6 header text on white', h('#B45BD6'), W, 4.5),
 ('L Compare orange line on white (non-text)', h('#E08A1E'), W, 3.0),
 ('L Savings card mute (white@72%) on Ink', blend(W,0.72,INK), INK, 4.5),
 ('L Month cell: white on PositiveFill@0.575 over white (|r| just >5 %)', W, blend(h('#0A7F5F'),0.575,W), 4.5),
 ('L Month cell: white on NegativeFill@0.575 over white', W, blend(h('#C0362C'),0.575,W), 4.5),
 ('L Month cell: ink on PositiveFill@0.575 over white (|r|=5 %)', INK, blend(h('#0A7F5F'),0.575,W), 4.5),
 ('D text onSurfaceVariant #9AA6BA on black', h('#9AA6BA'), BK, 4.5),
 ('D text onSurfaceVariant on card #0E131C', h('#9AA6BA'), SCD, 4.5),
 ('D Mint text on card', h('#3DDC97'), SCD, 4.5),
 ('D Negative #FF8A7A on card', h('#FF8A7A'), SCD, 4.5),
 ('D Selected chip black on #EEF2F8', BK, h('#EEF2F8'), 4.5),
 ('D Segmented unselected #9AA6BA on black', h('#9AA6BA'), BK, 4.5),
 ('D onPrimaryContainer on primaryContainer', h('#B9F3DA'), h('#0F3D2E'), 4.5),
 ('D Classic score box #06281C on amber #F2B84B', h('#06281C'), h('#F2B84B'), 4.5),
 ('D Crash MSCI bar outline #5B6577 vs track #222C3D (non-text)', h('#5B6577'), h('#222C3D'), 3.0),
 ('D Crash recover bar tertiary #9DB0FF vs track #222C3D', h('#9DB0FF'), h('#222C3D'), 3.0),
 ('D Compare purple #B45BD6 header text on card', h('#B45BD6'), SCD, 4.5),
 ('D Month cell: white on PositiveFill@0.575 over #0E131C', W, blend(h('#0A7F5F'),0.575,SCD), 4.5),
 ('D Month cell: onSurface #EEF2F8 on PositiveFill@0.575 over #0E131C', h('#EEF2F8'), blend(h('#0A7F5F'),0.575,SCD), 4.5),
 ('D Positive (mint) vs Negative (coral) for red-green CVD: luminance ratio', h('#3DDC97'), h('#FF8A7A'), 0),
 ('L Positive vs Negative luminance ratio', h('#0A7F5F'), h('#C0362C'), 0),
]
for name,a,b,need in rows:
    r=cr(a,b); print(f"{name:75} {r:5.2f}  {'(info)' if need==0 else ('ok' if r>=need else 'BELOW '+str(need))}")
