"""Store pictures in each language: frame.py <shots dir> <out dir> <lang...>. Google Play takes 9:16, so each screen gets its headline
(the app's own words) above it on a 1080 x 1920 page, drawn by Chrome, which shapes every script correctly."""
import base64, html, json, os, subprocess, sys, tempfile
SHOTS, OUT, LANGS = sys.argv[1], sys.argv[2], sys.argv[3:]
HERE = os.path.dirname(os.path.abspath(__file__))
FONT = '"Public Sans","Noto Sans","Noto Naskh Arabic","Noto Nastaliq Urdu","Noto Sans Devanagari","Noto Sans Bengali","Noto Sans CJK SC",sans-serif'
# A line never ends inside a word: Korean breaks at its spaces, Japanese between phrases.
BREAK = {"ko": "word-break:keep-all;", "ja": "word-break:auto-phrase;"}
CJK = {"ja": '"Noto Sans CJK JP"', "ko": '"Noto Sans CJK KR"', "zh": '"Noto Sans CJK SC"', "ur": '"Noto Naskh Arabic"'}
def draw(page, out, w, h):
    font = os.environ.get("PUBLIC_SANS_BOLD")
    if font:
        encoded = base64.b64encode(open(font, "rb").read()).decode()
        page = page.replace("<style>", '<style>@font-face{font-family:"Public Sans";font-weight:700;src:url(data:font/ttf;base64,' + encoded + ')}')
    with tempfile.NamedTemporaryFile("w", suffix=".html", delete=False) as f: f.write(page)
    subprocess.run([os.environ.get("SCREENSHOT_CHROME","google-chrome"), "--mute-audio", "--headless=new", "--no-sandbox", "--hide-scrollbars", "--force-device-scale-factor=1", f"--window-size={w},{h}", f"--screenshot={out}", "file://" + f.name], check=True, capture_output=True, timeout=90)
    subprocess.run(["convert", out, "-crop", f"{w}x{h}+0+0", "+repage", "-background", "white", "-alpha", "remove", "-alpha", "off", out], check=True)
def quiet_bar(src):
    # The test phone's own clock and icons are drawn differently from run to run: the strip above the app is left empty.
    out = tempfile.mktemp(suffix=".png"); tint = subprocess.run(["convert", src, "-format", "%[pixel:p{540,6}]", "info:"], check=True, capture_output=True, text=True).stdout
    subprocess.run(["convert", src, "-fill", tint, "-draw", "rectangle 0,0 1080,112", out], check=True); return out
data = lambda p: "data:image/png;base64," + base64.b64encode(open(p, "rb").read()).decode()
for lang in LANGS:
    d = json.load(open(f"{HERE}/i18n/{lang}.json")); s = d["strings"]; esc = html.escape
    way = "rtl" if lang in ("ar", "ur") else "ltr"; font = (CJK[lang] + "," if lang in CJK else "") + FONT
    os.makedirs(f"{OUT}/{lang}", exist_ok=True)
    for i, (shot, words) in enumerate([("1-cost", s["state_charges"]), ("2-services", s["services_title"]), ("3-bill", s["full_bill"]), ("4-compare", s["every_state"] if lang == "de" else s["every_state"] + ("：" if lang in ("zh", "ja") else ": ") + s["lowest_first"][:1].lower() + s["lowest_first"][1:]), ("5-deadlines", s["never_miss"]), ("7-company", s["after_you_form"])], 1):
        src = f"{SHOTS}/{lang}/{shot}.png"
        if not os.path.exists(src): continue
        # The bill's filing amount and button stay at the bottom of the phone. Fit the full screen in that picture.
        width = 716 if shot == "3-bill" else 860
        draw(f'''<!doctype html><html lang="{lang}" dir="{way}"><meta charset="utf-8"><style>*{{margin:0;box-sizing:border-box}}html,body{{width:1080px;height:1920px;overflow:hidden;background:#E4E4E7;font-family:{font};{BREAK.get(lang, "")}}}
h1{{height:300px;padding:30px 80px 0;display:flex;align-items:center;justify-content:center;text-align:center;font-size:72px;line-height:1.16;font-weight:700;letter-spacing:{0 if way=="rtl" or lang in ("hi","bn","zh","ja","ko") else -0.02}em;color:#18181B;text-wrap:balance}}
.p{{width:{width}px;margin:0 auto;border-radius:56px;border:12px solid #18181B;overflow:hidden;background:#18181B}}.p img{{display:block;width:100%}}</style><h1>{esc(words)}</h1><div class="p"><img src="{data(quiet_bar(src))}"></div></html>''', f"{OUT}/{lang}/{i}.png", 1080, 1920)
    draw(f'''<!doctype html><html lang="{lang}" dir="{way}"><meta charset="utf-8"><style>*{{margin:0;box-sizing:border-box}}html,body{{width:1024px;height:500px;overflow:hidden;background:#F4F4F5;font-family:{font};{BREAK.get(lang, "")}}}
body{{display:flex;align-items:center;gap:56px;padding:0 72px}}img{{width:220px;height:220px;border-radius:50px;flex:none}}h1{{font-size:56px;line-height:1.14;font-weight:700;color:#18181B;text-wrap:balance}}p{{margin-top:18px;font-size:27px;line-height:1.4;color:#52525B;text-wrap:pretty}}</style>
<img src="{data(HERE + "/icon-512.png")}"><div><h1>{esc(d["listing"]["title"])}</h1><p>{esc(d["listing"]["short"])}</p></div></html>''', f"{OUT}/{lang}/feature.png", 1024, 500)
    print(lang, sorted(os.listdir(f"{OUT}/{lang}")), flush=True)
