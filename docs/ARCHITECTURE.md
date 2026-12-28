# Architecture

## Stack

- Kotlin + Jetpack Compose for native Android UI.
- A small layered structure: UI/presentation, domain logic, data/content access, and local learner-state storage.
- JSON files in app assets for immutable course content.
- DataStore for preferences, lightweight settings, and the small placement state and lesson progress.
- Room for the review schedule, the review history, and the learning log only.
- Android TTS and SpeechRecognizer as optional device integrations, never mandatory for core learning.

## Code structure

The app is one Gradle module, `:app`, with packages under `io.github.szymonkoko.spanishplus`:

| Location | Holds | May depend on |
|---|---|---|
| `ui/` | Compose screens (one package per destination), view models, navigation, theme, shared components | `domain` |
| `domain/` | Plain Kotlin models, rules, and repository interfaces | Kotlin, `java.time`, coroutines, and `kotlinx.serialization` annotations only, no Android or AndroidX |
| `data/preferences/` | DataStore implementation of the preferences repository | `domain`, Android |
| `data/placement/` | DataStore implementation of the placement repository | `domain`, Android |
| `data/lesson/` | DataStore implementation of the lesson progress repository | `domain`, Android |
| `data/review/` | Room database with the review schedule and history, and the learning log | `domain`, Android |
| `data/audio/` | Clip player, text-to-speech, and speech recognition of Android | `domain`, Android |
| `data/content/` | Read-only loading and validation of bundled JSON from `app/src/main/assets/content/` | `domain`, Android |

`SpanishPlusApplication` creates the `data` implementations and `MainActivity` passes them to the UI as `domain` interfaces. They are the only classes that know both sides. Compose UI never opens assets, DataStore, or the database directly.

These boundaries are a convention checked in review, not enforced by the build. Split out a Gradle module when there is a concrete reason, such as a content validator that must run without Android.

## Key decisions

| Decision | Reason |
|---|---|
| Single module | One small app and one developer; packages give enough separation for now. |
| Manual constructor wiring, no DI framework | There are ten dependencies to provide. Reconsider if wiring becomes repetitive. |
| Navigation Compose with string routes, and typed routes for a lesson, a review session, and speaking practice | Only these three take an argument. |
| DataStore Preferences for settings | Only the daily goal and the switch for motivational elements are stored. |
| Placement as one JSON object in its own DataStore, no Room | It is small, always read as a whole, and must change atomically. |
| Placement stores answers, not results | The rules or the content can change, and results are recalculated. See [PLACEMENT.md](PLACEMENT.md). |
| Lesson progress as one JSON object in its own DataStore, no Room | It holds at most one short entry per exercise and item in the starter pack, a few hundred in total, and is always read as a whole. |
| Room for the review schedule and history | The history grows with every recall, and a JSON file would be rewritten as a whole each time. A recall must change the schedule and the history together, which needs a transaction. Statistics sum up days. The cost is one library, KSP for its compiler, and database tests that need a device. |
| The learning log shares the review database | Statistics need to know which recalls were due, and one file means one migration path. It stores what each answer was worth, so changed rules never change the past. See [MOTIVATION.md](MOTIVATION.md). |
| Streak and milestones are calculated, not stored | They follow from the log, so they cannot be awarded twice or get out of step with it. |
| Due items are selected in Kotlin, not in SQL | The rule stays in one tested place. There is one short row per word or phrase, so all of them can be read at once. |
| The current time comes from a `TimeSource` | Tests set the date and the time zone. The app reads the zone again each time, so a change while it runs has an effect. |
| Database errors are reported as `IOException` | Screens handle a full disk in the same way for DataStore and Room. |
| Session planning and answer checking are pure functions in `domain/lesson/` | They are tested without Android, and the screens only draw content by its type. See [LESSONS.md](LESSONS.md). |
| A session asks a `DueReviewSource` for due items | The session does not depend on how they are scheduled. See [REVIEWS.md](REVIEWS.md). |
| Lessons and review sessions share `SessionViewModel` | Answers, saving, and restoring work the same; only the start and the end differ. |
| View models save learner data through `LearnerDataSaver` | A failed write, for example on a full disk, shows a message and leaves the screen as it was. Only `IOException` is handled, so other errors stay visible as crashes. |
| `kotlinx.serialization` for JSON | It is Kotlin-only and generates typed readers at compile time. Its version must fit the Kotlin version. |
| Content models in `domain` carry serialization annotations | The JSON fields and the model are the same thing here; separate classes would only duplicate them. |
| The whole catalog is loaded and validated at once, then kept in memory | The JSON is about 220 KB. A debug build on a busy emulator needed about 1.3 s, so loading starts when the app opens. Reconsider if it becomes noticeable. |
| Validation is a unit test, not a separate Gradle task | It runs with the existing checks. The asset files are declared as test inputs, so a JSON-only change runs it again. |
| The platform `MediaPlayer`, no media library | The clips are short files in the assets. A library would add size without a feature the app needs. |
| The speech player is a `CompositionLocal` | Spanish text can appear in any layout, and passing the player through all of them would add nothing. Other dependencies stay explicit parameters. |
| Phone speech services are optional and checked at runtime | They differ between phones and may need a network. See [AUDIO.md](AUDIO.md). |
| No `INTERNET` permission | The platform then blocks network access. An instrumented test fails if a dependency adds the permission. |
| `allowBackup="false"` | Learner data is not copied to a cloud backup. The cost is that uninstalling the app or losing the phone loses progress. |
| Fixed colors, not taken from the wallpaper | Contrast is measured for one palette in a unit test, and orange must always mean progress. See [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md). |
| The font of the phone, no bundled font | It has all Polish and Spanish letters, adds no size, and follows the learner's own choice. |
| Every text is marked with its language | The UI is Polish and the content Spanish. A screen reader needs the marks to pick the right voice. |
| Polish as the default string resources | The learner speaks Polish; there is no other UI language yet. |
| `minSdk` 26, `compileSdk`/`targetSdk` 36 | API 26 provides `java.time` and adaptive icons without fallbacks. |
| AndroidX held at the last releases for API 36 | Newer Compose, Navigation, Lifecycle, and Core releases need `compileSdk` 37. Upgrade them together. |

## Navigation behavior

`TopLevelDestination` lists the bottom-bar destinations and their order: home, learn, review, progress, settings. Each tab keeps its state. Back from any other tab returns to home, and Back from home leaves the app.

Until a starting lesson is chosen, `SpanishPlusApp` shows the placement flow instead of the tabs. Repeating the test from the learn tab opens the same flow as a separate route without the bottom bar. A lesson, a review session, and speaking practice are also separate routes without it. Leaving an unfinished session asks for confirmation.

## Content versus learner state

**Bundled content** is read-only at runtime and version-controlled with the app. It includes vocabulary, phrases, examples, grammar notes, lesson definitions, exercises, dialogues, and references to bundled audio.

**Learner state** is user-specific and mutable. It includes placement results, completed activities, review scheduling data, daily goals, settings, achievements, and history. It must not be stored by rewriting JSON files in the app assets directory.

## JSON content principles

[CONTENT_FORMAT.md](CONTENT_FORMAT.md) describes the fields, the checks, and the editorial rules. The principles behind them:

- Stable IDs for every content item.
- Explicit schema/version field for each content file or catalog.
- Explicit locale fields for Spanish and Polish text.
- CEFR hint and topic tags where applicable.
- Exercise type and payload validated before rendering.
- Audio references must resolve to bundled assets or be explicitly marked unavailable.
- Automated validation should detect duplicate IDs, broken references, invalid exercise payloads, and missing required fields.

## Offline behavior

Core lessons, review, progress, and bundled audio must work in airplane mode. Optional Android speech functionality may depend on installed language packs or device services; the app provides a fallback and explains availability. [AUDIO.md](AUDIO.md) describes the rules.

## Avoid premature complexity

Do not start with a backend, cloud database, account system, microservices, or a complex sync architecture. The initial product is a local Android learning tool.
