# Reviews and learning history

Words and phrases from lessons come back for active recall at growing intervals. Each has its own schedule, by its stable content ID. The rules are pure functions in `domain/review/`; the database is in `data/review/`. Everything works without a network connection.

## When an item enters the schedule

- A word or phrase shown in a lesson is due on the next day. Grammar notes and dialogues are not reviewed.
- Only recall cards change a schedule. Other exercises often practise several words at once, so a mistake does not say which one was forgotten.
- **Items learned before the scheduler existed** keep their lesson progress. Their dates are unknown, so they become due from the first day on, 20 per day: first those last recalled wrong, then in path order.

## Scheduling

The model is inspired by SM-2. An item has an interval, an ease (starts at 250%, stays within 130–300%), a streak, and a lapse count.

| Rating | Next interval when due | Ease |
|---|---|---|
| Again | 1 day. It is a lapse if the item had been recalled before | −20 for a lapse |
| Hard | × 1.2, never shorter than before | −15 |
| Good | × ease, at least one day longer | No change |
| Easy | × ease × 1.3, longer than for good | +15 |

- With every answer good and on time, the intervals are 3, 8, 20, 50, 125, and 313 days. The limit is 365.
- **Overdue:** half of the delay counts as remembered time, up to twice the interval.
- **Early practice:** only the days that passed count, so a success on the day of the lesson changes nothing. A first answer of "easy" gives 4 days, because the learner probably knew the item. "Again" always brings it back tomorrow.
- A forgotten item also returns once at the end of the session. That second answer is not recorded.
- The most urgent items come first: those that waited longest compared with their interval. A short session takes the beginning of this list. One session has at most 240 items, about an hour; the app says how many are left for the next one.

## Days and time zones

- Due dates are local calendar days, not moments. The day changes at 4:00, so a session past midnight belongs to the same evening.
- After travelling, an item is due when its day starts in the new time zone.
- A schedule made more than one day in the future comes from a wrong clock. The item is then due and keeps its interval.

## Stored data

The Room database `reviews.db` has two tables for reviews, written in one transaction:

| Table | Contents |
|---|---|
| `review_item` | Introduced, scheduled, and due day, ease, streak, lapses, last rating |
| `review_history` | One row per recall: item, time, local day, rating, and whether it was due |

- Storing the same recall twice changes nothing, so a failed save is simply sent again.
- After a failed save the learner can go on. Unsaved ratings are kept with the day on which they were given.
- When the database cannot be read, the due list is built from the lesson progress, as for items learned before the scheduler. Stored schedules are never overwritten this way. Android replaces a damaged database with an empty one; the lesson progress is kept in another file.
- A third table, `learning_log`, holds the daily goal, points, and statistics; see [MOTIVATION.md](MOTIVATION.md).
- The schema of each version is in `app/schemas/`. A change needs a new version and a migration.

## Limitations

- The numbers are a starting point. They have not been measured with learners, and no interval sequence is best for everyone.
- Ratings depend on an honest self-assessment.
- Lessons passed over after the placement test are not scheduled until they are opened.
