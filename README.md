# SpanishPlus

**An Android-first, offline-first app for learning practical Spanish.** SpanishPlus combines Speakly-inspired useful vocabulary and communication, Duolingo-inspired short lessons and progression, and Anki-inspired retrieval practice.

## Product vision

SpanishPlus should help a beginner build the ability to understand and use Spanish in everyday situations. It should reward meaningful learning—not the number of taps, guesses, or minutes spent in the app.

The initial learner already knows a few basic Spanish words and verbs. The app should therefore offer a short placement flow and a sensible starting point instead of forcing everyone through an absolute-zero course. The default target is **about 30 minutes per day**, while supporting shorter and longer sessions.

## Learning principles

- **Spaced repetition:** revisit vocabulary and phrases at performance-dependent intervals.
- **Active recall:** ask learners to retrieve an answer from memory, not only recognize it among options.
- **Contextual learning:** introduce vocabulary in useful phrases, sentences, and realistic situations.
- **Comprehensible input:** provide level-appropriate listening and reading.
- **Output practice:** ask learners to produce their own written and spoken language.
- **Fluency practice:** help learners use familiar language accurately and with less hesitation.
- **Balanced learning:** use Nation's Four Strands as a planning lens: meaning-focused input, meaning-focused output, language-focused learning, and fluency development. The proportions are a useful heuristic, not a rigid prescription for every session.

## Example 30-minute session

| Activity | Approx. time | Purpose |
|---|---:|---|
| Due reviews | 5 min | Spaced repetition and active recall |
| New material | 8 min | Useful vocabulary and one small grammar point |
| Listening | 7 min | Comprehension with replay and feedback |
| Speaking / writing | 7 min | Produce phrases and sentences |
| Quick retrieval check | 3 min | Reinforce the session |

The session should adapt to available time. When the learner has only a few minutes, prioritize due reviews. Longer sessions can offer optional dialogue or additional input.

## Levels and placement

Use the **CEFR** as the progression reference: Pre-A1/A1 initially, then A2 and later levels. Assess skills separately where practical—vocabulary, grammar, listening, reading, and productive ability. A short in-app quiz is a placement aid, not a formal CEFR certification. Let learners skip familiar material and revisit gaps.

## MVP scope

- Native Android application.
- Kotlin and Jetpack Compose.
- Local, version-controlled JSON learning content.
- Pre-A1/A1 beginner path with practical topics and useful phrases, and a [plan up to B2](docs/COURSE_MAP.md).
- Short lessons with varied exercises: active-recall cards, translation, cloze, matching, sentence ordering, and listening comprehension.
- Local review scheduling and learner progress.
- Daily goals, lightweight XP/streaks, achievements, and useful progress statistics.
- Bundled audio for core listening material where available.
- Full offline support for core learning flows.

Speaking recognition and advanced dialogue features can follow after the offline learning foundation is solid.

## Technical direction

- **Kotlin + Jetpack Compose:** native Android UI.
- **JSON in app assets:** bundled lessons, vocabulary, phrases, grammar notes, exercises, and audio metadata.
- **DataStore:** lightweight settings, preferences, and lesson progress.
- **Room:** the review schedule and the learning history.
- **Android Text-to-Speech / SpeechRecognizer:** optional device capabilities; availability and offline behavior vary by device and installed language packs. Core learning must never depend on them.
- **No required backend, account, API key, or network connection for the MVP.**

Keep immutable bundled content separate from learner progress. Use stable IDs and validate content files. Never store user progress by mutating bundled asset JSON.

## Design and visual assets

The app has one original visual identity: friendly and motivating, but readable and calm rather than visually noisy. [docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md) describes its colors, type, spacing, components, and accessibility rules. New screens use these reusable Compose components, and simple icons are vector assets.

Bespoke graphics are made with ChatGPT from written briefs. [docs/WORKFLOW.md](docs/WORKFLOW.md) describes the steps, and [docs/ASSETS.md](docs/ASSETS.md) holds the briefs and the source of every asset. Do not copy third-party brand artwork or use assets with unclear rights.

## Development workflow

Work starts from a GitHub issue and is tested locally first. **Every commit, push, pull request, and merge needs the owner's explicit approval for that action.** Every pull request also needs passing checks and a ChatGPT review, and neither of them replaces the owner's approval.

- [AGENTS.md](AGENTS.md): the rules for Claude Code and other agents
- [docs/WORKFLOW.md](docs/WORKFLOW.md): the full workflow, the review, and what is not technically enforced
- [docs/CI.md](docs/CI.md): the automated checks and the recommended protection of `main`

## Repository map

```text
.
├── app/                      # Android app module (Kotlin + Jetpack Compose)
│   └── src/
│       ├── main/             # App code and resources
│       │   └── assets/content/  # Bundled learning content (JSON)
│       ├── test/             # JVM unit tests
│       └── androidTest/      # Emulator/device tests
├── course/                   # Sources of the lessons; the JSON in assets is built from them
├── gradle/                   # Gradle wrapper and version catalog
├── tools/
│   ├── audio/                # Generates the audio clips
│   ├── content/              # Builds and checks the lessons
│   └── checks/               # Checks that tests really ran
├── .github/
│   ├── workflows/            # Automated checks
│   ├── ISSUE_TEMPLATE/
│   └── PULL_REQUEST_TEMPLATE.md
├── docs/
│   ├── PRODUCT_BRIEF.md
│   ├── LEARNING_DESIGN.md
│   ├── ARCHITECTURE.md
│   ├── COURSE_MAP.md         # The planned course from Pre-A1 to B2
│   ├── AUTHORING.md          # How to write and check new lessons
│   ├── CONTENT_FORMAT.md     # Content fields, validation, and editorial rules
│   ├── SCALE.md              # Measurements with a course of the planned size
│   ├── PLACEMENT.md          # Placement test and learning path rules
│   ├── LESSONS.md            # Session steps, answer checking, and stored progress
│   ├── REVIEWS.md            # Spaced repetition rules and review history
│   ├── MOTIVATION.md         # Daily goal, points, streak, and statistics
│   ├── DESIGN_SYSTEM.md      # Colors, type, components, and accessibility rules
│   ├── ASSETS.md             # Graphics: naming, formats, briefs, and sources
│   ├── DEVELOPMENT.md        # Build, run, and test instructions
│   ├── CI.md                 # Automated checks and branch rules
│   ├── WORKFLOW.md           # Approval gates and review
│   └── backlog/              # Backlog index and issue references
├── build.gradle.kts, settings.gradle.kts, gradle.properties
├── gradlew, gradlew.bat
├── AGENTS.md
└── README.md
```

## Current status

The nine issues of the [initial backlog](docs/backlog/README.md) are implemented. The app covers the MVP scope above and works offline:

- **Content:** 45 Pre-A1/A1 lessons with 534 words, 90 phrases, and 554 exercises ([format and rules](docs/CONTENT_FORMAT.md)).
- **Placement:** an adaptive test of at most 20 questions, or skipping it, leads to a suggested starting lesson ([rules](docs/PLACEMENT.md)).
- **Lessons:** sessions of 5 to 60 minutes with seven exercise types and immediate feedback ([rules](docs/LESSONS.md)).
- **Reviews:** words and phrases come back at intervals that depend on recall ([rules](docs/REVIEWS.md)).
- **Listening and speaking:** a bundled clip for every Spanish text, and optional speaking practice ([rules](docs/AUDIO.md)).
- **Motivation:** daily goal, points, streak, milestones, and weekly statistics ([rules](docs/MOTIVATION.md)).
- **Design:** one look in light and dark, with layouts that hold at a 200% font size ([rules](docs/DESIGN_SYSTEM.md)).

Nobody has verified these yet:

- the app on a physical phone;
- a whole lesson with TalkBack;
- how the synthetic clips sound;
- successful speech recognition, which the emulator does not offer in Spanish;
- the Spanish text, by a native speaker.

There is no signed release and no store listing.

To build and test the app, see [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## Learning and design references

- Nation, I. S. P. (2007), *The Four Strands*: https://doi.org/10.2167/illt039.0
- Cepeda, N. J. et al. (2006), *Distributed practice in verbal recall tasks: A review and quantitative synthesis*: https://doi.org/10.1111/j.1467-9280.2006.01701.x
- Dunlosky, J. et al. (2013), *Improving Students' Learning With Effective Learning Techniques*: https://doi.org/10.1177/1529100612453266
- Council of Europe, *Common European Framework of Reference for Languages (CEFR)*: https://www.coe.int/en/web/common-european-framework-reference-languages

These references support design choices such as retrieval practice, distributed practice, balanced input/output, and CEFR-aligned progression. They do not prove that one exact 30-minute schedule is optimal for every learner.
