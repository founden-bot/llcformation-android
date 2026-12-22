"""Copies the site's own app data and the services' logos into the app: refresh_data.py <snapshot dir> <logos dir> <app dir>.
The snapshot comes from llcformation.cc's code (src/lib/__tests__/app-data.test.ts with APP_SNAPSHOT_DIR), never typed by hand."""
import json, os, sys
from PIL import Image
snap, logos, app = sys.argv[1:4]
assets = os.path.join(app, "app/src/main/assets")
states = json.load(open(os.path.join(snap, "states.json")))
services = json.load(open(os.path.join(snap, "services.json")))
assert len(states["states"]) >= 51 and set(services) == {s["code"] for s in states["states"]}
dump = lambda d, p: open(p, "w").write(json.dumps(d, ensure_ascii=False, separators=(",", ":")))
dump(states, os.path.join(assets, "states.json"))
slugs = set()
for code, s in services.items():
    dump(s, os.path.join(assets, "services", code + ".json"))
    slugs |= {o["slug"] for e in ("llc", "corp") for b in ("ssn", "abroad") for o in s[e][b] if o["logo"]}
for old in os.listdir(os.path.join(assets, "logos")):  # a logo the site no longer shows (a partner may have to approve its use) leaves the app too
    if old[:-4] not in slugs:
        os.remove(os.path.join(assets, "logos", old))
for slug in sorted(slugs):
    im = Image.open(os.path.join(logos, slug + ".png")).convert("RGBA")
    im.thumbnail((168, 168), Image.LANCZOS)
    im.save(os.path.join(assets, "logos", slug + ".png"), optimize=True)
print(len(services), "states,", len(slugs), "logos")
