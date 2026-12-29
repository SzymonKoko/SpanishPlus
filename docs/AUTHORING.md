# Writing lessons

Issues #21 to #37 add about 250 lessons. This is how to write them without editing long JSON files by hand and without forgetting what the learner already knows. The plan is in [COURSE_MAP.md](COURSE_MAP.md), the resulting format and the editorial rules are in [CONTENT_FORMAT.md](CONTENT_FORMAT.md).

## Steps for a unit

1. Write `course/<name>.txt`, one file for one unit, in the format below. `course/` is outside the app; only the built JSON ships.
2. Add `<name>.json` to `files` in `app/src/main/assets/content/manifest.json`, before `audio.json` and in the order of the course map. Add a new topic to `topics` if the unit needs one.
3. Build and check, from the repository root (Python 3.11 or newer, no packages):

   ```powershell
   python tools/content/course.py build
   ```

   ```powershell
   python tools/content/course.py check
   ```

4. Reread every text. The tools do not know whether a sentence is right or natural.
5. Generate the clips ([AUDIO.md](AUDIO.md)). Only new texts get one, and the unit is built again with them.
6. Run the unit tests. They validate the built files with the rules of the app.
7. When the texts are final, remember the new IDs. From then on the checks fail if one disappears:

   ```powershell
   python tools/content/course.py release
   ```

Commit the source, the built JSON, and the clips together. CI fails when a built file differs from its source, so never edit a built file. The six files of the first 14 lessons have no source and are still edited by hand.

## The source

The unit, its lessons, and everything in them follow in the order in which the learner meets them. A line without indentation starts a block, and indented `key: value` lines belong to it. Lines that start with `#` are comments. `=` separates Spanish from Polish and `|` separates parts; both need spaces around them.

[`sample.txt`](../app/src/test/resources/authoring/sample.txt) shows every kind of block, and the tests build it. In short:

```text
unit a1-family | A1 | family | Rodzina i wygląd

lesson family-close | Moja rodzina

n.m hermano / hermana = brat (siostra)
  e: Mi hermano vive en Madrid. = Mój brat mieszka w Madrycie.

choice! family-photo-choice reading <- family-photo
  dialogue: family-photo
  ask: Kto jest na zdjęciu?
  options: *Brat Any | Brat Adama | Siostra Any
```

| Block | Writes |
|---|---|
| `unit name \| level \| topic \| title` | The unit. Its level and topic apply to everything in the file |
| `lesson name \| title` | A lesson. The blocks below belong to it |
| `n.m`, `n.f`, `n.f.el` | A noun with its gender, and the article when it is unusual |
| `v`, `adj`, `adv`, `pron`, `prep`, `conj`, `num`, `ask` | Another word. `alto / alta` gives the feminine form |
| `phrase`, `grammar name`, `dialogue name` | A phrase, a grammar note (`body`, `row`), a dialogue (`situation`, `- Speaker: … = …`) |
| `match`, `recall`, `cloze`, `translate`, `understand`, `order`, `choice`, `listen` | An exercise: `kind name [skill] <- what it practises` |

- **IDs** come from the text: `hermano` becomes `word.hermano`. When it exists already, give the new item its own `id:`. After a release, a corrected text needs `id:` with the old ID.
- **`e:`** is an example sentence. The same sentence can be repeated under other words and is stored once. `e: @name` refers to an existing sentence or phrase.
- **`!`** after an exercise kind offers it to the placement test. Every unit needs at least three, two of them without listening ([PLACEMENT.md](PLACEMENT.md)). Choose questions that somebody who knows the unit answers and somebody who does not know it cannot guess.
- **`*`** marks the right option, and `options-es:` means that the options are Spanish.

## What the checks find

| Problem | How to solve it |
|---|---|
| A word is taught twice | Remove one, or allow it with `repeats:` when it has two meanings |
| A word is used before it is taught | Teach it earlier, replace it, or explain it in a note of the lesson in `„…”` |
| A new item has no exercise in its lesson | Add it to an exercise |
| An item is not in any lesson | Introduce or remove it |
| A released ID is missing | Restore it, with `id:` if the text has changed |
| A unit is missing from the course map, or in another order | Correct the manifest, or change the map and give the reason there |

The checks also count the words that no later lesson uses. It is a hint, not an error: use them again when they fit. `course.py check --list-unused` names them.

The tool derives regular plurals, feminine forms, and verb forms. [`lexicon.txt`](../tools/content/lexicon.txt) holds what it cannot know: names, irregular forms (`word.hacer: hago`), and the grammar note from which a tense may be used (`tense preterite: grammar.…`). **Add the irregular forms together with the verb**, and a tense together with its note.

**Limits.** The check compares spellings. It does not notice a known word in a new meaning, a construction that was not explained, or an unnatural sentence. Its rules cover regular forms only: `busqué`, `pienso`, or `durmiendo` count as unknown until `lexicon.txt` has them, and a word that happens to look like a form of a taught one counts as known. **Passing the check is not a language review.** Read every sentence yourself. The first 14 lessons were written before it and show about 120 words with a translation before teaching them; they are not checked for this.

## Testing the tools

CI runs these too:

```powershell
python tools/content/test_course.py; python tools/audio/test_generate_clips.py
```

After a deliberate change of the format, `test_course.py --update-sample` writes the expected result again.
