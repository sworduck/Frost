"""Check the exact RuStore assets and the packaged Android resources."""
from pathlib import Path
from zipfile import ZipFile
from struct import unpack
import sys

root = Path("store/ru")
def check(value, msg):
    if not value:
        raise SystemExit(msg)

def image(path, w, h):
    data = path.read_bytes()
    check(data[:8] == b"\x89PNG\r\n\x1a\n" and unpack(">II", data[16:24]) == (w, h), str(path))
    check(len(data) <= 3000000, f"Size: {path}")
    if w == h:
        check(data[25] == 2 and b"tRNS" not in data, "Icon must be opaque RGB")
    return data

for key, limit in [("name", 30), ("short", 80), ("description", 4000)]:
    value = (root / f"{key}.txt").read_text(encoding="utf-8-sig").strip()
    check(0 < len(value) <= limit, key)
    print(f"{key}: {len(value)}/{limit}")
    if key == "name":
        check(f'android:label="{value}"' in Path("app/src/main/AndroidManifest.xml").read_text(encoding="utf-8"), "Label mismatch")

icon = image(root / "icon.png",512,512)
check(icon == Path("app/src/main/res/drawable-nodpi/icon.png").read_bytes(), "Launcher icon mismatch")
screens = sorted((root / "screenshots").glob("*.png"))
check(3 <= len(screens) <= 10, "Invalid screenshot count")
check(len({image(p,1080,1920) for p in screens}) == len(screens), "Duplicate screenshot")
with ZipFile(sys.argv[1]) as apk:
    check(apk.testzip() is None,"Damaged APK")
    for item in ["0.ogg","1.ogg","2.ogg","click.wav","skins/Polar.png","skins/Ruby.png","skins/Taiga.png"]:
        check(apk.getinfo("assets/"+item).file_size > 0, item)
print(f"Verified {len(screens)} phone screenshots, icon and APK assets")
