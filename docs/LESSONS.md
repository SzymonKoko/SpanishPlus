# Lessons and sessions

A lesson from the learning path opens as a session that fits the time the learner has. The rules are pure functions in `domain/lesson/`; the screens in `ui/lesson/` only draw what the content and these rules give them. Everything works without a network connection.

| Part | Where |
|---|---|
| What a session contains | `assembleSession` in `SessionPlan.kt` |
| Moving through a session | `Session.kt` |
| Checking an answer | `evaluate` in `AnswerEvaluation.kt`, text comparison in `AnswerText.kt` |
| What is stored | `LessonProgress.kt` |
| One layout per exercise type | `ExerciseContent.kt` |

## Steps of a session

| Step | Contents |
|---|---|
| Due review | Recall cards for due words and phrases |
| New material | Cards for new words, phrases, and grammar, mixed with matching, cloze, and multiple choice about them |
| Input | Listening and reading questions, dialogues, and translation into Polish |
| Output | Translation into Spanish and sentence ordering |
| Retrieval check | The lesson's recall cards, then recall cards for its other words and phrases, starting with those not yet produced |
| Extra | Optional, offered when the session is finished |

- An exercise appears only after everything it practises was shown.
- A dialogue with a listening question is heard before it is read.
- A dialogue with a reading question is first read together with the question. Its translation appears after the answer.
- A wrong answer brings the exercise back once, at the end of the session.
- "I don't know" is available for every exercise with an answer to check, so nobody has to guess.

The due items come from the review scheduler, the most urgent first. When nothing is due, there is no review step and the lesson gets the whole time. [REVIEWS.md](REVIEWS.md) describes the schedule and the review tab, which uses the same steps without a lesson.

## Time

The default is the daily goal ([MOTIVATION.md](MOTIVATION.md)). The learner can choose from 5 to 60 minutes for each session. Durations are rough estimates per activity, such as 20 seconds for a new word and 40 for a translation. Exercises repeated after a wrong answer are not counted.

| | Up to 10 minutes | Longer |
|---|---|---|
| Due reviews | May take the whole session | A third. If more is due, enough for half of it, but at most 80% |
| Lesson | What still fits | What fits after reviews |
| Retrieval check | 15% of the time left after reviews, at most 3 minutes | The same |
| Extras | None | Offered if at least 2 minutes are left |

The share of reviews grows with what is due because otherwise the due items of a long course would pile up without end; [SCALE.md](SCALE.md) has the numbers. At least a fifth of the time always stays for the lesson.

A lesson that does not fit is continued in the next session. If reviews leave less than 2 minutes, the lesson is not touched. The home screen then offers only the reviews, for as long as the goal allows, and says that the lesson comes next.

Extras are, in this order: due reviews that did not fit, exercises from other lessons whose last result was wrong, recall of this lesson's remaining words, and other exercises answered before. When these run out, the learner can go on to the next lesson. One of the first 14 lessons is estimated at 7 to 16 minutes, and a lesson with 15 to 20 new words, as in issues #21 and #22, at 19 to 23 minutes, so 30 minutes usually means extras or a second lesson.

The numbers are in `SessionConfig` and `secondsFor`. They are a starting point and have not been measured with learners.

## Checking answers

Every attempt shows the correct answer, and an explanation when the content has one.

| Type | Correct when |
|---|---|
| Recall card | The learner rates the recall as hard, good, or easy, not as forgotten |
| Translation, cloze | The text matches an accepted answer by the rules below |
| Matching | Every pair is right. The wrong pairs are named |
| Sentence ordering | The order is the stored one or one of `alternativeOrders` |
| Multiple choice, listening | The chosen answer is the correct one. If the text of a listening exercise was shown first, a right answer is stored as `with-transcript` |

### Typed Spanish

| Difference | Result | Reason |
|---|---|---|
| Case, spaces, punctuation, missing `¿` or `¡` | Correct | They do not show whether the learner knows the words. The solution still shows them |
| Missing accent: `Como te llamas` | Accepted with a visible note, stored as `accent-slip` | A spelling mistake in a known word |
| Missing accent that makes another word: `esta` for `está` | Wrong, with a note | It has a different meaning |
| Added or moved accent: `trabajó` for `trabajo` | Wrong, with a note | It is usually a different form |
| `n` for `ñ`: `anos` for `años` | Wrong, with a note | `ñ` is a separate letter |
| Words joined or split: `porque` for `por qué` | Wrong | It is a different word |
| Any other difference, including a one-letter typo | Wrong | One letter can change the person or the gender, as in `hablo` and `habla` |

- The words that change meaning without an accent are listed in `OTHER_WORDS_WITHOUT_ACCENT`: `bebe`, `de`, `el`, `esta`, `estas`, `mas`, `mi`, `se`, `si`, `te`, `tu`. Extend the list when new content needs it.
- Question words such as `donde` are not on the list. Inside a question they cannot be taken for another word, so a missing accent is only a slip.
- `á é í ó ú ñ` have their own buttons above "Sprawdź", which stay visible with the keyboard open, so a Polish keyboard is enough. Keyboard corrections are turned off, but some keyboards still show suggestions.
- Synonyms and optional words are never guessed. A natural answer that is missing has to be added to `acceptedAnswers`.

### Typed Polish

Case, spaces, and punctuation are ignored, and so are missing Polish letters: `slychac` counts as `słychać`. The exercise checks whether the learner understands Spanish. Different words are wrong.

## Stored progress

`LessonProgress` is kept in its own DataStore file, `lesson_progress.json`, apart from the placement state, the settings, and the bundled content:

| Field | Meaning |
|---|---|
| `introduced` | IDs of new items that were shown |
| `results` | The first answer in the latest session: `correct`, `accent-slip`, `with-transcript`, or `wrong`. The key is the exercise ID, or the word or phrase ID for a recall card made for that item |
| `completed` | Lessons that were completed at least once |

- Every step is saved at once. After closing the app in the middle, the lesson continues with what is left.
- A repeated attempt within a session does not change the result, because the solution was just shown.
- A lesson is completed when everything was shown and every exercise was answered, right or wrong. The status is calculated, not stored. If an update adds exercises to a lesson, it is open again until they are done. `completed` keeps what the learner achieved.
- The next lesson in the path is the first one that is planned and not completed.
- Repeating a completed lesson asks its exercises again, starting with those that went wrong.
- **When saving fails,** the learner can go on. Unsaved results are kept and sent again with the next step, the last screen has a button to try again, and leaving asks for confirmation first.
- Rotation and Android closing the app in the background also keep the current step, a half-finished answer, and unsaved results.
- If an app update makes that kept session unreadable, the lesson starts again from the stored progress. Unsaved results are recovered separately when they can still be read.

There are no dates or attempt counts here. Shown words and phrases and every recall also go to the review database; see [REVIEWS.md](REVIEWS.md). Everything the learner does goes to the learning log with its date; see [MOTIVATION.md](MOTIVATION.md).

## Limitations

- Recall cards depend on an honest self-assessment.
- The clips are synthetic and nobody has checked them by ear. Speaking practice is separate and optional. See [AUDIO.md](AUDIO.md).
- Time estimates do not adapt to the learner.
- The Spanish text has not been reviewed by a native speaker. See [CONTENT_FORMAT.md](CONTENT_FORMAT.md).

## Extending

- **New exercise type:** add the payload as described in [CONTENT_FORMAT.md](CONTENT_FORMAT.md). The compiler then points to the places that need a case: `evaluate`, `phaseOf`, `secondsFor`, and `stepContent` with its layout. Add an `Answer` subclass only if none of the existing ones fits.
- **Stored names:** keep the serial names of `Outcome` and the names of `RecallRating`, because they are in stored data.
