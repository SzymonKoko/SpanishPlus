"""Generates the bundled clips for every Spanish text in the content files. See docs/AUDIO.md.

Usage, from the repository root, with Piper installed and the voice downloaded:

    python tools/audio/generate_clips.py path/to/es_ES-davefx-medium.onnx [--all] [--dry-run]

Only texts without a clip are generated: a new text gets a new clip, a corrected one replaces its clip, and
everything else stays as it is, also when the text moves to another lesson. Units with a source in course/ are
built again at the end, so they refer to their new clips. Needs ffmpeg with libopus on the PATH. Nothing is sent over the network.
"""

import argparse
import json
import re
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

sys.path.append(str(Path(__file__).parents[1] / "content"))
import course  # noqa: E402

CONTENT = Path("app/src/main/assets/content")
CLIP_LIST = "audio.json"
ATTRIBUTION = "Piper, głos davefx (es-ES), dane głosu: OHF-Voice/voice-datasets"
LICENSE = "CC0-1.0"
AUDIO_FIELD = re.compile(r'"audio": \{[^}]*\}')
SILENCE_SECONDS = 0.15
# A clip whose loudest moment is below this is broken. The voice reaches about -3 dB.
SILENT_DB = -30


def spoken_texts(content):
    """(clip name, text) for every "audio" field, in the order of the file."""
    for section, items in content.items():
        if section in ("vocabulary", "phrases", "sentences"):
            for item in items:
                yield item["id"].replace(".", "-"), item["es"]
        elif section == "dialogues":
            for item in items:
                for number, line in enumerate(item["lines"], start=1):
                    yield f"{item['id'].replace('.', '-')}-{number}", line["es"]


def for_voice(text):
    """A slot in a phrase becomes a pause or the end. A full stop gives single words a natural ending."""
    text = re.sub(r",?\s*…$", ".", text)
    text = re.sub(r"\s*…\s*", ", ", text)
    return text if text[-1] in ".?!" else text + "."


def synthesize(voice, text, target):
    chunks = list(voice.synthesize(for_voice(text)))
    rate = chunks[0].sample_rate
    silence = b"\0\0" * int(rate * SILENCE_SECONDS)
    pcm = silence + silence.join(chunk.audio_int16_bytes for chunk in chunks) + silence
    subprocess.run(
        ["ffmpeg", "-v", "error", "-y", "-f", "s16le", "-ar", str(rate), "-ac", "1", "-i", "-",
         "-map_metadata", "-1", "-c:a", "libopus", "-b:a", "32k", "-application", "voip", str(target)],
        input=pcm, check=True,
    )


def problem_with(file):
    """Why a clip cannot be used, or None. It is decoded completely, like the phone will do it."""
    result = subprocess.run(["ffmpeg", "-hide_banner", "-i", str(file), "-af", "volumedetect", "-f", "null", "-"],
                            capture_output=True, text=True, encoding="utf-8", errors="replace")
    loudest = re.search(r"max_volume: (-?[\d.]+) dB", result.stderr)
    if result.returncode or not loudest:
        return "cannot be decoded"
    return "is silent" if float(loudest[1]) < SILENT_DB else None


def clip_names(texts, old_clips):
    """Text to clip name for every (preferred name, text). A text keeps the clip it has.

    The same text shares one clip, named after the first place where it occurs.
    """
    wanted = {}
    for name, es in texts:
        wanted.setdefault(es, name)
    existing = {clip["es"]: clip["id"].removeprefix("audio.") for clip in old_clips}
    names = {es: existing[es] for es in wanted if es in existing}
    taken = set(names.values())
    for es, name in wanted.items():
        if es in names:
            continue
        free, number = name, 2
        while free in taken:
            free, number = f"{name}-v{number}", number + 1
        names[es] = free
        taken.add(free)
    return {es: names[es] for es in wanted}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("model")
    parser.add_argument("--all", action="store_true", help="also replace clips that still match")
    parser.add_argument("--dry-run", action="store_true",
                        help="print the pronunciation of the texts without a clip and write nothing")
    options = parser.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")

    from piper_tts import PiperVoice  # Not needed by the tests of this file.

    voice = PiperVoice.load(options.model)
    course.build()
    manifest = json.loads((CONTENT / "manifest.json").read_text(encoding="utf-8"))
    files = [CONTENT / name for name in manifest["files"] if name != CLIP_LIST]
    contents = {path: path.read_text(encoding="utf-8") for path in files}

    clip_list = CONTENT / CLIP_LIST
    old = json.loads(clip_list.read_text(encoding="utf-8"))["audioClips"] if clip_list.exists() else []
    names = clip_names((place for text in contents.values() for place in spoken_texts(json.loads(text))), old)
    current = {clip["es"] for clip in old}
    clips = [
        {"id": f"audio.{name}", "file": f"content/audio/{name}.ogg", "es": es, "origin": "synthetic",
         "attribution": ATTRIBUTION, "license": LICENSE}
        for es, name in names.items()
    ]
    todo = [clip for clip in clips if options.all or clip["es"] not in current]

    if options.dry_run:
        for clip in todo:
            sounds = " | ".join("".join(sentence) for sentence in voice.phonemize(for_voice(clip["es"])))
            print(f"{clip['es']}\t{sounds}")
        return 0

    directory = CONTENT / "audio"
    directory.mkdir(exist_ok=True)
    targets = [CONTENT.parent / clip["file"] for clip in todo]
    with ThreadPoolExecutor(4) as pool:
        list(pool.map(lambda job: synthesize(voice, job[0]["es"], job[1]), zip(todo, targets)))
        broken = [f"{file.name} {problem}" for file, problem in zip(targets, pool.map(problem_with, targets)) if problem]

    built = {f"{path.stem}.json" for path in course.SOURCES.glob("*.txt")}
    for path, text in contents.items():
        if path.name in built:
            continue
        audio = iter([names[es] for _, es in spoken_texts(json.loads(text))])
        text = AUDIO_FIELD.sub(
            lambda _: f'"audio": {{ "type": "bundled", "clipId": "audio.{next(audio)}" }}', text)
        assert next(audio, None) is None, f"{path.name}: an item has no audio field"
        path.write_text(text, encoding="utf-8", newline="\n")
    lines = ",\n".join("    " + json.dumps(clip, ensure_ascii=False) for clip in clips)
    clip_list.write_text(f'{{\n  "schemaVersion": 1,\n  "audioClips": [\n{lines}\n  ]\n}}\n',
                         encoding="utf-8", newline="\n")
    course.build()

    unused = {path.name for path in directory.glob("*.ogg")} - {f"{name}.ogg" for name in names.values()}
    print(f"{len(clips)} clips, {len(todo)} generated, no longer used: {sorted(unused) or 'none'}")
    for problem in broken:
        print(f"PROBLEM: {problem}")
    return 1 if broken else 0


if __name__ == "__main__":
    sys.exit(main())
