"""Writes a made-up course of at least the final size, to measure loading, memory, and scrolling. See docs/SCALE.md.

    python tools/content/synthetic_course.py [target directory]

The real content comes first and stays unchanged. The rest are copies of it with new IDs, so the files are
valid but teach nothing. The default target is app/build/synthetic/assets, which only the "benchmark" build
type reads. Never copy the result into app/src/main/assets.
"""

import copy
import json
import re
import shutil
import sys
from pathlib import Path

REAL = Path("app/src/main/assets/content")
TARGET = Path("app/build/synthetic/assets")

# The totals of docs/COURSE_MAP.md: units and lessons for each level after the real lessons.
LEVELS = [("A1", 8, 31), ("A2", 12, 45), ("B1", 20, 77), ("B2", 24, 96)]
NEW_ITEMS_PER_LESSON = 16
LISTS = ("lessons", "vocabulary", "phrases", "sentences", "grammarNotes", "dialogues", "exercises")


class Template:
    """The real content, from which every made-up lesson is copied."""

    def __init__(self):
        self.manifest = json.loads((REAL / "manifest.json").read_text(encoding="utf-8"))
        self.items, self.section, self.lessons = {}, {}, []
        for name in self.manifest["files"]:
            content = json.loads((REAL / name).read_text(encoding="utf-8"))
            for section in LISTS:
                for item in content.get(section, []):
                    self.items[item["id"]] = item
                    self.section[item["id"]] = section
            self.lessons += content.get("lessons", [])
        self.words = [item for item in self.items.values() if self.section[item["id"]] == "vocabulary"]
        self.topics = [topic["id"] for topic in self.manifest["topics"]]

    def closure(self, ids):
        """The items and everything they refer to, except for other lessons."""
        found, queue = [], list(ids)
        while queue:
            current = queue.pop(0)
            if current in found:
                continue
            found.append(current)
            text = json.dumps(self.items[current])
            queue += [i for i in re.findall(r'"([a-z]+\.[a-z0-9-]+)"', text)
                      if i in self.items and self.section[i] == "sentences"]
        return found


def renamed(item, ids, suffix):
    """A copy in which every ID from [ids] has the suffix."""
    text = json.dumps(item, ensure_ascii=False)
    return json.loads(re.sub(r'"([a-z]+\.[a-z0-9-]+)"',
                             lambda m: f'"{m[1]}{suffix}"' if m[1] in ids else m[0], text))


def make_lesson(template, number, level):
    source = template.lessons[number % len(template.lessons)]
    suffix = f"-s{number:03}"
    ids = template.closure(source["newItems"] + source["exercises"])
    lesson = copy.deepcopy(source)

    missing = NEW_ITEMS_PER_LESSON - sum(i.split(".")[0] in ("word", "phrase") for i in source["newItems"])
    extra = [w for w in template.words[number * 7 % 60:] if w["id"] not in ids][:max(missing, 0)]
    examples = {word["id"]: word["examples"][:1] for word in extra}
    lesson["newItems"] = lesson["newItems"] + [word["id"] for word in extra]
    ids = list(dict.fromkeys(ids + [i for word in extra for i in (word["id"], *examples[word["id"]])]))

    own = set(ids) | {source["id"]}
    result = {section: [] for section in LISTS}
    for item_id in ids:
        item = template.items[item_id]
        if item_id in examples:
            item = {**item, "examples": examples[item_id]}
        result[template.section[item_id]].append(renamed(item, own, suffix))
    lesson = renamed(lesson, own, suffix)
    lesson["titlePl"] = f"{source['titlePl']} ({number})"
    for start in range(0, len(extra) - 2, 5):
        items = [word["id"] + suffix for word in extra[start:start + 5]]
        if len(items) >= 3 and len({word["pl"] for word in extra[start:start + 5]}) == len(items):
            exercise = {"id": f"exercise.extra-{start}{suffix}", "cefr": level, "topics": source["topics"],
                        "skill": "vocabulary", "practises": items,
                        "payload": {"type": "matching", "itemIds": items}}
            result["exercises"].append(exercise)
            lesson["exercises"].append(exercise["id"])
    result["lessons"].append(lesson)
    for section in LISTS:
        for item in result[section]:
            item["cefr"] = level
    return result


def spoken(content):
    for section in ("vocabulary", "phrases", "sentences"):
        yield from content.get(section, [])
    for dialogue in content.get("dialogues", []):
        yield from dialogue["lines"]


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    target = Path(sys.argv[1]) if len(sys.argv) > 1 else TARGET
    shutil.rmtree(target, ignore_errors=True)
    shutil.copytree(REAL, target / "content")

    template = Template()
    manifest = template.manifest
    clips = json.loads((REAL / "audio.json").read_text(encoding="utf-8"))["audioClips"]
    real_clips = list(clips)
    number = len(template.lessons)

    def add_clip(name, es):
        source = real_clips[len(clips) % len(real_clips)]
        file = f"content/audio/{name}.ogg"
        shutil.copyfile(target / source["file"], target / file)
        clips.append({**source, "id": f"audio.{name}", "file": file, "es": es})
        return {"type": "bundled", "clipId": f"audio.{name}"}

    for level, unit_count, lesson_count in LEVELS:
        for unit in range(unit_count):
            size = lesson_count * (unit + 1) // unit_count - lesson_count * unit // unit_count
            content = {section: [] for section in LISTS}
            for _ in range(size):
                for section, items in make_lesson(template, number, level).items():
                    content[section] += items
                number += 1
            slug = f"{level.lower()}-{unit + 1:02}"
            for position, item in enumerate(spoken(content)):
                item["audio"] = add_clip(f"synthetic-{slug}-{position}", item["es"])
            choices = [e["id"] for e in content["exercises"]
                       if e["payload"]["type"] in ("multiple-choice", "listening")]
            content["placement"] = choices[:6]
            content["units"] = [{"id": f"unit.{slug}", "titlePl": f"Dział próbny {unit + 1}", "cefr": level,
                                 "lessons": [lesson["id"] for lesson in content["lessons"]]}]
            (target / "content" / f"{slug}.json").write_text(
                json.dumps({"schemaVersion": 1, **content}, ensure_ascii=False, indent=2), encoding="utf-8")
            manifest["files"].append(f"{slug}.json")

    clip_lines = ",\n".join("    " + json.dumps(clip, ensure_ascii=False) for clip in clips)
    (target / "content/audio.json").write_text(
        f'{{\n  "schemaVersion": 1,\n  "audioClips": [\n{clip_lines}\n  ]\n}}\n', encoding="utf-8")
    (target / "content/manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")

    files = list((target / "content").glob("*.json"))
    audio = list((target / "content/audio").iterdir())
    print(f"{target}: {number} lessons, {len(manifest['files']) - 1} content files, {len(clips)} clips; "
          f"{sum(f.stat().st_size for f in files) / 1e6:.1f} MB of JSON, "
          f"{sum(f.stat().st_size for f in audio) / 1e6:.1f} MB of audio")


if __name__ == "__main__":
    main()
