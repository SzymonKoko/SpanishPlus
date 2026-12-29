# Daily goal, points, streak, and statistics

The home tab shows what to do today and how much is done. Points reward remembering and using Spanish, not tapping or time with the app open. The rules are pure functions in `domain/motivation/`; the records are in the review database. Everything works without a network connection.

## What an activity is worth

| Activity | Time for the goal | Points (XP) for a right first answer |
|---|---|---|
| New word, phrase, grammar note, or dialogue | Yes, once ever | None: there is nothing to answer |
| Recall of a word or phrase | Yes | 5 |
| Listening | Yes | 5 |
| Writing Spanish: translation, cloze, sentence ordering | Yes | 10 |
| Translation into Polish | Yes | 5 |
| Multiple choice, matching | Yes | 2: the answer can be guessed |
| Listening with the text shown | Yes | 2, like multiple choice. It does not count as listening |

- **Points are only for the first attempt of the day** at an exercise or word. After a mistake the solution is shown, so a later right answer earns no points that day.
- **Time counts when the answer is right in the end**, also after a correction, once a day for each exercise or word. A learner who makes mistakes still reaches the goal. "I don't know" alone, repeated guessing, and repeated rounds add nothing.
- A missing accent that is accepted as a slip counts as right.
- The placement test and speaking practice give nothing. The app cannot check them.
- What an answer was worth is stored with it. If the numbers change in a later version, nothing earned changes.

## Daily goal

The goal is 5, 10, 20, 30, 45, or 60 minutes, 30 by default. It uses the same time estimates as the session plan ([LESSONS.md](LESSONS.md)), not a clock. A planned session finished without gaps adds exactly its estimated time.

A change applies to the current day at once, so the learner can lower the goal on a busy day. Past days are not judged against any goal. When the goal is reached, the screen says that the learner can stop, and going on becomes an offer.

## Streak

- A learning day has at least one answer that earned points.
- The streak counts learning days. **Up to two days off in a row do not end it**, and they are not counted.
- After a longer break a new streak starts with the next learning day. The longest streak, the points, and the milestones stay. The home tab welcomes the learner back and does not mention a loss. The app never warns that a streak is about to end.

## Milestones

| For | Targets |
|---|---|
| Learning days, not necessarily in a row | 1, 7, 30, 100, 200, 365 |
| Different lessons completed | 1, 5, 10, 25, 50, 100, 150, 200, 250 |
| Due words and phrases recalled | 10, 100, 500, 1,000, 5,000, 10,000 |
| Listening exercises answered without the text | 10, 50, 200, 500 |
| Spanish written or put together | 10, 100, 500, 1,000 |

The progress tab shows the last earned and the next milestone of each kind. They are calculated, not stored. Everything they count can only grow, so an earned milestone cannot be lost or earned twice. For lessons, `LessonProgress.completed` remembers every lesson that was completed once. When an update adds an exercise, the lesson is open again in the path but still counts here.

## Statistics

The progress tab shows the last seven days with today at the end, so there is no empty Monday. New words and phrases, reviews of due items, and other practice are counted separately. A repeated attempt on the same day is not counted again.

## Turning it off

A switch in the settings hides points, the streak, and milestones. The goal, the plan, and the statistics stay. Counting goes on, so nothing is missing after turning them on again.

## Days and time zones

- A day is the same learning day as for reviews: local time, changing at 4:00 ([REVIEWS.md](REVIEWS.md)). It is stored with the answer and stays the same after travelling or a delayed save.
- Travelling west can bring back a day that already has records. New answers are added to it, and an exercise is still paid once for that day.
- Days later than tomorrow come from a wrong clock. They do not keep a streak alive. The learning on them was real, so they still count for totals and milestones: leaving them out would take back an earned milestone when the clock is corrected.

## Activity from before this feature

| What | Treatment |
|---|---|
| Recalls in the review history | They have real dates. The migration copies them, so they count for days, points, and the streak. A right one gives 15 seconds for the goal |
| Lesson results and shown material | Their dates are unknown. They count in the totals "from the beginning" and for lesson milestones, but give no points and appear on no day. The progress tab explains this |
| `ReviewItem.introducedDay` | Not used. For older items it is the day of an update, not of learning |

## Stored data

The table `learning_log` in `reviews.db` has one row per activity: content ID, time, learning day, kind, whether it was right, whether it was the first attempt of the day, goal seconds, and points. Rows are only added. The key is the content ID with the time, so sending the same record again after a failed save changes nothing.

- A session saves reviews, then the log, then the lesson progress. If one of them fails, all are sent again with the next step.
- The database returns one summary per day, so a long history stays quick to read.
- An unreadable log shows zeros and does not stop learning.
- The names of `LearningKind` are in stored data and must not change.

## Limitations

- The points, targets, and time estimates are a starting point. They have not been measured with learners.
- Recall cards depend on an honest self-assessment.
- Very fast or slow learners will see a difference between the estimate and their real time.
