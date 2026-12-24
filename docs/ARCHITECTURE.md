# Architecture

## Stack

- Kotlin + Jetpack Compose for native Android UI.
- A small layered structure: UI/presentation, domain logic, data/content access, and local learner-state storage.
- JSON files in app assets for immutable course content.
- DataStore for preferences and lightweight settings.
- Room only when review state/history and querying requirements justify a structured local database.
- Android TTS and SpeechRecognizer as optional device integrations, never mandatory for core learning.

## Code structure

The app is one Gradle module, `:app`, with packages under `io.github.szymonkoko.spanishplus`:

| Location | Holds | May depend on |
|---|---|---|
| `ui/` | Compose screens (one package per destination), view models, navigation, theme, shared components | `domain` |
| `domain/` | Plain Kotlin models, rules, and repository interfaces | Kotlin and coroutines only, no Android or AndroidX |
| `data/preferences/` | DataStore implementation of the preferences repository | `domain`, Android |
| `data/content/` (added in issue #2) | Read-only loading and validation of bundled JSON from `app/src/main/assets/` | `domain`, Android |

`SpanishPlusApplication` creates the `data` implementations and `MainActivity` passes them to the UI as `domain` interfaces. They are the only classes that know both sides. Compose UI never opens assets or DataStore directly.

These boundaries are a convention checked in review, not enforced by the build. Split out a Gradle module when there is a concrete reason, such as a content validator that must run without Android.

## Key decisions

| Decision | Reason |
|---|---|
| Single module | One small app and one developer; packages give enough separation for now. |
| Manual constructor wiring, no DI framework | There is one dependency to provide. Reconsider if wiring becomes repetitive. |
| Navigation Compose with string routes | The five top-level destinations take no arguments. Use typed routes once a destination needs arguments. |
| DataStore Preferences for settings, no Room | Only the daily goal is stored. Issue #5 decides how review state and history are stored. |
| No `INTERNET` permission | The platform then blocks network access. An instrumented test fails if a dependency adds the permission. |
| `allowBackup="false"` | Learner data is not copied to a cloud backup. The cost is that uninstalling the app or losing the phone loses progress. |
| Polish as the default string resources | The learner speaks Polish; there is no other UI language yet. |
| `minSdk` 26, `compileSdk`/`targetSdk` 36 | API 26 provides `java.time` and adaptive icons without fallbacks. |
| AndroidX held at the last releases for API 36 | Newer Compose, Navigation, Lifecycle, and Core releases need `compileSdk` 37. Upgrade them together. |

## Navigation behavior

`TopLevelDestination` lists the bottom-bar destinations and their order: home, learn, review, progress, settings. Each tab keeps its state. Back from any other tab returns to home, and Back from home leaves the app.

## Content versus learner state

**Bundled content** is read-only at runtime and version-controlled with the app. It includes vocabulary, phrases, examples, grammar notes, lesson definitions, exercises, dialogues, and references to bundled audio.

**Learner state** is user-specific and mutable. It includes placement results, completed activities, review scheduling data, daily goals, settings, achievements, and history. It must not be stored by rewriting JSON files in the app assets directory.

## JSON content principles

- Stable IDs for every content item.
- Explicit schema/version field for each content file or catalog.
- Explicit locale fields for Spanish and Polish text.
- CEFR hint and topic tags where applicable.
- Exercise type and payload validated before rendering.
- Audio references must resolve to bundled assets or be explicitly marked unavailable.
- Automated validation should detect duplicate IDs, broken references, invalid exercise payloads, and missing required fields.

## Offline behavior

Core lessons, review, progress, and bundled audio must work in airplane mode. Optional Android speech functionality may depend on installed language packs or device services; provide a fallback and explain availability accurately.

## Avoid premature complexity

Do not start with a backend, cloud database, account system, microservices, or a complex sync architecture. The initial product is a local Android learning tool.
