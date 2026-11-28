#!/usr/bin/env python3
"""Turns tools/channels.src.json into channels.json (and the copy bundled in the app).

Looks up each Internet Archive item to get a playable MP4 and its exact length, which the
app needs to run channels on a clock like broadcast TV.

    python3 tools/make_channels.py

Source forms in channels.src.json:
  {"ia": "<identifier>"}                           one cartoon: the item's lightest MP4
  {"ia": "<identifier>", "all": true}              every cartoon in a collection item
  {"ia": "<identifier>", "titles": ["A (1942)"]}   just these cartoons from a collection item
  {"url": "http://...", "title": "...", "dur": 412.5}   your own file, as is
Add "prefix": "Popeye: " to put a series name in front of titles.
A channel with "mix": [2, 3] plays every cartoon from those channels.
"""
import json, os, random, re, sys, urllib.parse, urllib.request
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "tools", "channels.src.json")
OUTS = [os.path.join(ROOT, "channels.json"), os.path.join(ROOT, "app", "assets", "channels.json")]
SKIP = re.compile(r"coloriz|redrawn|720p|1080p|hd\b", re.I)


def fetch(identifier):
    with urllib.request.urlopen("https://archive.org/metadata/" + urllib.parse.quote(identifier), timeout=60) as r:
        return json.load(r)


def mp4s(meta):
    """Playable MP4s with a known length, lightest first."""
    out = []
    for f in meta.get("files", []):
        n = f["name"]
        if not n.lower().endswith(".mp4") or not f.get("length"):
            continue
        try:
            dur = float(f["length"])
        except ValueError:
            continue
        out.append((int(f.get("size") or 1 << 40) / max(dur, 1), n, dur))
    return sorted(out)


def url(identifier, name):
    return "https://archive.org/download/%s/%s" % (identifier, urllib.parse.quote(name))


def base_title(name):
    t = re.sub(r"(\.ia)?\.mp4$", "", name)
    t = re.sub(r"\s*\([^)]*,[^)]*\)\s*(?=\()", " ", t)  # "X (Bosko, Honey)(1932)" is the same short as "X (1932)"
    return t.replace("_", " ").replace("-", " ").strip() if "(" not in t else t


def expand(source, meta):
    prefix = source.get("prefix", "")
    if "url" in source:
        return [{"title": source["title"], "url": source["url"], "dur": float(source["dur"])}]
    files = mp4s(meta)
    if not files:
        print("  !! no playable MP4 in", source["ia"], file=sys.stderr)
        return []
    if not source.get("all") and not source.get("titles"):
        _, n, dur = files[0]
        title = source.get("title") or meta.get("metadata", {}).get("title") or source["ia"]
        title = title[0] if isinstance(title, list) else title
        return [{"title": prefix + re.sub(r"\s+", " ", title).strip(), "url": url(source["ia"], n), "dur": dur}]
    best = {}
    for rate, n, dur in files:
        if SKIP.search(n):
            continue
        t = base_title(n)
        if t not in best:
            best[t] = (n, dur)
    wanted = source.get("titles") or sorted(best)
    items = []
    for t in wanted:
        if t not in best:
            print("  !! not found in %s: %s" % (source["ia"], t), file=sys.stderr)
            continue
        n, dur = best[t]
        series = prefix.split(":")[0].strip().lower()
        title = t if series and t.lower().startswith(series) else prefix + t
        items.append({"title": title, "url": url(source["ia"], n), "dur": dur})
    return items


def main():
    spec = json.load(open(SRC))
    ids = sorted({s["ia"] for c in spec["channels"] for s in c.get("sources", []) if "ia" in s})
    print("Looking up %d Internet Archive items..." % len(ids))
    with ThreadPoolExecutor(8) as ex:
        metas = dict(zip(ids, ex.map(fetch, ids)))

    by_number = {}
    for c in spec["channels"]:
        if "sources" in c:
            items = [i for s in c["sources"] for i in expand(s, metas.get(s.get("ia")))]
            random.Random(c["number"]).shuffle(items)  # same order every run
            by_number[c["number"]] = items
    for c in spec["channels"]:
        if "mix" in c:
            items = [i for n in c["mix"] for i in by_number.get(n, [])]
            random.Random(c["number"]).shuffle(items)
            by_number[c["number"]] = items

    epoch = int(datetime.fromisoformat(spec["epoch"].replace("Z", "+00:00")).timestamp())
    out = {"version": 1, "epoch": epoch, "channels": []}
    for c in sorted(spec["channels"], key=lambda c: c["number"]):
        items = by_number[c["number"]]
        out["channels"].append({"number": c["number"], "name": c["name"], "items": items})
        print("  %2d %-18s %3d cartoons, %.1f h loop" % (c["number"], c["name"], len(items),
                                                         sum(i["dur"] for i in items) / 3600))
    text = json.dumps(out, indent=1, ensure_ascii=False)
    for p in OUTS:
        os.makedirs(os.path.dirname(p), exist_ok=True)
        open(p, "w").write(text + "\n")
    print("Wrote", ", ".join(os.path.relpath(p, ROOT) for p in OUTS))


if __name__ == "__main__":
    main()
