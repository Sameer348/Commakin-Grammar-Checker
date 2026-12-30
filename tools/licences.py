"""Prints the licence of every Rust library inside the engine, identical texts once. Run in engine/ after a build."""
import collections, json, pathlib, subprocess
meta = json.loads(subprocess.check_output(["cargo", "metadata", "--format-version", "1", "--filter-platform", "aarch64-linux-android"]))
packages = {p["id"]: p for p in meta["packages"]}
nodes = {n["id"]: n for n in meta["resolve"]["nodes"]}
seen, todo = set(), [meta["resolve"]["root"]]
while todo:
    n = todo.pop()
    if n in seen: continue
    seen.add(n)
    todo += [d["pkg"] for d in nodes[n]["deps"] if any(k["kind"] is None for k in d["dep_kinds"])]
texts = collections.defaultdict(list)
for p in sorted((packages[i] for i in seen if i != meta["resolve"]["root"]), key=lambda p: p["name"]):
    files = sorted(f for f in pathlib.Path(p["manifest_path"]).parent.iterdir() if f.is_file() and f.name.upper().startswith(("LICENSE", "LICENCE", "COPYING", "NOTICE", "UNLICENSE")))
    # Where a choice is offered, the MIT text is enough on its own.
    mit = [f for f in files if "MIT" in f.name.upper()]
    body = "\n\n".join(f.read_text(errors="replace").strip() for f in (mit or files)) or f"Licence: {p['license']}"
    texts[body].append(f"{p['name']} {p['version']}")
for body, names in texts.items(): print("# " + ", ".join(names) + "\n\n" + body + "\n")
