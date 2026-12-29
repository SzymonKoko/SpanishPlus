# The app with a full course

Issue #20 checked whether the app can hold the whole planned course ([COURSE_MAP.md](COURSE_MAP.md)): 263 lessons, about 4,000 words and phrases, and a learner with years of reviews. This page says what was measured, what was changed because of it, and where the limits are.

## How it was measured

`tools/content/synthetic_course.py` makes a course of the planned size by copying the real lessons under new IDs and with changed texts: 263 lessons, 70 units, 8,140 clips, 7.2 MB of JSON, and 48.5 MB of audio. **It is never part of the app.** Only the build type `benchmark` contains it, which installs next to the app as `io.github.szymonkoko.spanishplus.benchmark`. This build is not debuggable, because a debug build is several times slower.

Its `SeedActivity` fills the profile, for example with 200 completed lessons and 300 days of 100 answers each. Repeat the measurement like this, **on an emulator only**:

```powershell
python tools/content/synthetic_course.py
```

```powershell
.\gradlew.bat :app:assembleBenchmark
```

```powershell
adb -s emulator-5554 install -r app\build\outputs\apk\benchmark\app-benchmark.apk
```

```powershell
adb -s emulator-5554 shell am start -W -n io.github.szymonkoko.spanishplus.benchmark/io.github.szymonkoko.spanishplus.SeedActivity --ei lessons 200 --ei days 300
```

`adb logcat -s Seed` shows when it is ready and how long five loads of the catalog took. After a forced stop, start the app and read `Fully drawn` in `adb logcat -s ActivityTaskManager`: Android logs it when the plan for today is on the screen. `adb shell dumpsys gfxinfo` counts slow frames.

## Results

Emulator with Android 15 (API 35) on the developer's computer, 2026-12-28. The first two columns were measured directly after each other with the same profile: 200 lessons done and 300 days of history, which is 30,000 answers. Five starts each.

| | Before (`589d91b`) | After | After, empty profile | After, 263 lessons and 730 days |
|---|---|---|---|---|
| Loading the catalog, first and later | 2,990 ms; 715–1,405 ms | 950 ms; 113–289 ms | 320 ms; 106–151 ms | 241 ms; 96–130 ms |
| First frame after a cold start | 529–777 ms | 448–592 ms | 416–537 ms | 428–454 ms |
| **Plan for today on the screen** | **1.8–3.1 s** | **1.1–1.5 s** | **0.9–1.4 s** | **1.0–1.4 s** |
| Longest frame when the path opens | 1,400 ms | 150 ms | 150 ms | 133 ms |
| Late frames while scrolling the path | 4.7% | 3.4% | 2.9% | 2.2% |
| Memory on the path tab, Java heap and total | 42 MB, 113 MB | 18 MB, 77 MB | 20 MB, 81 MB | 21 MB, 84 MB |

The size of the course decides, not the profile: an empty profile is as fast as one with 73,000 answers.

**Scrolling numbers can only be compared within one session.** Three hours later the emulator drew everything more slowly: 51% late frames in the new version, 55% in the old one, and 50% in Android's own settings. The table shows the earlier session. In both, the new version was not worse than the old one, and opening the path was much faster (0.1 instead of 1 second for the longest frame). How smooth it is on a phone is not known.

The finished version was measured again with 263 lessons and 730 days. Thirteen starts took 1.1 to 1.6 s until the plan was on the screen, except one of 6.9 s right after the installation. It did not happen again in the ten starts after it.

**Accepted for this course:** the plan within 2 seconds on this emulator, no pause longer than about 0.2 seconds when the path opens, and scrolling no worse than in Android's settings at the same moment. Measure again after every CEFR level, and reconsider the changes below when a value is exceeded.

## Update from the previous version

Checked by hand on the same emulator: version `589d91b` was installed, given nine completed lessons, a chosen start, an old placement result, and 30,000 answers, and then updated in place. The review schedule, the history, the learning log, `placement.json`, and `lesson_progress.json` were identical before and after, and the home and progress tabs showed the same numbers. The database schema did not change. A placement test that was open during the update starts again from its first screen, because Android drops the state of open screens when it updates an app. `ReleasedContentTest` keeps checking the IDs and the old files, and `RoomLearningLogRepositoryTest` opens a database of the released version with 30,000 answers and a streak of 300 days.

## What was changed

- **The app no longer validates the content.** The unit tests validate every bundled file, so the phone repeated work whose result was known, and opened each of the 8,140 clips. It now reads each file once, several at the same time.
- **The learning path draws only what is on the screen**, and only the current unit is open.
- **The placement test adapts** and has at most 20 questions ([PLACEMENT.md](PLACEMENT.md)). A question about every lesson would have meant about 270.
- **Reviews get more time when more is due** ([LESSONS.md](LESSONS.md)). `LongCourseTest` plays the whole course with half an hour a day, one day off in ten, and one recall in eight forgotten. With the earlier limit of a third of the session, 3,185 items were due at the end. Now it is never more than 297. The price is that the course takes 477 days instead of 299.
- **A review session has at most 240 cards**, an hour of work. Android limits the size of what it keeps for an app in the background, and thousands of cards could have exceeded it. The rest waits for the next session, and the app says how much it is.
- **More milestones**, but only the last earned and the next one of each kind are shown.

The simplest change was enough. Splitting the content further, a database for it, or a binary format would add work to every content package and are not needed at this size.

## Limits

- The measurements come from one emulator on one computer that was also doing other things. They compare two versions; they do not predict the time on a given phone. **Nothing was measured on a phone yet.**
- The synthetic course copies the 14 real lessons. Longer texts at B1 and B2 will be bigger. Measure again when the JSON exceeds about 10 MB.
- All content stays in memory, about 11 MB on the heap.
- The app grows by about 6 KB per clip, to about 50 MB of audio. Measured with #21: 606 clips (4.1 MB) and the four JSON files made the debug APK grow from 15.7 to 20.0 MB. With #22 it grew from 20.1 to 24.0 MB (533 clips, 3.8 MB).
- `lesson_progress.json` is written as a whole after every answer. At the end of the course it holds about 6,000 IDs.
- `learning_log` and `review_history` are never shortened.
