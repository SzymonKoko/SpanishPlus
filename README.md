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
- Pre-A1/A1 beginner path with practical topics and useful phrases.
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

For bespoke illustrations, icons, and other visual assets, Claude Code should collaborate with ChatGPT through the **Claude in Chrome** workflow when the extension and the required browser workflow are available and explicitly authorized by the project owner. Every request needs a concrete brief describing purpose, subject, style, palette, composition, dimensions/aspect ratio, background/alpha, output format, and intended UI placement. Review assets at actual display size before they enter the repository. Record filenames and source/creation notes in [docs/ASSETS.md](docs/ASSETS.md), which also holds the briefs. Do not copy third-party brand artwork or use assets with unclear rights.

If the browser/extension workflow is unavailable, prepare the visual brief and leave the asset task clearly blocked; do not silently substitute unrelated stock graphics.

## Development workflow and approval gates

These rules apply to Claude Code and every other automated contributor:

1. Read the issue and relevant project documentation before making changes.
2. Implement and test locally first. Report what changed, files affected, and test/build results.
3. **Do not create a commit, push a branch, or create/update a pull request without the owner's explicit approval for that action**, unless the owner has provided a clearly scoped standing authorization. Silence is not approval.
4. **Never merge without explicit owner approval.** Passing tests or a ChatGPT approval does not grant merge permission.
5. Permission is action-specific: permission to commit does not imply permission to push; permission to push does not imply permission to open a PR; permission to open a PR does not imply permission to merge.
6. Every PR must receive a ChatGPT code review before merge. Review the complete diff, acceptance criteria, tests, offline behavior, accessibility, privacy/security, and performance. Record findings on the PR and fix or explicitly disposition them.
7. After review, close/archive the temporary review session where supported. Do not claim that a ChatGPT conversation can be automatically deleted unless a real, authorized capability exists. Preserve the PR review record for project history.
8. Do not enable auto-merge, force-push, or bypass repository protections unless explicitly authorized for that exact operation.

See [AGENTS.md](AGENTS.md), [docs/WORKFLOW.md](docs/WORKFLOW.md), and the [PR template](.github/PULL_REQUEST_TEMPLATE.md).

## Repository map

```text
.
├── app/                      # Android app module (Kotlin + Jetpack Compose)
│   └── src/
│       ├── main/             # App code and resources
│       │   └── assets/content/  # Bundled learning content (JSON)
│       ├── test/             # JVM unit tests
│       └── androidTest/      # Emulator/device tests
├── gradle/                   # Gradle wrapper and version catalog
├── .github/
│   ├── ISSUE_TEMPLATE/
│   └── PULL_REQUEST_TEMPLATE.md
├── docs/
│   ├── PRODUCT_BRIEF.md
│   ├── LEARNING_DESIGN.md
│   ├── ARCHITECTURE.md
│   ├── CONTENT_FORMAT.md     # Content fields, validation, and editorial rules
│   ├── PLACEMENT.md          # Placement test and learning path rules
│   ├── LESSONS.md            # Session steps, answer checking, and stored progress
│   ├── REVIEWS.md            # Spaced repetition rules and review history
│   ├── MOTIVATION.md         # Daily goal, points, streak, and statistics
│   ├── DESIGN_SYSTEM.md      # Colors, type, components, and accessibility rules
│   ├── ASSETS.md             # Graphics: naming, formats, briefs, and sources
│   ├── DEVELOPMENT.md        # Build, run, and test instructions
│   ├── WORKFLOW.md
│   └── backlog/              # Backlog index and issue references
├── build.gradle.kts, settings.gradle.kts, gradle.properties
├── gradlew, gradlew.bat
├── AGENTS.md
└── README.md
```

## Current status

The Android foundation from [Issue #1](https://github.com/SzymonKoko/SpanishPlus/issues/1) is in place: the app opens offline and switches between home, learn, review, progress, and settings. Settings stores the learner's preferences, such as the daily goal.

The JSON content format and a Pre-A1/A1 starter pack from [Issue #2](https://github.com/SzymonKoko/SpanishPlus/issues/2) are bundled with the app: 14 lessons on introductions, numbers, verbs, food, everyday objects, and questions, with 98 words, 36 phrases, and 116 exercises. A native speaker has not reviewed the text. [docs/CONTENT_FORMAT.md](docs/CONTENT_FORMAT.md) describes the format and what still needs review.

The placement flow from [Issue #3](https://github.com/SzymonKoko/SpanishPlus/issues/3) opens on first launch: a 17-question test, or skipping it, leads to a suggested starting lesson that the learner can change. The learn tab shows the path, and the progress tab shows vocabulary, grammar, reading, and listening separately. [docs/PLACEMENT.md](docs/PLACEMENT.md) describes the rules.

Lessons from [Issue #4](https://github.com/SzymonKoko/SpanishPlus/issues/4) open from the learn tab. A session fits the chosen time and mixes new material, listening, reading, writing, and recall with seven exercise types. Answers get immediate feedback, and progress is stored on the device. [docs/LESSONS.md](docs/LESSONS.md) describes the rules.

Spaced repetition from [Issue #5](https://github.com/SzymonKoko/SpanishPlus/issues/5) brings words and phrases from lessons back at growing intervals, which depend on how well the learner recalled them. Due items open every lesson and can be reviewed on their own in the review tab. The schedule and the history of recalls are stored on the device. [docs/REVIEWS.md](docs/REVIEWS.md) describes the rules and their limitations.

Listening and speaking from [Issue #6](https://github.com/SzymonKoko/SpanishPlus/issues/6) work offline: every Spanish text has a bundled synthetic clip, each lesson has a listening exercise, and the placement test checks listening. Speaking practice is optional and uses the phone's speech recognition only when there is one. Nobody has checked the clips by ear yet. [docs/AUDIO.md](docs/AUDIO.md) describes the source of the clips and the rules.

The home dashboard from [Issue #7](https://github.com/SzymonKoko/SpanishPlus/issues/7) shows today's plan, due reviews, and the daily goal, with one button to go on. Points, a streak that allows days off, and milestones reward right answers and can be turned off. The progress tab shows the last seven days, with new material and reviews apart. [docs/MOTIVATION.md](docs/MOTIVATION.md) describes the rules.

The design system from [Issue #8](https://github.com/SzymonKoko/SpanishPlus/issues/8) gives all screens one look in light and dark, with measured contrast, layouts that hold at a 200% font size, and three illustrations made for the app. Nobody has gone through a whole lesson with TalkBack or used the app on a physical phone yet. [docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md) describes the rules.

The [backlog index](docs/backlog/README.md) lists the next workstreams.

To build and test the app, see [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## Learning and design references

- Nation, I. S. P. (2007), *The Four Strands*: https://doi.org/10.2167/illt039.0
- Cepeda, N. J. et al. (2006), *Distributed practice in verbal recall tasks: A review and quantitative synthesis*: https://doi.org/10.1111/j.1467-9280.2006.01701.x
- Dunlosky, J. et al. (2013), *Improving Students' Learning With Effective Learning Techniques*: https://doi.org/10.1177/1529100612453266
- Council of Europe, *Common European Framework of Reference for Languages (CEFR)*: https://www.coe.int/en/web/common-european-framework-reference-languages

These references support design choices such as retrieval practice, distributed practice, balanced input/output, and CEFR-aligned progression. They do not prove that one exact 30-minute schedule is optimal for every learner.
