"""Renders store/graphics and the site images from art.html with one Chrome launch. Usage: python3 build.py"""
import pathlib, subprocess, tempfile
from PIL import Image
here = pathlib.Path(__file__).parent; out = here.parent / "graphics"; docs = here.parent.parent / "docs"
chrome = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
with tempfile.TemporaryDirectory() as t:
    shot = f"{t}/all.png"
    subprocess.run([chrome, "--headless=new", f"--user-data-dir={t}/p", "--hide-scrollbars", "--allow-file-access-from-files", "--force-device-scale-factor=1",
                    "--window-size=8640,2560", f"--screenshot={shot}", "--virtual-time-budget=3000", (here / "art.html").resolve().as_uri()], check=True, capture_output=True, timeout=60)
    im = Image.open(shot).convert("RGB")
out.mkdir(exist_ok=True)
for i, n in enumerate(["any_app", "private", "explains", "fix_all", "reword", "learn", "keyboard", "dark"]): im.crop((i * 1080, 0, i * 1080 + 1080, 1920)).save(out / f"screenshot_{i + 1}_{n}.png")
im.crop((0, 2000, 1024, 2500)).save(out / "feature_graphic_1024x500.png")
im.crop((1100, 2000, 1612, 2512)).save(out / "icon_512.png")
im.crop((1100, 2000, 1612, 2512)).resize((256, 256), Image.LANCZOS).save(docs / "icon.png")
