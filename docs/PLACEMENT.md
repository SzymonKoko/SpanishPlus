# Placement and learning path

On first launch the app offers a short test and then suggests a lesson to start from. The learner can skip the test, choose another lesson, and repeat the test later from the learn tab. The test helps to choose a lesson. It is not an exam, and the UI says that it gives no official CEFR rating or certificate.

The rules are in `domain/placement/`: `evaluatePlacement` and `learningPath` are pure functions of the bundled catalog and the stored state.

## The test

`placement` in `manifest.json` lists the questions: 14 existing multiple-choice exercises in path order. Multiple choice is used because it is quick and needs no typing.

| Skill | Questions |
|---|---|
| Vocabulary | 5 |
| Grammar | 4 |
| Reading | 5 |
| Listening | 0, because there are no recordings yet (issue #6) |

Every question has an "I don't know" choice, which counts as a wrong answer. Correct answers are not shown during the test. Every lesson has a question except `lesson.food-meals`, which has no multiple-choice exercise.

## Skills

Each skill has its own result: correct answers, all answers, and the first lesson with a wrong answer. There is no overall score. A skill without answers is shown as not assessed, never as zero, and does not affect the suggestion.

## Suggested start

Each lesson gets one of three states from the answers about it:

| State | Condition |
|---|---|
| Confirmed | There are answers and all are correct |
| Gap | At least one answer is wrong or "I don't know" |
| Not checked | There are no answers |

**The suggested start is the first lesson in the path that is not confirmed.** The app shows the reason:

| Situation | Suggested lesson |
|---|---|
| No test | The first lesson |
| The first unconfirmed lesson has a gap | That lesson, with the skills that had wrong answers |
| The first unconfirmed lesson was not checked | That lesson, because the app does not assume it is known |
| Every lesson is confirmed | The last lesson |

Lessons that are confirmed later in the path are marked, so the learner can skip them one by one.

## The learner's path

- Lessons before the start are passed over but stay visible, and any lesson can become the start.
- Lessons from the start onwards can be skipped and restored.
- The next lesson is the first one from the start onwards that is neither skipped nor completed. [LESSONS.md](LESSONS.md) says when a lesson is completed.
- Any lesson can be opened, also a skipped one or one before the start.
- A new test replaces the answers. The chosen start changes only when the learner confirms it.

## Stored state

`PlacementState` is kept in its own DataStore file, `placement.json`, apart from the settings and the bundled content:

| Field | Meaning |
|---|---|
| `answers` | Exercise ID to correct or not, from the last completed test |
| `startLessonId` | The chosen start. Onboarding is finished once it is set |
| `skippedLessonIds` | Lessons skipped in addition to those before the start |

Only facts are stored. Results are recalculated from them, and IDs that are not in the catalog are ignored. An unfinished test survives rotation and Android closing the app in the background, but not a restart by the learner.

## Limitations

- One or two questions per lesson are weak evidence. A lucky guess or a slip moves the start, so it is easy to change.
- Multiple choice measures recognition, not recall or speaking.
- The questions are also lesson exercises, so the learner meets them again.
- The thresholds are a design choice. They have not been checked with learners.

## Extending

- **More questions or A2:** add multiple-choice exercises to lessons and list them in `placement` in path order. Rules need no change. A new CEFR level needs a value in `CefrLevel` and its label in `LearningLabels.kt`.
- **Listening:** the placement screen has no player. Add one before listing a listening exercise.
- **Reviews:** the test does not change the review schedule. Lesson results and reviews are stored separately, by the same IDs; see [LESSONS.md](LESSONS.md) and [REVIEWS.md](REVIEWS.md).
