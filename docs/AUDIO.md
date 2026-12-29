# Listening and speaking

Every Spanish word, phrase, sentence, and dialogue line has a bundled clip, so listening works in airplane mode. The phone's own speech services are optional extras: the app checks for them and no lesson depends on them.

| Part | Where |
|---|---|
| What can be played, and the checks for phone services | `domain/audio/` |
| Player, text-to-speech, and speech recognition of Android | `data/audio/` |
| Play buttons | `ui/audio/PlayButtons.kt` |
| Listening exercise | `ui/lesson/ListeningContent.kt` |
| Speaking practice | `ui/speaking/` |

## Where the clips come from

The clips are **synthetic speech, not recordings of a person**. The settings screen says so and shows the credit.

| | |
|---|---|
| Voice | Piper `es_ES-davefx-medium`, one male voice, Spanish from Spain |
| Voice data | [OHF-Voice/voice-datasets](https://github.com/OHF-Voice/voice-datasets), CC0. According to the model card, the base model (`rdh`) was also trained on CC0 data |
| Model | [rhasspy/piper-voices](https://huggingface.co/rhasspy/piper-voices/tree/main/es/es_ES/davefx/medium), SHA-256 `d2c9224e122321aac3c33343957fff4d0f465226cb74c66b0f520ca3f8c0dd07` |
| Tool | `piper-tts` 1.9.2 (GPL-3.0-or-later). It ran on the developer's computer and is not part of the app |
| Created | From 2026-12-27 to 2026-12-29 with `tools/audio/generate_clips.py`, without sending any text to a server |
| Format | Ogg Opus, mono, 32 kbit/s; 1,385 clips, about 42 minutes and 9.4 MB in total |

The owner chose this source for issue #6. Openly licensed recordings by people (Lingua Libre) covered single words by many speakers but none of the example sentences.

**Not checked by ear.** The pronunciation was checked only as phonetic transcription, for example `θ` in `gracias` and `zumo`. Every clip was decoded, and its length and volume were measured. A Spanish speaker should listen to the clips, and to the shortest words first (`sí`, `no`, `té`, `en`, `ir`, `qué`), because speech synthesis is least reliable there. The Spanish text has not been reviewed by a native speaker either; see [CONTENT_FORMAT.md](CONTENT_FORMAT.md).

### Making clips

A clip stores the text it says in `es`. When a text is corrected, validation fails until the clip is made again:

```powershell
python -m venv C:\piper; C:\piper\Scripts\python.exe -m pip install piper-tts==1.9.2
```

Download `es_ES-davefx-medium.onnx` and `es_ES-davefx-medium.onnx.json` from the model page into one folder. With `ffmpeg` on the PATH, run from the repository root:

```powershell
C:\piper\Scripts\python.exe tools\audio\generate_clips.py C:\piper\es_ES-davefx-medium.onnx
```

Only texts without a clip get one. A clip belongs to its text, so it stays when the text is used in another lesson. `--dry-run` prints the phonetic transcription of the texts without a clip and writes nothing. Every new clip is decoded, and one that is broken or silent is reported. Units with a source in `course/` are built again at the end, so they refer to the new clips. In a phrase with a slot (`Tengo … años`) the slot becomes a short pause.

To replace a clip with a human recording, put the file in its place and set `origin`, `attribution`, and `license` in `audio.json`. The script rewrites that file with its own credits, so it must first learn to keep recordings.

## Playback

- Normal and slower speed (70%). Playing again starts from the beginning.
- One thing plays at a time. The sound stops when the learner leaves the step, when the app goes to the background, on rotation, when headphones are unplugged, and when another app takes the audio, such as a phone call. It never resumes on its own. A short notification only lowers the volume.
- If nothing can be played, a message points to the text.

## Phone voice

Android text-to-speech reads only text that has no clip. All bundled content has clips, so it is only a fallback. The app uses a voice only if it is installed, works offline, and is for `es-ES`; another regional variety would teach a different pronunciation. The settings screen shows what was found, and says that downloading a voice needs a connection.

## Listening exercises

The learner hears an item and answers a question about it. The text and its translation appear after the answer. A learner who cannot listen can show the text first. The answer is then stored as `with-transcript` when it is right, so it completes the lesson but is not evidence of listening.

The placement test can ask listening questions, with the choice "I can't listen now". Such a question is left out of the result, and no other listening question follows.

## Speaking practice

It opens from a started lesson or from its last screen, and only when the learner chooses it. It uses up to eight phrases and example sentences already shown in that lesson. The learner says the Spanish aloud, shows the model, listens, and compares. **Nothing is stored, and it does not affect progress.**

The microphone is an extra on that screen:

| The phone has | What the app does |
|---|---|
| Spanish recognition installed on the device (known from Android 13) | Uses it and says that the voice stays on the phone |
| Another recognition service | Says before use that it may need a connection or a language pack, and may send the voice to its provider |
| None | Hides the microphone button |

- Android asks for the microphone only after the learner taps the button. After a refusal the practice continues without it. Android does not tell the app whether a refusal is permanent, so the screen then offers both another try and the app settings.
- The microphone goes off when the learner stops it, goes on, leaves, rotates the phone, or switches apps.
- The result only says whether the service understood the same words. It is not a pronunciation score, and the screen says so. Services often write digits, so `21 años` counts as `veintiún años`, `200 €` as `doscientos euros`, and `7:45` as `ocho menos cuarto`. This covers numbers up to 1,000, as far as the course teaches them.
- SpanishPlus has no `INTERNET` permission. A recognition service is another app with its own permissions.
