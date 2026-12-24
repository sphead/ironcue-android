#!/usr/bin/env python3
"""The extra built-in exercises (added in the ~200-exercise update), with our own how-tos in English,
French and Spanish. Single source of truth for both apps.

    python3 shared/exercises/build.py   # validate, then generate:
      - Android  engine/ExerciseCatalogMore.kt
      - iOS      Sources/RepWiseCore/ExerciseCatalogMore.swift
      - adds the names / how-to texts to shared/i18n/fr.json and es.json (existing translations are kept)

Entry format:
  E(name, muscle, equipType, gear, compound, pattern, loadFactor, stress, fr, es, oldPictureId (not used), setup, [3 cues], mistake)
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
TIMED = ["Plank", "Side Plank", "Dumbbell Farmer's Walk", "Wall Sit", "Dead Hang", "Hollow Hold"]
SINGLE_PICTURE = TIMED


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
    for part in ("part1", "part2", "part3", "part4", "part5"):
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


JOIN = [("v ups", "vup"), ("v up", "vup"), ("pull ups", "pullup"), ("pull up", "pullup"), ("push ups", "pushup"), ("push up", "pushup"), ("chin ups", "chinup"), ("chin up", "chinup"),
        ("sit ups", "situp"), ("sit up", "situp"), ("step ups", "stepup"), ("step up", "stepup"), ("get ups", "getup"), ("get up", "getup"),
        ("skullcrusher", "skull crusher"), ("pulldowns", "pulldown"), ("pull down", "pulldown"), ("push down", "pushdown"), ("bent over", "bentover"),
        ("one arm", "single arm"), ("one leg", "single leg")]
DROP = {"the", "with", "a", "on", "version"}


def key(name):
    """Same as CsvImport.key in both apps: words in any order, no plurals."""
    import re
    n = " " + re.sub(r"[^a-z0-9]+", " ", name.lower().replace("'", "")).strip() + " "
    for a, b in JOIN:
        n = n.replace(f" {a} ", f" {b} ")
    w = {x[:-1] if len(x) > 3 and x.endswith("s") and not x.endswith("ss") else x for x in n.split()}
    return " ".join(sorted(w - DROP))


def gen_aliases(names):
    ns = {}
    exec(open(os.path.join(HERE, "aliases.py"), encoding="utf-8").read(), ns)
    keys = {}
    for n in names:
        k = key(n)
        if k in keys: raise SystemExit(f"same words: {n} and {keys[k]}")
        keys[k] = n
    out = {}
    for ours, others in ns["A"].items():
        if ours and ours not in names: raise SystemExit(f"alias for unknown exercise {ours}")
        for o in others:
            k = key(o)
            if keys.get(k) == ours or out.get(k) == ours: continue
            if k in keys: raise SystemExit(f"alias {o!r} is already {keys[k]}, not {ours}")
            if k in out: raise SystemExit(f"alias {o!r} twice: {out[k]!r} and {ours!r}")
            out[k] = ours
    j = [(a, b) for a, b in JOIN]
    head = "GENERATED by shared/exercises/build.py from aliases.py."
    kt = ["package com.repwise.app.engine", "", f"// {head}", "", "/** Other common names for our exercises (import). Empty = we don't have it. */", "internal object ExerciseAliases {",
          "    val join: List<Pair<String, String>> = listOf(" + ", ".join(f"{q(a)} to {q(b)}" for a, b in j) + ")",
          "    val drop: Set<String> = setOf(" + ", ".join(q(x) for x in sorted(DROP)) + ")", "    val byKey: Map<String, String> = mapOf("]
    kt += [f"        {q(k)} to {q(v)}," for k, v in sorted(out.items())] + ["    )", "}", ""]
    open(os.path.join(ANDROID, "engine/ExerciseAliases.kt"), "w", encoding="utf-8").write("\n".join(kt))
    sw = [f"// {head}", "", "/// Other common names for our exercises (import). Empty = we don't have it.", "enum ExerciseAliases {",
          "    static let join: [(String, String)] = [" + ", ".join(f"({q(a)}, {q(b)})" for a, b in j) + "]",
          "    static let drop: Set<String> = [" + ", ".join(q(x) for x in sorted(DROP)) + "]", "    static let byKey: [String: String] = ["]
    sw += [f"        {q(k)}: {q(v)}," for k, v in sorted(out.items())] + ["    ]", "}", ""]
    open(os.path.join(IOS, "Sources/RepWiseCore/ExerciseAliases.swift"), "w", encoding="utf-8").write("\n".join(sw))
    print(len(out), "other names")
    return keys, out


def howtos():
    """English how-tos for shared/howto.py: name -> (setup, [cues], mistake)."""
    return {r["name"]: (r["setup"][0], [c[0] for c in r["cues"]], r["mistake"][0]) for r in MORE}


if __name__ == "__main__":
    validate(MORE)
    gen_kotlin(MORE)
    gen_swift(MORE)
    update_translations(MORE)
    import re
    cat = open(os.path.join(ANDROID, "engine/ExerciseCatalog.kt"), encoding="utf-8").read()
    gen_aliases([*re.findall(r'"([^"]+)" to e\(', cat), *(r["name"] for r in MORE)])
    print(f"{len(MORE)} extra exercises")
