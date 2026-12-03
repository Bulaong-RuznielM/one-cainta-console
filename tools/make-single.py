#!/usr/bin/env python3
"""Build the single-file submission version of One Cainta Console.

The instructor requires one .java file. The package tree under src/ stays the
source of truth; this script flattens it into OneCaintaConsole.java so the
submission build can never drift from the reviewed code.

Usage:  python tools/make-single.py
"""

import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "src")
OUT = os.path.join(ROOT, "OneCaintaConsole.java")

ENTRY = "onecainta/Main.java"
ENTRY_CLASS = "OneCaintaConsole"

# Reading order only; Java does not care where a top-level class sits.
SECTIONS = [
    ("ENTRY POINT", ["onecainta/Main.java"]),
    ("ENUMS", [
        "onecainta/model/ConcernCategory.java",
        "onecainta/model/Priority.java",
        "onecainta/model/Status.java",
    ]),
    ("USERS", [
        "onecainta/user/User.java",
        "onecainta/user/Citizen.java",
        "onecainta/user/Admin.java",
    ]),
    ("MODEL", [
        "onecainta/model/Concern.java",
        "onecainta/model/EngineeringConcern.java",
        "onecainta/model/SanitationConcern.java",
        "onecainta/model/EmergencyConcern.java",
        "onecainta/model/GeneralConcern.java",
        "onecainta/model/ConcernFactory.java",
    ]),
    ("UNDO SNAPSHOT", ["onecainta/service/UndoAction.java"]),
    ("SERVICE", ["onecainta/service/ConcernService.java"]),
    ("INPUT HELPER", ["onecainta/ui/InputHelper.java"]),
    ("UI", ["onecainta/ui/ConcernApp.java"]),
]

HEADER = """\
/* ==================================================================
   ONE CAINTA CONSOLE - Citizen Concern Tracker
   Java OOP + Data Structures | Municipality of Cainta, Rizal

   Single-file submission build.  GENERATED - do not edit by hand.
   Source of truth : src/
   Regenerate with : python tools/make-single.py

   Aligned with the research proposal:
     - HashMap<String, Concern>  -> lookup by tracking ID
     - PriorityQueue<Concern>    -> urgency, then submission time, then ID
     - Stack<UndoAction>         -> undo administrative actions
     - ArrayList<Concern>        -> filtering and reports
     - SLA: EMERGENCY 2h, URGENT 24h, ROUTINE 72h
   ================================================================== */
"""

IMPORT_RE = re.compile(r"(?m)^import\s+([\w.]+)\s*;\s*$")
JAVA_IMPORT_RE = re.compile(r"(?m)^import\s+(java\..*);\s*$")
PACKAGE_RE = re.compile(r"(?m)^package\s+[\w.]+\s*;\s*$")
PUBLIC_TYPE_RE = re.compile(r"(?m)^public\s+((?:abstract\s+|final\s+)?(?:class|enum|interface)\s+)")


def read(rel):
    with open(os.path.join(SRC, rel), encoding="utf-8") as fh:
        return fh.read()


def flatten(rel):
    """Return the file's text with package/import lines removed."""
    src = read(rel)
    src = PACKAGE_RE.sub("", src)
    src = IMPORT_RE.sub(
        lambda m: "" if m.group(1).startswith("onecainta.") else m.group(0), src
    )
    if rel == ENTRY:
        src = src.replace("public class Main", "public class " + ENTRY_CLASS)
    else:
        # A .java file may contain only one public top-level type.
        src = PUBLIC_TYPE_RE.sub(r"\1", src)
    return src.strip("\n")


def main():
    imports = set()
    bodies = []

    for title, files in SECTIONS:
        blocks = []
        for rel in files:
            body = flatten(rel)
            for match in JAVA_IMPORT_RE.finditer(body):
                imports.add(match.group(1))
            body = JAVA_IMPORT_RE.sub("", body).strip("\n")
            blocks.append(body)
        if blocks:
            bodies.append(
                "/* ==================== %s ==================== */\n\n%s"
                % (title, "\n\n".join(blocks))
            )

    parts = [HEADER, "\n".join("import %s;" % i for i in sorted(imports)), ""]
    parts.append("\n\n".join(bodies))
    parts.append("")

    text = re.sub(r"\n{3,}", "\n\n", "\n".join(parts))

    with open(OUT, "w", encoding="utf-8", newline="\n") as fh:
        fh.write(text)

    types = re.findall(r"(?m)^(?:public |abstract |final )?(?:class|enum|interface) (\w+)", text)
    print("wrote   :", OUT)
    print("lines   :", text.count("\n") + 1)
    print("types   :", len(types))
    print("public  :", [t for t in types if t == ENTRY_CLASS])


if __name__ == "__main__":
    main()
