# Placement and learning path

On first launch the app offers a short test and then suggests a lesson to start from. The learner can skip the test, choose another lesson, and repeat the test later from the learn tab. The test helps to choose a lesson. It is not an exam, and the UI says that it gives no official CEFR rating or certificate.

The rules are in `domain/placement/`: `nextPlacementQuestion`, `evaluatePlacement`, and `learningPath` are pure functions of the bundled catalog and the stored state.

## The test

The test looks for the last unit that the learner knows, like a search in a sorted list. It asks about one unit at a time:

- **Two right answers** mean that the unit is known. The test goes on with later units and never returns to earlier ones.
- **Two wrong answers** mean that it is not known. The test goes on with earlier units.
- One right and one wrong answer lead to a third question. When a unit has no more questions, it counts as not known.

The next unit is the middle one of those still possible, or the earlier of the two middle ones. Before anything is known it is the one at a quarter instead, because most learners who take the test are beginners and difficult questions discourage them. Within a unit the test prefers the skill that it has asked about the least in the whole test, so the result says something about every skill.

**The test has at most 20 questions, however many lessons the course has** (`MAX_PLACEMENT_QUESTIONS`). The first screen says how many there can be in this version; with the first six units it is 13. A consistent learner needs at most 14 questions in a course of 70 units, and a beginner 8. If the limit is reached, the start is the first unit after the last known one, so the app never assumes knowledge that was not shown. This happens only to learners with mixed answers, and the start can then be too early, because the last unit was not decided.

Every question has an "I don't know" choice, which counts as a wrong answer. A listening question also has "I can't listen now": it is then left out, as if it had not been asked, and no other listening question follows. Correct answers and the text of what was heard are not shown during the test. Going back and answering differently can lead to other questions.

Each content file lists its questions in `placement`. They are ordinary lesson exercises with choices, because choices are quick and need no typing. Every unit needs at least three, two of them without listening.

## Skills

Each skill has its own result: correct answers, all answers, and the first lesson with a wrong answer. There is no overall score. A skill without answers is shown as not assessed, never as zero, and does not affect the suggestion.

## Suggested start

Each lesson gets one of three states from the answers about it:

| State | Condition |
|---|---|
| Confirmed | There are answers and all are correct |
| Gap | At least one answer is wrong or "I don't know" |
| Not checked | There are no answers |

**The suggested start is the first lesson that is not confirmed, among the lessons after the last known unit.** The app shows the reason:

| Situation | Suggested lesson |
|---|---|
| No test | The first lesson |
| The lesson has a gap | That lesson, with the skills that had wrong answers |
| The lesson was not checked, but later lessons of its unit have a gap | That lesson, with the skills that had wrong answers in the unit |
| Neither the lesson nor its unit was checked | That lesson, because the app does not assume it is known |
| The last unit is known | The last lesson |

Lessons with answers are marked in the path. The others are not, because the test skips most of a long course.

**Answers from the first version of the app** come from a fixed test about every lesson. They are still read by its rule: the suggested start is the first lesson in the whole path that is not confirmed. `adaptive` in the stored state tells them apart. The chosen start never changes by itself.

## The learner's path

- The path is grouped into levels and units. It opens at the next lesson, with only its unit unfolded.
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
| `adaptive` | Whether `answers` come from the adaptive test. Missing in files of the first version, which means no |

Only facts are stored. Results are recalculated from them, and IDs that are not in the catalog are ignored. An unfinished test survives rotation and Android closing the app in the background, but not a restart by the learner.

## Limitations

- Two or three questions about a unit are weak evidence. A lucky guess or a slip moves the start, so it is easy to change.
- The test assumes that whoever knows a unit knows the earlier ones. Somebody with uneven knowledge can get gaps before the start. Those lessons stay open in the path.
- Multiple choice measures recognition, not recall or speaking.
- The questions are also lesson exercises, so the learner meets them again.
- The thresholds are a design choice. They have not been checked with learners.

## Extending

- **New units:** mark at least three of their exercises for the test ([AUTHORING.md](AUTHORING.md)). The rules need no change.
- **Reviews:** the test does not change the review schedule. Lesson results and reviews are stored separately, by the same IDs; see [LESSONS.md](LESSONS.md) and [REVIEWS.md](REVIEWS.md).
