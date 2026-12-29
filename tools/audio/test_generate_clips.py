"""Checks which texts get a new clip. Needs neither Piper nor ffmpeg: python tools/audio/test_generate_clips.py"""

import json
import unittest

from generate_clips import CLIP_LIST, CONTENT, clip_names, spoken_texts


def clip(name, es):
    return {"id": f"audio.{name}", "es": es}


class ClipNamesTest(unittest.TestCase):
    def test_a_text_keeps_its_clip_when_an_earlier_lesson_uses_it_too(self):
        names = clip_names([("sentence-new", "Hola."), ("word-hola", "Hola.")], [clip("word-hola", "Hola.")])
        self.assertEqual({"Hola.": "word-hola"}, names)

    def test_a_new_text_is_named_after_the_first_place(self):
        self.assertEqual({"Hola.": "a"}, clip_names([("a", "Hola."), ("b", "Hola.")], []))

    def test_a_corrected_text_replaces_its_clip(self):
        self.assertEqual({"Adiós.": "word-a"}, clip_names([("word-a", "Adiós.")], [clip("word-a", "Adios.")]))

    def test_a_clip_that_another_text_still_uses_is_not_overwritten(self):
        names = clip_names([("word-a", "Adiós."), ("word-b", "Hola.")], [clip("word-a", "Hola.")])
        self.assertEqual({"Adiós.": "word-a-v2", "Hola.": "word-a"}, names)

    def test_the_bundled_content_needs_no_new_clip(self):
        clips = json.loads((CONTENT / CLIP_LIST).read_text(encoding="utf-8"))["audioClips"]
        files = json.loads((CONTENT / "manifest.json").read_text(encoding="utf-8"))["files"]
        texts = [place for name in files for place in spoken_texts(json.loads((CONTENT / name).read_text(encoding="utf-8")))]
        self.assertEqual({c["es"]: c["id"].removeprefix("audio.") for c in clips}, clip_names(texts, clips))


if __name__ == "__main__":
    unittest.main()
