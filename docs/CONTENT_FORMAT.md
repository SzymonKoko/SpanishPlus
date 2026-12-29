# Learning content: format and editorial rules

Bundled content is a set of JSON files in `app/src/main/assets/content/`. New units are written in a compact source and built into this format; see [AUTHORING.md](AUTHORING.md). The Kotlin models in `domain/content/` define the fields: a property without a default value is a required JSON field, and unknown fields are errors. In the unit tests `ContentLoader` reads the files strictly and `ContentValidator` checks them. The app reads the same files without checking them again, because with a full course that would double the start-up time ([SCALE.md](SCALE.md)).

The files are read-only at runtime. Learner progress, review scheduling, and placement results refer to content by ID and are stored elsewhere.

## Files

`manifest.json` lists the topics and the content files:

```json
{
  "schemaVersion": 1,
  "spanishLocale": "es-ES",
  "topics": [{ "id": "food", "titlePl": "Jedzenie i picie" }],
  "files": ["introductions.json", "food.json"]
}
```

The learning path follows the order of `files`, and then the order of `lessons` inside each file.

Each content file has a `schemaVersion` and any of these lists. There is one file per unit, but an item may refer to items in any file.

| List | ID prefix | Holds |
|---|---|---|
| `units` | `unit.` | A few lessons about one subject: `titlePl`, `cefr`, and `lessons` in path order. Every lesson is in exactly one unit and has its level, and levels never go down along the path |
| `placement` | | IDs of exercises that the placement test may ask: `multiple-choice` or `listening`, at least three for each unit and two of them without listening. See [PLACEMENT.md](PLACEMENT.md) |
| `lessons` | `lesson.` | A step of the path: `newItems` it introduces and `exercises` it uses |
| `vocabulary` | `word.` | Single words |
| `phrases` | `phrase.` | Fixed expressions. `…` marks a slot to fill in |
| `sentences` | `sentence.` | Example sentences for words and grammar notes |
| `grammarNotes` | `grammar.` | Short explanations in Polish, optionally with a table of forms |
| `dialogues` | `dialogue.` | Lines with a speaker, Spanish text, and a translation |
| `exercises` | `exercise.` | Common fields plus a typed `payload` |
| `audioClips` | `audio.` | Bundled recordings |

## Common rules

- **IDs** are the prefix plus lower-case ASCII words joined with hyphens, such as `word.cafe`. Once released, an ID is never changed or reused, because saved progress refers to it. `released-ids.txt` in the test resources lists them, and `ReleasedContentTest` fails when one is missing. Fixing a typo in the text keeps the ID. A different meaning gets a new ID.
- **Languages** are explicit in field names. `es` or a name ending in `Es` is Spanish; `pl` or a name ending in `Pl` is Polish. In exercises, `direction` or `choicesLanguage` states the language of the remaining text.
- **`cefr`** is `pre-A1`, `A1`, `A2`, `B1`, or `B2`. It is an editorial estimate, not a certified rating.
- **`topics`** holds one or more topic IDs from the manifest.
- **`audio`** is required on every word, phrase, sentence, and dialogue line. Write `{ "type": "unavailable" }` when there is no recording.

## Vocabulary and phrases

```json
{
  "id": "word.agua",
  "es": "agua",
  "pl": "woda",
  "partOfSpeech": "noun",
  "gender": "feminine",
  "article": "el",
  "cefr": "pre-A1",
  "topics": ["food"],
  "examples": ["sentence.el-agua-esta-fria"],
  "notePl": "Rodzaj żeński, ale w liczbie pojedynczej z „el”.",
  "audio": { "type": "bundled", "clipId": "audio.word-agua" }
}
```

- `es` is the dictionary form without an article.
- `partOfSpeech` is `noun`, `verb`, `adjective`, `adverb`, `pronoun`, `preposition`, `conjunction`, `numeral`, or `interrogative`.
- Nouns need `gender` and `article`. The article is separate because it can differ from the gender, as in `el agua`.
- `feminineEs` holds the feminine form of an adjective or of a noun for a person.
- `regionalVariants` lists what people say elsewhere: `[{ "es": "jugo", "region": "latin-america" }]`, with an optional `notePl`.
- Phrases have no part of speech. `register` is `informal` (tú), `formal` (usted), or `neutral` when omitted.

## Exercises

```json
{
  "id": "exercise.water-article-cloze",
  "cefr": "A1",
  "topics": ["food"],
  "skill": "grammar",
  "practises": ["word.agua", "grammar.articles"],
  "explanationPl": "Shown after an attempt, in Polish.",
  "payload": {
    "type": "cloze",
    "textEs": "___ agua está fría.",
    "pl": "Woda jest zimna.",
    "acceptedAnswers": ["El"]
  }
}
```

`skill` is `vocabulary`, `grammar`, `reading`, or `listening`. `practises` lists the words, phrases, grammar notes, and dialogues that an answer gives evidence about; a lesson must have introduced them by then.

| Payload `type` | Fields | Meaning |
|---|---|---|
| `recall-card` | `itemId`, `direction` | Recall the other side of a word or phrase and self-assess |
| `translation` | `direction`, `prompt`, `acceptedAnswers` | Type a translation |
| `cloze` | `textEs`, `pl`, `acceptedAnswers`, optional `baseFormEs` | Fill the single `___` |
| `matching` | `itemIds` (3 or more) | Match Spanish and Polish sides |
| `sentence-ordering` | `sentenceId`, `tokens`, optional `alternativeOrders` | Rebuild a sentence |
| `listening` | `itemId`, `promptPl`, `choicesLanguage`, `choices` (3 or more), `correctIndex` | Hear a word, phrase, sentence, or dialogue and pick one answer |
| `multiple-choice` | `promptPl`, optional `promptEs` and `dialogueId`, `choicesLanguage`, `choices` (3 or more), `correctIndex` | Pick one answer |

- `direction` is `pl-to-es` or `es-to-pl`.
- The first accepted answer is the one to show as correct. List every natural answer. Leave out variants that differ only in case or punctuation, because answer checking ignores those. [LESSONS.md](LESSONS.md) has the rules.
- The `listening` type and the `listening` skill always go together. The question must not repeat what is heard, and the item needs a clip. A heard word, phrase, or dialogue is listed in `practises`; a sentence cannot be.
- `tokens` are stored in the correct order. The app shuffles them, as well as `choices` and matching pairs.

## Audio

Every Spanish text in the starter pack has a synthetic clip. `audio.json` describes the clips; it is generated together with the files in `assets/content/audio/`. [AUDIO.md](AUDIO.md) says where they come from and how to make them. An item without a clip is marked `{ "type": "unavailable" }`.

```json
"audioClips": [
  {
    "id": "audio.hola",
    "file": "content/audio/hola.ogg",
    "es": "¡Hola!",
    "origin": "human-recording",
    "attribution": "Speaker or voice, and where the clip comes from",
    "license": "CC-BY-4.0"
  }
]
```

```json
"audio": { "type": "bundled", "clipId": "audio.hola" }
```

- `origin` is `human-recording` or `synthetic`. Never label generated speech as a recording.
- Add a clip only when its source and license are known and allow bundling. Attribution and license are required.
- `es` is exactly what the clip says, in the Spanish variety of the catalog. It must equal the text of the item, so a corrected text also needs a new clip. In a phrase with a slot (`…`) the slot is a pause.
- On-device text-to-speech is a runtime fallback, not content. The item stays `unavailable`.

## What validation checks

`BundledCatalogTest` loads the real files and `ContentLoaderTest` breaks a small catalog on purpose. Run both with:

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

A failure lists each problem with its kind and the file name or item ID:

| Kind | Examples |
|---|---|
| `UNREADABLE_FILE` | Malformed JSON, text that is not UTF-8, missing file, unknown or missing field, unknown exercise type |
| `UNSUPPORTED_SCHEMA_VERSION` | `schemaVersion` differs from the one the app reads |
| `DUPLICATE_ID` | The same ID twice, in any files |
| `BROKEN_REFERENCE` | An ID or topic that does not exist or is the wrong kind; an audio file that is not bundled |
| `MISSING_TRANSLATION` | An absent or blank Polish field |
| `INVALID_EXERCISE` | No accepted answers, no `___`, wrong `correctIndex`, tokens that do not form the sentence, ambiguous matching, a placement exercise without choices, a listening exercise without a clip |
| `INVALID_VALUE` | Bad ID format, noun without gender, article that does not fit, unpaired `¿?`, Polish letters in Spanish text, text that is not NFC-normalized, a clip that says another text, an item practised before it is introduced, a repeated `placement` question or too few of them, a lesson without a unit, a unit with another level or order than its lessons |

If a file cannot be read, only file problems are reported; fix them first to see the rest. Validation cannot tell whether a sentence is correct or natural. That is a human review.

## Extending the content

- **New units:** use the compact source described in [AUTHORING.md](AUTHORING.md). The steps below are for the six files of the first 14 lessons, which are edited by hand.
- **New words or sentences:** add them to the topic file, list the words in a lesson's `newItems`, and add an exercise that practises them. Then generate their clips as described in [AUDIO.md](AUDIO.md).
- **New lesson:** add it to its unit.
- **New topic:** add it to `topics` in the manifest, create the file, and add its name to `files`. Update the expected topics in `BundledCatalogTest`.
- **New level, part of speech, or region:** add the value to the enum in `ContentModels.kt`.
- **New exercise type:** add a subclass of `ExercisePayload` with a `@SerialName`, its checks in `ContentValidator`, tests with broken input, and a row in the table above. [LESSONS.md](LESSONS.md) lists what the lesson screens need.
- **New optional field:** add a property with a default value. The schema version stays the same.
- **Incompatible change:** increase `SUPPORTED_SCHEMA_VERSION` and `schemaVersion` in all files together. Content ships inside the app, so old versions do not need to be read.

## Editorial rules

**Accuracy**
- Prefer short sentences that people really say over sentences built to show a word.
- Translate the meaning into natural Polish. Put a literal translation in `notePl` only when it helps.
- Check gender, article, agreement, and verb forms against the [RAE dictionary](https://dle.rae.es/) or the [Diccionario panhispánico de dudas](https://www.rae.es/dpd/).
- Explain what is surprising for a Polish speaker, such as a different gender, a false friend, or `por favor` versus `proszę`.
- Wrong choices must be clearly wrong, not merely less common.

**Regional variety**
- Canonical text is the Spanish of Spain (`es-ES`), including `vosotros`. It is the variety a learner in Poland is most likely to meet when travelling.
- When a common word differs in Latin America, add a `regionalVariants` entry. Name countries in the note only when the usage is well documented.
- Translation exercises accept a well-known regional variant.

**Accents and punctuation**
- Always write accents, `ñ`, and the opening `¿` and `¡`.
- Sentences and dialogue lines end with punctuation. Words and phrases have no final full stop.
- Explain pairs that differ only by an accent when a learner meets them, such as `sí` and `si`.
- Accepted answers keep their accents. [LESSONS.md](LESSONS.md) says when a missing accent is only a slip. If a new word means something else without its accent, add the unaccented form to `OTHER_WORDS_WITHOUT_ACCENT`.

## Review status

**No native or fluent speaker has reviewed any text of the course, and nobody has listened to the clips.**

### First 14 lessons (issue #2)

The Spanish and Polish text was written by an AI assistant (Claude) in December 2026 and reread by it item by item. The rule for `el agua` and the regional notes for `patata`, `ordenador`, `bolígrafo`, `coche`, `gafas`, `bocadillo`, and `¿Qué hora es?` were compared with web sources, mostly search summaries of RAE pages and language blogs. ChatGPT also reviewed the text for PR #11 and found one imprecise grammar note, which was corrected. **No native speaker has reviewed it, and no spell checker was run.**

A native or fluent speaker of Spanish from Spain should confirm these items first:

| Item | Question |
|---|---|
| `sentence.somos-once` | Is `Somos once en clase` the usual wording? |
| `sentence.trabajo-con-el-ordenador` | `con el ordenador`, or `con ordenador`? |
| `sentence.el-zumo-esta-muy-bueno` | Is `está muy bueno` the best choice for a beginner? |
| `phrase.mucho-gusto` | Is it common enough in Spain to teach before `encantado`? |
| `phrase.para-mi` | Is `Para mí, un café` a good first way to order? |
| `phrase.buenas-tardes` | Are the times given for the greetings right? |
| `dialogue.at-the-cafe`, `dialogue.asking-for-the-toilet` | Do they sound natural, including `Aquí tiene` and `Está al fondo, a la derecha`? |
| `regionalVariants` in all files | Are the countries named in the notes right? |
| `alternativeOrders` in all files | Are the listed orders natural, and is any missing? |

Update this section after such a review. A corrected text also needs a new clip. Nobody has listened to the clips yet; see [AUDIO.md](AUDIO.md).

### People, daily routine, and time (issue #21)

The 16 lessons of `a1-family`, `a1-clothes`, `a1-calendar`, and `a1-routine` were written by an AI assistant (Claude) in December 2026. It reread every text in separate passes, but it was checking its own work. ChatGPT reviewed the text for PR #39 and found imprecise notes and one accepted answer with another meaning, which were corrected. It is not a fluent speaker either. No spell checker was run.

Search summaries of RAE pages (dictionary and Diccionario panhispánico de dudas) were compared for: `azul oscuro` without agreement, `jerséis`, `el bebé`, `el uno de` and `el primero de`, `un cuarto para las ocho`, `nunca` without `no`, `flojo`, `playera`, `remera`, `campera`, `alberca`, and `pileta`. **Not looked up:** the notes about `pollera`, `chamarra`, `cartera`, `media`, `tenis`, `café`, `rosado`, `anaranjado`, `suéter`, `lindo`, and `en la noche`.

A native or fluent speaker of Spanish from Spain should confirm these items first:

| Item | Question |
|---|---|
| `Hay una mujer en la puerta.` | Is it natural for somebody who stands at the door? |
| `¿Y qué hace?` in `dialogue.family-boyfriend` | Is it understood as a question about the job without `en la vida`? |
| `¿Tienes mascota?` | Or rather `¿Tienes mascotas?` or `¿Tienes alguna mascota?` |
| `Mi gato es muy vago.` | Does `vago` fit an animal? |
| `Luis está soltero.` | `está` or `es`? |
| `¿Vas a la fiesta con traje?`, `Hoy llevo la azul.` | `con traje` or `de traje`? Is `llevo` good for a decision made now, or rather `me pongo`? |
| `Tengo el viernes libre.`, `El sábado estoy libre.` | Do both sound natural? |
| `El doce de octubre es fiesta en España.` | Is `es fiesta` the usual wording? |
| `¿Haces una fiesta?` | Is the present natural for a plan? |
| `Está en la página treinta y tres.` | Does it work without a subject? |
| `Me ducho y salgo.`, `Llego en diez minutos.` | Would somebody say this on the phone? |
| `Desayuno dos huevos y un zumo.` | Is `desayunar` with a drink as its object natural? |
| `Quiero levantarme temprano.` | `temprano` or `pronto` as the first word to teach in Spain? |
| `Voy a ir a la montaña.`, `¿Con quién vas?` | Is `voy a ir a` too heavy next to `voy a`? |
| `regionalVariants` in the four files | Are the countries named in the notes right? |
| `alternativeOrders` in the ordering exercises | Are all accepted word orders natural? |

### City, shopping, home, weather, and health (issue #22)

The 15 lessons of `a1-city`, `a1-shopping`, `a1-home`, and `a1-weather-health` were written by an AI assistant (Claude) in December 2026. It reread every text in a separate pass, but it was checking its own work. ChatGPT reviewed the texts for PR #40 and found imprecise notes and two accepted answers that were too loose, which were corrected. It is not a fluent speaker either. No spell checker was run.

Search summaries of RAE pages were compared for: the gender of `azúcar` and `radio`, `gripe` and `gripa`, `la médica`, the forms of `fregar`, `cien` and `ciento`, the hundreds, `primer` and `tercer`, `doler`, `encantar`, `coger`, `girar` and `doblar`, `esperar`, and `boleto`. The RAE pages themselves could not be opened automatically. **Not looked up:** `estamos a treinta grados`, `cambiar de línea`, `constipado`, and the other notes about Latin America, such as those for `piso`, `nevera`, `ascensor`, `alquilar`, `plátano`, and `¿Diga?`.

A native or fluent speaker of Spanish from Spain should confirm these items first:

| Item | Question |
|---|---|
| `Hay que seguir hasta el puente.` | Natural, or rather `seguir recto`? |
| `Hay que cambiar de línea en la plaza de España.` | `cambiar de línea` or `hacer transbordo`? |
| `Tengo que bajar en la próxima parada.` | `bajar` or `bajarme`? |
| `Quiero un kilo de tomates, por favor.` | Too direct next to `Póngame` or `Me pone`? Is `Póngame` still usual at the market? |
| `Este café es muy malo.` | `es` or `está`? |
| `Este`, `ese`, `aquel` | Is `aquel` used in everyday speech, as in `Aquella tienda es nueva.`? |
| `Subo por la escalera.` | `la escalera` or `las escaleras`? |
| `Tienes que ordenar tu habitación.` | `ordenar` or `recoger`? |
| `Vivo en la segunda planta.` | Or rather `Vivo en el segundo`? |
| `Marta no contesta al teléfono.` | `contesta al teléfono` or `coge el teléfono`? |
| `Hoy estamos a treinta grados.` | Is it a good first way to give the temperature? |
| `Hoy el avión no sale por la tormenta.` | Clear enough? |
| `Necesito un medicamento para la tos.` | `medicamento` or `medicina`? |
| `dialogue.shopping-market`, `dialogue.shopping-coat`, `dialogue.health-doctor` | Do they sound natural, with `usted` throughout? |
| `regionalVariants` in the four files | Are the countries named in the notes right? |
| `alternativeOrders` in the ordering exercises | Are all accepted word orders natural? |
