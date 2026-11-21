#!/usr/bin/env python3
"""Imports exercise demo clips (e.g. a MoveKit pack) into both apps.

1. Suggest a mapping from RepWise's exercises to the pack's clips (review it by hand!):
       python3 shared/media/import_clips.py suggest /path/to/unzipped/pack > shared/media/clip_map.json
2. Copy (and optionally shrink) the mapped clips into Android res/raw and iOS App/Resources/ExerciseMedia:
       python3 shared/media/import_clips.py install /path/to/unzipped/pack [--shrink]

File names in the apps: ex_<exercise name in lower case with underscores>.mp4 (see exerciseClipName in both apps).
The licence allows use inside the app but NOT redistributing the raw files: keep them in private repos only.
"""
import difflib
import json
import os
import re
import shutil
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "../.."))
IOS = os.environ.get("REPWISE_IOS", os.path.abspath(os.path.join(ROOT, "../RepWise-iOS")))
ANDROID_RAW = os.path.join(ROOT, "app/src/main/res/raw")
IOS_MEDIA = os.path.join(IOS, "App/Resources/ExerciseMedia")
MAP = os.path.join(HERE, "clip_map.json")


def our_exercises():
    src = open(os.path.join(ROOT, "app/src/main/java/com/repwise/app/engine/ExerciseCatalog.kt"), encoding="utf-8").read()
    return re.findall(r'^\s+"([^"]+)" to ', src, re.M)


def clip_name(english):
    return "ex_" + "_".join(p for p in re.split(r"[^a-z0-9]+", english.lower()) if p)


def pack_clips(pack):
    """slug → path of every .mp4 in the pack, plus display names from any metadata JSON found."""
    clips, names = {}, {}
    for dirpath, _, files in os.walk(pack):
        for f in files:
            path = os.path.join(dirpath, f)
            if f.lower().endswith(".mp4"):
                clips[os.path.splitext(f)[0]] = path
            elif f.lower().endswith(".json"):
                try:
                    data = json.load(open(path, encoding="utf-8"))
                except Exception:
                    continue
                rows = data if isinstance(data, list) else data.get("exercises", [data]) if isinstance(data, dict) else []
                for r in rows:
                    if isinstance(r, dict) and r.get("slug") and r.get("name"):
                        names[r["slug"]] = r["name"]
    return clips, names


def norm(s):
    s = s.lower().replace("-", " ").replace("_", " ")
    return re.sub(r"\s+", " ", re.sub(r"[^a-z0-9 ]", "", s)).strip()


def suggest(pack):
    clips, names = pack_clips(pack)
    labels = {slug: norm(names.get(slug, slug)) for slug in clips}
    out = {}
    for ex in our_exercises():
        best = difflib.get_close_matches(norm(ex), list(labels.values()), n=1, cutoff=0.55)
        slug = next((s for s, l in labels.items() if best and l == best[0]), None)
        out[ex] = slug  # null = no match found, pick one by hand or leave empty (text-only how-to)
    json.dump(out, sys.stdout, indent=2)
    print()
    missing = [k for k, v in out.items() if not v]
    print(f"# matched {len(out) - len(missing)}/{len(out)}; check every line before installing", file=sys.stderr)


def install(pack, shrink):
    mapping = json.load(open(MAP, encoding="utf-8"))
    clips, _ = pack_clips(pack)
    os.makedirs(ANDROID_RAW, exist_ok=True)
    os.makedirs(IOS_MEDIA, exist_ok=True)
    total = 0
    for ex, slug in mapping.items():
        if not slug:
            continue
        src = clips.get(slug)
        if not src:
            print(f"missing clip for {ex}: {slug}", file=sys.stderr)
            continue
        dst_name = clip_name(ex) + ".mp4"
        tmp = src
        if shrink:
            tmp = os.path.join("/tmp", dst_name)
            # 540p, H.264, no audio, faststart: small and plays everywhere.
            subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", src, "-vf", "scale=-2:540", "-an",
                            "-c:v", "libx264", "-preset", "veryfast", "-crf", "28", "-movflags", "+faststart", tmp], check=True)
        for d in (ANDROID_RAW, IOS_MEDIA):
            shutil.copyfile(tmp, os.path.join(d, dst_name))
        total += os.path.getsize(tmp)
    print(f"installed clips: {total / 1e6:.1f} MB per app")


if __name__ == "__main__":
    if len(sys.argv) < 3 or sys.argv[1] not in ("suggest", "install"):
        print(__doc__)
        sys.exit(1)
    if sys.argv[1] == "suggest":
        suggest(sys.argv[2])
    else:
        install(sys.argv[2], "--shrink" in sys.argv)
