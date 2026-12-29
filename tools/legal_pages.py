"""Writes docs/privacy.html and docs/terms.html from the text inside the app, so the two can never differ."""
import html, pathlib, re
root = pathlib.Path(__file__).resolve().parent.parent
src = (root / "app/src/main/java/com/commakin/grammarchecker/spellcheck/Legal.kt").read_text()
def text(name): return re.search(rf'const val {name} = """\n(.*?)\n"""', src, re.S)[1]
if __name__ == "__main__":
    for name, title, file in [("PRIVACY", "Privacy Policy", "privacy"), ("TERMS", "Terms of Service", "terms")]:
        body = "\n".join(f"<h2>{html.escape(p[2:])}</h2>" if p.startswith("# ") else f"<p>{html.escape(p)}</p>" for p in text(name).split("\n\n"))
        (root / f"docs/{file}.html").write_text(f'<!doctype html>\n<html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">\n<title>{title} - Commakin</title><link rel="icon" href="icon.png"><link rel="stylesheet" href="style.css">\n<main class="text"><p><a href="./">Commakin</a></p><h1>{title}</h1>\n{body}\n</main></html>\n')
