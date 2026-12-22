"""Writes the app's words in each language from store/i18n/<lang>.json, with the site's own page on the EIN and Form 5472 in that language."""
import json, os, re
HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "app/src/main/res")
PAGES = {
    "es": ("ein-sin-ssn", "formulario-5472"), "pt": ("ein-sem-ssn", "formulario-5472"), "de": ("ein-ohne-ssn", "formular-5472"),
    "fr": ("ein-sans-ssn", "formulaire-5472"), "zh": ("meiyou-ssn-shenqing-ein", "5472-biao"), "tr": ("ssn-olmadan-ein", "form-5472"),
    "ar": ("ein-bidun-ssn", "namudhaj-5472"), "vi": ("xin-ein-khong-can-ssn", "mau-5472"), "ja": ("ssn-nashi-ein-shutoku", "form-5472"),
    "ko": ("ssn-eopsi-ein-balgeup", "form-5472"), "id": ("cara-mendapatkan-ein-tanpa-ssn", "formulir-5472"), "ru": ("ein-bez-ssn", "forma-5472"),
    "it": ("ein-senza-ssn", "modulo-5472"), "hi": ("ssn-ke-bina-ein", "form-5472"), "uk": ("ein-bez-ssn", "forma-5472"),
    "pl": ("ein-bez-ssn", "formularz-5472"), "nl": ("ein-zonder-ssn", "formulier-5472"), "bn": ("ssn-chara-ein", "form-5472"),
    "ur": ("ssn-ke-baghair-ein", "form-5472"),
}
esc = lambda t: t.replace("&", "&amp;").replace("<", "&lt;").replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"').replace("\n", "\\n")
for lang, (ein, form) in PAGES.items():
    path = os.path.join(HERE, "store/i18n", lang + ".json")
    if not os.path.exists(path):
        continue
    folder = os.path.join(RES, "values-" + {"id": "in"}.get(lang, lang))
    os.makedirs(folder, exist_ok=True)
    words = json.load(open(path))["strings"]
    rows = "".join(f'    <string name="{k}">{esc(v)}</string>\n' for k, v in words.items())
    head = '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
    open(os.path.join(folder, "strings.xml"), "w").write(head + rows + "</resources>\n")
    open(os.path.join(folder, "untranslated.xml"), "w").write(
        head + f'    <string name="path_ein" translatable="false">/{lang}/{ein}</string>\n    <string name="path_5472" translatable="false">/{lang}/{form}</string>\n    <bool name="english">false</bool>\n</resources>\n')
    print(lang, len(words))
