#!/usr/bin/env python3
"""The extra built-in exercises (added in the ~200-exercise update), with our own how-tos in English,
French and Spanish. Single source of truth for both apps.

    python3 shared/exercises/build.py   # validate, then generate:
      - Android  engine/ExerciseCatalogMore.kt
      - iOS      Sources/RepWiseCore/ExerciseCatalogMore.swift
      - adds the names / how-to texts to shared/i18n/fr.json and es.json (existing translations are kept)
      - adds the RepDB picture ids to shared/exercise-images.json (and the iOS copy)

Entry format:
  E(name, muscle, equipType, gear, compound, pattern, loadFactor, stress, fr, es, repdbId, setup, [3 cues], mistake)
  - loadFactor: relative to the pattern's reference lift (see ExerciseCatalog.kt); None = bodyweight.
  - stress: joint letters S shoulder, E elbow, W wrist, L lower back, H hip, K knee.
  - text fields are "English|French|Spanish".
Timed exercises (logged in seconds, no weight) are listed in TIMED.
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
ANDROID = os.path.join(ROOT, "app/src/main/java/com/repwise/app")
IOS = os.environ.get("REPWISE_IOS", os.path.abspath(os.path.join(ROOT, "..", "ironcue-ios")))

MUSCLES = ["CHEST", "BACK", "QUADS", "HAMSTRINGS", "GLUTES", "SHOULDERS", "BICEPS", "TRICEPS", "CORE", "CALVES"]
EQUIP = ["BARBELL", "DUMBBELL", "MACHINE", "CABLE", "BODYWEIGHT"]
GEAR = ["barbell", "ez_bar", "dumbbell", "kettlebell", "machine", "smith", "cable", "bodyweight", "band"]
PATTERNS = ["HORIZONTAL_PUSH", "VERTICAL_PUSH", "FLY", "HORIZONTAL_PULL", "VERTICAL_PULL", "SQUAT", "LUNGE", "HINGE", "HIP_THRUST",
            "GLUTE_ISO", "KNEE_EXTENSION", "KNEE_FLEXION", "LATERAL_RAISE", "REAR_DELT", "CURL", "TRICEPS", "CORE_FLEXION",
            "CORE_STABILITY", "CALF_RAISE", "SHRUG", "ADDUCTION", "FRONT_RAISE"]
JOINTS = {"S": "SHOULDER", "E": "ELBOW", "W": "WRIST", "L": "LOWER_BACK", "H": "HIP", "K": "KNEE"}
# Which EquipType each gear may use (EquipType drives the coach's loading rules; gear drives the filters).
GEAR_EQUIP = {"barbell": {"BARBELL"}, "ez_bar": {"BARBELL"}, "dumbbell": {"DUMBBELL"}, "kettlebell": {"DUMBBELL"},
              "machine": {"MACHINE", "CABLE", "BODYWEIGHT"}, "smith": {"MACHINE"}, "cable": {"CABLE"},
              "bodyweight": {"BODYWEIGHT"}, "band": {"BODYWEIGHT"}}
INCREMENT = {"barbell": 2.5, "ez_bar": 2.5, "dumbbell": 2.0, "kettlebell": 4.0, "machine": 2.5, "smith": 2.5, "cable": 2.5,
             "bodyweight": 2.5, "band": 2.5}
TIMED = ["Plank", "Side Plank", "Dumbbell Farmer's Walk"]
SINGLE_PICTURE = ["Plank", "Side Plank", "Dumbbell Farmer's Walk"]


def tri(s):
    parts = s.split("|")
    if len(parts) != 3 or not all(p.strip() for p in parts):
        raise SystemExit(f"text needs English|French|Spanish: {s!r}")
    return tuple(p.strip() for p in parts)


def E(name, muscle, equip, gear, compound, pattern, lf, stress, fr, es, rid, setup, cues, mistake):
    return dict(name=name, muscle=muscle, equip=equip, gear=gear, compound=bool(compound), pattern=pattern, lf=lf,
                stress=[JOINTS[c] for c in stress], fr=fr, es=es, rid=rid, setup=tri(setup), cues=[tri(c) for c in cues],
                mistake=tri(mistake), timed=name in TIMED)


def load():
    rows = []
    for part in ("part1", "part2", "part3", "part4"):
        ns = {"E": E}
        exec(open(os.path.join(HERE, part + ".py"), encoding="utf-8").read(), ns)
        rows += ns["R"]
    return rows


MORE = load()


def validate(rows):
    errs = []
    names = [r["name"] for r in rows]
    if len(names) != len(set(n.lower() for n in names)):
        errs.append("duplicate names")
    # The original 49 must not be repeated here.
    cat = open(os.path.join(ANDROID, "engine/ExerciseCatalog.kt"), encoding="utf-8").read()
    for n in names:
        if f'"{n}" to e(' in cat:
            errs.append(f"{n}: already in the original catalog")
    for lang in ("fr", "es"):
        seen = {}
        for r in rows:
            seen.setdefault(r[lang].lower(), []).append(r["name"])
        errs += [f"{lang} name used twice: {k} {v}" for k, v in seen.items() if len(v) > 1]
    for r in rows:
        n = r["name"]
        if r["muscle"] not in MUSCLES: errs.append(f"{n}: muscle {r['muscle']}")
        if r["equip"] not in EQUIP: errs.append(f"{n}: equip {r['equip']}")
        if r["gear"] not in GEAR: errs.append(f"{n}: gear {r['gear']}")
        elif r["equip"] not in GEAR_EQUIP[r["gear"]]: errs.append(f"{n}: equip {r['equip']} vs gear {r['gear']}")
        if r["pattern"] not in PATTERNS: errs.append(f"{n}: pattern {r['pattern']}")
        if r["equip"] == "BODYWEIGHT" and r["lf"] is not None: errs.append(f"{n}: bodyweight needs loadFactor None")
        if r["lf"] is not None and not (0.05 <= r["lf"] <= 4.0): errs.append(f"{n}: loadFactor {r['lf']}")
        if r["timed"] and r["lf"] is not None: errs.append(f"{n}: timed exercises carry no weight")
        if len(r["cues"]) != 3: errs.append(f"{n}: needs 3 cues")
        if len(n) > 40: errs.append(f"{n}: name too long")
        for t in [r["setup"], r["mistake"], *r["cues"]]:
            for s in t:
                if '"' in s or "\\" in s or "$" in s: errs.append(f"{n}: unsafe character in {s!r}")
    missing = [n for n in TIMED + SINGLE_PICTURE if n not in names]
    if missing: errs.append(f"unknown names in TIMED/SINGLE_PICTURE: {missing}")
    if errs:
        raise SystemExit("\n".join(errs))


def q(s):
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"') + '"'


def camel(s):
    a = s.lower().split("_")
    return a[0] + "".join(x.capitalize() for x in a[1:])


def gen_kotlin(rows):
    out = ["package com.repwise.app.engine", "",
           "// GENERATED by shared/exercises/build.py. Edit shared/exercises/part*.py instead.", "",
           "import com.repwise.app.model.EquipType", "import com.repwise.app.model.Gear", "import com.repwise.app.model.Joint",
           "import com.repwise.app.model.Muscle", "import com.repwise.app.model.Pattern", "",
           "/** One of the extra built-in exercises: library data plus coaching metadata. */",
           "internal data class MoreExercise(",
           "    val name: String, val muscle: Muscle, val equipType: EquipType, val gear: Gear, val compound: Boolean,",
           "    val incrementKg: Double, val entry: CatalogEntry,", ")", "",
           "internal object ExerciseCatalogMore {",
           "    private fun x(n: String, m: Muscle, t: EquipType, g: Gear, c: Boolean, inc: Double, p: Pattern, f: Double?, vararg j: Joint) =",
           "        MoreExercise(n, m, t, g, c, inc, CatalogEntry(p, f, j.toSet()))", "",
           "    val all: List<MoreExercise> = listOf("]
    for r in rows:
        lf = "null" if r["lf"] is None else repr(float(r["lf"]))
        joints = "".join(f", Joint.{j}" for j in r["stress"])
        out.append(f"        x({q(r['name'])}, Muscle.{r['muscle']}, EquipType.{r['equip']}, Gear.{r['gear'].upper()}, "
                   f"{'true' if r['compound'] else 'false'}, {INCREMENT[r['gear']]}, Pattern.{r['pattern']}, {lf}{joints}),")
    out += ["    )", "",
            "    /** Logged in seconds (the reps field holds the seconds) with no weight. */",
            "    val timed: Set<String> = setOf(" + ", ".join(q(n) for n in TIMED) + ")",
            "}", ""]
    open(os.path.join(ANDROID, "engine/ExerciseCatalogMore.kt"), "w", encoding="utf-8").write("\n".join(out))


def gen_swift(rows):
    out = ["// GENERATED by shared/exercises/build.py in the Android repo. Edit shared/exercises/part*.py there.", "",
           "import Foundation", "",
           "/// One of the extra built-in exercises: library data plus coaching metadata.",
           "struct MoreExercise: Sendable {",
           "    let name: String", "    let muscle: Muscle", "    let equipType: EquipType", "    let gear: Gear",
           "    let compound: Bool", "    let incrementKg: Double", "    let entry: CatalogEntry", "}", "",
           "enum ExerciseCatalogMore {",
           "    static let all: [MoreExercise] = ["]
    for r in rows:
        lf = "nil" if r["lf"] is None else repr(float(r["lf"]))
        joints = ", ".join("." + camel(j) for j in r["stress"])
        out.append(f"        MoreExercise(name: {q(r['name'])}, muscle: .{camel(r['muscle'])}, equipType: .{camel(r['equip'])}, "
                   f"gear: .{camel(r['gear'])}, compound: {'true' if r['compound'] else 'false'}, incrementKg: {INCREMENT[r['gear']]}, "
                   f"entry: CatalogEntry(pattern: .{camel(r['pattern'])}, loadFactor: {lf}, stress: [{joints}])),")
    out += ["    ]", "",
            "    /// Logged in seconds (the reps field holds the seconds) with no weight.",
            "    static let timed: Set<String> = [" + ", ".join(q(n) for n in TIMED) + "]",
            "}", ""]
    open(os.path.join(IOS, "Sources/RepWiseCore/ExerciseCatalogMore.swift"), "w", encoding="utf-8").write("\n".join(out))


def update_translations(rows):
    for i, lang in enumerate(("fr", "es")):
        path = os.path.join(ROOT, "shared/i18n", lang + ".json")
        t = json.load(open(path, encoding="utf-8"))
        added = 0
        pairs = []
        for r in rows:
            pairs.append((r["name"], r[lang]))
            for f in [r["setup"], r["mistake"], *r["cues"]]:
                pairs.append((f[0], f[i + 1]))
        for en, tx in pairs:
            if en not in t:
                t[en] = tx
                added += 1
        json.dump(t, open(path, "w", encoding="utf-8"), ensure_ascii=False, indent=1, sort_keys=True)
        open(path, "a", encoding="utf-8").write("\n")
        print(f"{lang}: {added} new phrases")


def update_images(rows):
    for path in [os.path.join(ROOT, "shared/exercise-images.json"), os.path.join(IOS, "scripts/exercise-images.json")]:
        m = json.load(open(path, encoding="utf-8"))
        for r in rows:
            m["images"][r["name"]] = r["rid"]
        m["single"] = sorted(SINGLE_PICTURE)
        json.dump(m, open(path, "w", encoding="utf-8"), ensure_ascii=False, indent=1, sort_keys=False)
        open(path, "a", encoding="utf-8").write("\n")


def howtos():
    """English how-tos for shared/howto.py: name -> (setup, [cues], mistake)."""
    return {r["name"]: (r["setup"][0], [c[0] for c in r["cues"]], r["mistake"][0]) for r in MORE}


if __name__ == "__main__":
    validate(MORE)
    gen_kotlin(MORE)
    gen_swift(MORE)
    update_translations(MORE)
    update_images(MORE)
    print(f"{len(MORE)} extra exercises")
