"""Builds release/Commakin_Store_Listing.pdf: every store field, all images, and the full legal text. Usage: python3 store/listing_pdf.py"""
import html, pathlib, re, subprocess, sys, tempfile
root = pathlib.Path(__file__).resolve().parent.parent
sys.path.insert(0, str(root / "tools"))
from legal_pages import text
md = (root / "store/google_play.md").read_text(); e = html.escape
def part(name): return re.search(rf"## {name}\n\n(.*?)(?=\n\n## |\Z)", md, re.S)[1].strip()
def paras(t): return "".join(f"<h3>{e(p[2:])}</h3>" if p.startswith("# ") else "<p>" + e(p).replace("\n", "<br>") + "</p>" for p in t.split("\n\n"))
rows = "".join(f"<tr><th>{e(a.strip())}</th><td>{e(b.strip())}</td></tr>" for a, b in re.findall(r"^\| ([^|]+) \| ([^|]+) \|$", md, re.M) if a not in ("Field",))
g = (root / "store/graphics"); pics = "".join(f'<img src="{p.as_uri()}">' for p in sorted(g.glob("screenshot_*.png")))
page = f"""<!doctype html><meta charset="utf-8"><title>Commakin store listing</title><style>
@font-face{{font-family:B;src:url({(root/'docs/bricolage.ttf').as_uri()});font-weight:200 800}}@font-face{{font-family:A;src:url({(root/'docs/atkinson.ttf').as_uri()});font-weight:200 800}}
@page{{size:A4;margin:16mm}}body{{font:11pt/1.5 A;color:#17203a;margin:0}}h1,h2,h3{{font-family:B;line-height:1.15;break-after:avoid}}h1{{font-size:28pt;margin:0}}h2{{font-size:17pt;margin:9mm 0 3mm}}h3{{font-size:12pt;margin:4mm 0 1mm}}
p{{margin:0 0 2.5mm}}table{{border-collapse:collapse;width:100%}}th,td{{text-align:left;padding:2mm 3mm 2mm 0;border-bottom:1px solid #d0d6e3;vertical-align:top}}th{{width:46mm}}
.top{{display:flex;gap:8mm;align-items:center}}.top img{{width:26mm;border-radius:6mm}}.shots{{display:grid;grid-template-columns:repeat(4,1fr);gap:4mm}}.shots img,.feature{{width:100%;break-inside:avoid}}.new{{break-before:page}}</style>
<div class="top"><img src="{(g/'icon_512.png').as_uri()}"><div><h1>Commakin: Grammar Checker</h1><b>com.commakin.grammarchecker.spellcheck</b></div></div>
<h2>Store fields</h2><table>{rows}</table><h2>Short description</h2>{paras(part("Short description"))}<h2>Full description</h2>{paras(part("Full description"))}
<h2>Release notes 1.0.0</h2>{paras(part("Release notes 1.0.0"))}
<h2 class="new">Images</h2><img class="feature" src="{(g/'feature_graphic_1024x500.png').as_uri()}"><p></p><div class="shots">{pics}</div>
<h2 class="new">Privacy Policy</h2>{paras(text("PRIVACY"))}<h2 class="new">Terms of Service</h2>{paras(text("TERMS"))}"""
out = root / "release/Commakin_Store_Listing.pdf"; out.parent.mkdir(exist_ok=True)
with tempfile.TemporaryDirectory() as t:
    f = pathlib.Path(t) / "l.html"; f.write_text(page)
    subprocess.run(["/Applications/Google Chrome.app/Contents/MacOS/Google Chrome", "--headless=new", f"--user-data-dir={t}/p", "--allow-file-access-from-files", "--no-pdf-header-footer", f"--print-to-pdf={out}", f.as_uri()], check=True, capture_output=True, timeout=60)
print(out, out.stat().st_size // 1024, "KB")
