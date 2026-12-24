# Initial architecture direction

## Proposed stack

- Kotlin + Jetpack Compose for native Android UI.
- A small layered structure: UI/presentation, domain logic, data/content access, and local learner-state storage.
- JSON files in app assets for immutable course content.
- DataStore for preferences and lightweight settings.
- Room only when review state/history and querying requirements justify a structured local database.
- Android TTS and SpeechRecognizer as optional device integrations, never mandatory for core learning.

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
