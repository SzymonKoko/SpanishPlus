"""Builds the lesson files from their compact sources and checks the whole course. See docs/AUTHORING.md.

Run from the repository root. Needs only Python 3.11 or newer:

    python tools/content/course.py build            write the content files of all units in course/
    python tools/content/course.py check            look for mistakes; CI runs this too
    python tools/content/course.py release          remember the IDs, so that they can never be removed again
"""

import argparse
import json
import re
import sys
from pathlib import Path

import course_checks as checks
from course_source import LISTS, SourceError, UnitCompiler

CONTENT = Path("app/src/main/assets/content")
SOURCES = Path("course")
LEXICON = Path("tools/content/lexicon.txt")
MAP = Path("docs/COURSE_MAP.md")
RELEASED = Path("app/src/test/resources/released-ids.txt")
CLIP_LIST = "audio.json"

# Written by hand before there was a source format. Everything newer is built from course/.
FIRST_FILES = ("introductions.json", "numbers.json", "verbs.json", "food.json", "objects.json", "questions.json")


def load(path):
    return json.loads(path.read_text(encoding="utf-8"))


def dump(content):
    """One item per line: small files, and a changed item is one changed line."""
    sections = []
    for name, value in content.items():
        if isinstance(value, list) and value and isinstance(value[0], dict):
            lines = ",\n".join("    " + json.dumps(item, ensure_ascii=False) for item in value)
            sections.append(f'  "{name}": [\n{lines}\n  ]')
        elif value != []:
            sections.append(f'  "{name}": {json.dumps(value, ensure_ascii=False)}')
    return "{\n" + ",\n".join(sections) + "\n}\n"


def spoken(content):
    """Everything with an "audio" field: words, phrases, sentences, and dialogue lines."""
    for section in ("vocabulary", "phrases", "sentences"):
        yield from content.get(section, [])
    for dialogue in content.get("dialogues", []):
        yield from dialogue["lines"]


def compile_all():
    """File name to text for every source. A unit can refer to any unit before it in the manifest."""
    manifest = load(CONTENT / "manifest.json")
    sources = {f"{path.stem}.json": path for path in sorted(SOURCES.glob("*.txt"))}
    missing = [name for name in sources if name not in manifest["files"]]
    if missing:
        raise SourceError(f"add {', '.join(missing)} to \"files\" in manifest.json, in path order")
    clips = {clip["es"]: clip["id"] for clip in load(CONTENT / CLIP_LIST)["audioClips"]}
    items, texts = {}, {}
    for name in manifest["files"]:
        if name in sources:
            try:
                content = UnitCompiler(sources[name].read_text(encoding="utf-8"), items).compile()
            except SourceError as error:
                raise SourceError(f"{sources[name]}: {error}") from None
            for item in spoken(content):
                if item["es"] in clips:
                    item["audio"] = {"type": "bundled", "clipId": clips[item["es"]]}
            texts[name] = dump(content)
        else:
            content = load(CONTENT / name)
        for section in LISTS:
            items.update((item["id"], item) for item in content.get(section, []))
    return texts


def build():
    changed = []
    for name, text in compile_all().items():
        path = CONTENT / name
        if not path.exists() or path.read_text(encoding="utf-8") != text:
            path.write_text(text, encoding="utf-8", newline="\n")
            changed.append(name)
    return changed


def all_ids(files):
    return {item["id"] for content in files for section, items in content.items()
            if section in LISTS or section == "units" for item in items}


def released_ids():
    return set(RELEASED.read_text(encoding="utf-8").split()) if RELEASED.exists() else set()


def check():
    problems = [f"{name} differs from its source. Run \"course.py build\"" for name, text in compile_all().items()
                if not (CONTENT / name).exists() or (CONTENT / name).read_text(encoding="utf-8") != text]
    files = [load(CONTENT / name) for name in load(CONTENT / "manifest.json")["files"]]
    course = checks.Course(files)
    lexicon = checks.Lexicon(LEXICON.read_text(encoding="utf-8"))

    planned = re.findall(r"^\| `(unit\.[a-z0-9-]+)`", MAP.read_text(encoding="utf-8"), re.MULTILINE)
    units = [unit["id"] for content in files for unit in content.get("units", [])]
    problems += [f"{unit} is not in {MAP.as_posix()}" for unit in units if unit not in planned]
    if [unit for unit in planned if unit in units] != [unit for unit in units if unit in planned]:
        problems.append(f"the units are not in the order of {MAP.as_posix()}")
    problems += [f"{i} was released and must not disappear" for i in sorted(released_ids() - all_ids(files))]
    problems += lexicon.problems
    problems += [f"lexicon.txt: {i} does not exist" for i in sorted(lexicon.forms.keys() - course.items.keys())]
    # The first 14 lessons show many words with a translation before they teach them. Newer lessons may not.
    first = [lesson["id"] for name in FIRST_FILES for lesson in load(CONTENT / name)["lessons"]]
    problems += checks.taught_twice(course, lexicon) + checks.used_too_early(course, lexicon, skip=first)
    problems += checks.not_practised(course) + checks.outside_lessons(course)
    return problems, course


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser()
    parser.add_argument("command", choices=("build", "check", "release"))
    parser.add_argument("--list-unused", action="store_true", help="name the words that no later lesson uses")
    options = parser.parse_args()
    try:
        if options.command == "build":
            print(f"changed: {', '.join(build()) or 'nothing'}")
            return 0
        problems, course = check()
    except SourceError as error:
        print(f"ERROR: {error}")
        return 1
    if options.command == "release" and not problems:
        ids = released_ids() | all_ids([load(CONTENT / n) for n in load(CONTENT / "manifest.json")["files"]])
        RELEASED.parent.mkdir(parents=True, exist_ok=True)
        RELEASED.write_text("\n".join(sorted(ids)) + "\n", encoding="utf-8", newline="\n")
        print(f"{len(ids)} released IDs")
    unused = checks.never_seen_again(course)
    words = [i for i in course.items if i.startswith("word.")]
    print(f"{len(course.lessons)} lessons, {len(words)} words, "
          f"{sum(i.startswith('phrase.') for i in course.items)} phrases; "
          f"{len(unused)} words are not used after their lesson")
    if options.list_unused:
        print("  " + "\n  ".join(unused))
    for problem in problems:
        print(f"ERROR: {problem}")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
