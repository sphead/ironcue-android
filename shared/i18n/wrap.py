#!/usr/bin/env python3
"""Wraps user-facing string literals in tr("…", args) for Kotlin and Swift sources.

Kotlin:  "Week $w of ${s.weeks}"   ->  tr("Week {0} of {1}", w, s.weeks)
Swift:   "Week \\(w) of \\(s.weeks)" ->  tr("Week {0} of {1}", w, s.weeks)

Usage: wrap.py [--dry] kotlin|swift FILE...
Only literals that look like human text are wrapped; see looks_human() and EXCLUDE_CONTEXT.
"""
import re
import sys

EXCLUDE_CONTEXT = [
    r"\btr\($", r"@\w+\($", r"\bimport\b", r"\bpackage\b", r"Regex\($", r"getString\($", r"putString\($",
    r"getLong\($", r"putLong\($", r"getInt\($", r"putInt\($", r"getBoolean\($", r"putBoolean\($",
    r"getSharedPreferences\($", r"\bhas\(.*$", r"\.contains\($", r"\.startsWith\($", r"\.endsWith\($",
    r"\.hasPrefix\($", r"\.hasSuffix\($", r"\.replace\($", r"\.replacingOccurrences\(of: $", r"with: $",
    r"\.split\($", r"navigate\($", r"composable\($", r"ofPattern\($", r"forName\($", r"named: $",
    r"systemImage: $", r"systemName: $", r"\.custom\($", r"CreateDocument\($", r"Identifier: $",
    r"identifier: $", r"forInfoDictionaryKey: $", r"Font\.custom\($", r"\bcase \.?\w+ = $", r"Log\.\w\($",
    r"getOrDefault\($", r"\bkey = $", r"route = $", r"testTag\($", r"\bdateFormat = $", r"tr\(\s*$",
    r"appendingPathComponent\($", r"\bFile\(.*, $", r"\btype = $", r"putExtra\(.*, $", r"setPackage\($",
    r"\bto \"[^\"]*\" to $",
]
EXCLUDE_CONTEXT_RE = [re.compile(p) for p in EXCLUDE_CONTEXT]

NOT_HUMAN = [
    r"^[a-z0-9_./:\-{}]*$",            # keys, routes, file names, mime types
    r"^[A-Z0-9_]+$",                  # CONSTANTS
    r"^https?://", r"^\w+/\w+$", r"\.(png|csv|json|ttf|mp4|tflite|txt|md)$",
    r"^[%#@*•·\s\d.,:;+\-–—×/()|✓★→↑↓▲▼]*$",   # punctuation / numbers only
    r"^(MMM|yyyy|HH|EEE|dd)",
]
NOT_HUMAN_RE = [re.compile(p) for p in NOT_HUMAN]


def looks_human(text: str) -> bool:
    plain = re.sub(r"\{\d+\}", "", text)
    if len(re.findall(r"[A-Za-zÀ-ÿ]", plain)) < 2:
        return False
    if any(r.search(plain.strip()) for r in NOT_HUMAN_RE):
        return False
    return " " in plain.strip() or plain.strip()[:1].isupper() or "…" in plain


def kotlin_template(body: str):
    """Literal body (between quotes) -> (template, [arg exprs]) or None if it has escapes we don't handle."""
    out, args, i = [], [], 0
    while i < len(body):
        c = body[i]
        if c == "\\":
            out.append(body[i:i + 2]); i += 2; continue
        if c == "$" and i + 1 < len(body):
            if body[i + 1] == "{":
                depth, j = 1, i + 2
                while j < len(body) and depth:
                    if body[j] == "{": depth += 1
                    elif body[j] == "}": depth -= 1
                    j += 1
                args.append(body[i + 2:j - 1]); out.append("{%d}" % (len(args) - 1)); i = j; continue
            m = re.match(r"[A-Za-z_][A-Za-z0-9_]*", body[i + 1:])
            if m:
                args.append(m.group(0)); out.append("{%d}" % (len(args) - 1)); i += 1 + m.end(); continue
        out.append(c); i += 1
    return "".join(out), args


def swift_template(body: str):
    out, args, i = [], [], 0
    while i < len(body):
        c = body[i]
        if c == "\\" and i + 1 < len(body) and body[i + 1] == "(":
            depth, j = 1, i + 2
            while j < len(body) and depth:
                if body[j] == "(": depth += 1
                elif body[j] == ")": depth -= 1
                elif body[j] == '"':  # nested string literal inside interpolation: skip it
                    k = j + 1
                    while k < len(body) and body[k] != '"':
                        k += 2 if body[k] == "\\" else 1
                    j = k
                j += 1
            args.append(body[i + 2:j - 1]); out.append("{%d}" % (len(args) - 1)); i = j; continue
        if c == "\\":
            out.append(body[i:i + 2]); i += 2; continue
        out.append(c); i += 1
    return "".join(out), args


def scan(src: str, lang: str):
    """Yields (start, end, body) for every single-line "..." literal outside comments / raw / multi-line strings."""
    i, n = 0, len(src)
    while i < n:
        if src.startswith("//", i):
            i = src.find("\n", i); i = n if i < 0 else i; continue
        if src.startswith("/*", i):
            j = src.find("*/", i + 2); i = n if j < 0 else j + 2; continue
        if src.startswith('"""', i):
            j = src.find('"""', i + 3); i = n if j < 0 else j + 3; continue
        if src[i] == "#" and lang == "swift" and src.startswith('#"', i):
            j = src.find('"#', i + 2); i = n if j < 0 else j + 2; continue
        if lang == "kotlin" and src[i] == "'":
            m = re.match(r"'(\\.|[^'\\])'", src[i:i + 4])
            if m:
                i += m.end(); continue
        if src[i] == '"':
            j, depth = i + 1, 0
            while j < n:
                ch = src[j]
                if ch == "\\":
                    if lang == "swift" and j + 1 < n and src[j + 1] == "(":
                        depth += 1; j += 2; continue
                    j += 2; continue
                if lang == "kotlin" and ch == "$" and j + 1 < n and src[j + 1] == "{":
                    depth += 1; j += 2; continue
                if depth and ((lang == "swift" and ch == "(") or (lang == "kotlin" and ch == "{")):
                    depth += 1; j += 1; continue
                if depth and ((lang == "swift" and ch == ")") or (lang == "kotlin" and ch == "}")):
                    depth -= 1; j += 1; continue
                if depth and ch == '"':  # nested literal inside interpolation
                    k = j + 1
                    while k < n and src[k] != '"':
                        k += 2 if src[k] == "\\" else 1
                    j = k + 1; continue
                if ch == '"' and not depth:
                    break
                if ch == "\n":
                    break
                j += 1
            if j < n and src[j] == '"':
                yield i, j + 1, src[i + 1:j]
                i = j + 1; continue
        i += 1


def process(path: str, lang: str, dry: bool):
    src = open(path, encoding="utf-8").read()
    edits, found = [], []
    for start, end, body in scan(src, lang):
        line_start = src.rfind("\n", 0, start) + 1
        before = src[line_start:start]
        if any(r.search(before) for r in EXCLUDE_CONTEXT_RE):
            continue
        line = src[line_start:src.find("\n", start) if src.find("\n", start) >= 0 else len(src)]
        if '" to "' in line or '", "' in line and line.strip().startswith('("'):  # lookup tables
            continue
        tmpl, args = (kotlin_template if lang == "kotlin" else swift_template)(body)
        if not looks_human(tmpl):
            continue
        if lang == "kotlin":
            rep = 'tr("%s"%s)' % (tmpl, "".join(", " + a for a in args))
        else:
            rep = 'tr("%s"%s)' % (tmpl, "".join(", " + a for a in args))
        edits.append((start, end, rep))
        found.append(tmpl)
    if not dry:
        for start, end, rep in reversed(edits):
            src = src[:start] + rep + src[end:]
        open(path, "w", encoding="utf-8").write(src)
    return found


if __name__ == "__main__":
    a = sys.argv[1:]
    dry = a and a[0] == "--dry"
    if dry: a = a[1:]
    lang, files = a[0], a[1:]
    total = 0
    for f in files:
        found = process(f, lang, dry)
        total += len(found)
        if dry:
            for t in found: print(f"{f.split('/')[-1]}: {t}")
    print(f"# {total} literals", file=sys.stderr)
