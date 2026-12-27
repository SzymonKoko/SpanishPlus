"""Generates the bundled clips for every Spanish text in the content files. See docs/AUDIO.md.

Usage, from the repository root, with Piper installed and the voice downloaded:

    python tools/audio/generate_clips.py path/to/es_ES-davefx-medium.onnx [--all] [--dry-run]

Only texts without a matching clip are generated, so a corrected text gets a new clip and the others stay.
Needs ffmpeg with libopus on the PATH. Nothing is sent over the network.
"""

import argparse
import json
import re
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from piper_tts import PiperVoice

CONTENT = Path("app/src/main/assets/content")
CLIP_LIST = "audio.json"
ATTRIBUTION = "Piper, głos davefx (es-ES), dane głosu: OHF-Voice/voice-datasets"
LICENSE = "CC0-1.0"
AUDIO_FIELD = re.compile(r'"audio": \{[^}]*\}')
SILENCE_SECONDS = 0.15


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


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("model")
    parser.add_argument("--all", action="store_true", help="also replace clips that still match")
    parser.add_argument("--dry-run", action="store_true", help="print the pronunciation and write nothing")
    options = parser.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")

    voice = PiperVoice.load(options.model)
    manifest = json.loads((CONTENT / "manifest.json").read_text(encoding="utf-8"))
    files = [CONTENT / name for name in manifest["files"] if name != CLIP_LIST]
    contents = {path: path.read_text(encoding="utf-8") for path in files}

    # The same text shares one clip, named after the first place where it occurs.
    names = {}
    for text in contents.values():
        for name, es in spoken_texts(json.loads(text)):
            names.setdefault(es, name)

    if options.dry_run:
        for es in names:
            sounds = " | ".join("".join(sentence) for sentence in voice.phonemize(for_voice(es)))
            print(f"{es}\t{sounds}")
        return

    clip_list = CONTENT / CLIP_LIST
    old = json.loads(clip_list.read_text(encoding="utf-8"))["audioClips"] if clip_list.exists() else []
    current = {clip["id"]: clip["es"] for clip in old}
    directory = CONTENT / "audio"
    directory.mkdir(exist_ok=True)
    clips = [
        {"id": f"audio.{name}", "file": f"content/audio/{name}.ogg", "es": es, "origin": "synthetic",
         "attribution": ATTRIBUTION, "license": LICENSE}
        for es, name in names.items()
    ]
    todo = [clip for clip in clips if options.all or current.get(clip["id"]) != clip["es"]]
    with ThreadPoolExecutor(4) as pool:
        list(pool.map(lambda clip: synthesize(voice, clip["es"], CONTENT.parent / clip["file"]), todo))

    for path, text in contents.items():
        audio = iter([names[es] for _, es in spoken_texts(json.loads(text))])
        text = AUDIO_FIELD.sub(
            lambda _: f'"audio": {{ "type": "bundled", "clipId": "audio.{next(audio)}" }}', text)
        assert next(audio, None) is None, f"{path.name}: an item has no audio field"
        path.write_text(text, encoding="utf-8", newline="\n")
    lines = ",\n".join("    " + json.dumps(clip, ensure_ascii=False) for clip in clips)
    clip_list.write_text(f'{{\n  "schemaVersion": 1,\n  "audioClips": [\n{lines}\n  ]\n}}\n',
                         encoding="utf-8", newline="\n")

    unused = {path.name for path in directory.glob("*.ogg")} - {f"{name}.ogg" for name in names.values()}
    print(f"{len(clips)} clips, {len(todo)} generated, no longer used: {sorted(unused) or 'none'}")


if __name__ == "__main__":
    main()
