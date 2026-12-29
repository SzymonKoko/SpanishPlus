# Design system

The visual language is called **Mercado**: a calm morning at a Spanish market. Olive green is for actions, orange is for progress, the page is pale green paper, and shapes are round. It is friendly without being noisy, because a learner reads here for half an hour a day.

This document says which part to use when. The exact values are in the code, in [`ui/theme/`](../app/src/main/java/io/github/szymonkoko/spanishplus/ui/theme/) and [`ui/components/`](../app/src/main/java/io/github/szymonkoko/spanishplus/ui/components/). Graphics are described in [ASSETS.md](ASSETS.md).

## Rules

1. Screens use tokens and shared components. No screen has its own color, font size, corner, or distance.
2. Nothing relies on color alone. A state also has a word, an icon, or a mark.
3. One primary button on a screen, for the one thing to do next.
4. A mistake is a normal part of learning: it is orange and says what to try, not red. Red is only for a technical failure, such as a full disk.
5. Decoration gives way. With a large font or a small screen, pictures disappear before any text or action does.

## Color

Material color roles, plus five in `MaterialTheme.extendedColors` for meanings Material does not have. The colors are fixed: the wallpaper of the phone does not change them, so the measured contrast holds.

| Use | Role | Light | Dark |
|---|---|---|---|
| Page | `background` | `#F0F4E3` | `#14190D` |
| Card, tile, text field | `surfaceContainerLowest` | `#FCFDF6` | `#212917` |
| Bottom bar | `surfaceContainer` | `#E5EDCF` | `#1B2212` |
| Letter key, disabled button, progress track | `surfaceContainerHigh` | `#DDE6C4` | `#2C3520` |
| Main text | `onSurface` | `#1E2613` | `#EAF0DB` |
| Note, icon that is not selected | `onSurfaceVariant` | `#4D5940` | `#BCC7A6` |
| Primary button, text button, selected tab | `primary` | `#3C5D17` | `#B9D987` |
| Highlighted card, chosen tile, icon badge | `primaryContainer` | `#D5E7B4` | `#37501B` |
| Border of something to tap | `outline` | `#6B7758` | `#8D9A78` |
| Progress and oranges, never text | `fruit` | `#D2590F` | `#FF9C5B` |
| Right answer | `success` on `successContainer` | `#1D5E39` on `#CFEBD3` | `#96DDA9` on `#1D472A` |
| Answer to try again | `retry` on `retryContainer` | `#8A3B0B` on `#FFE3CF` | `#FFB88C` on `#532A10` |
| Technical failure | `error`, `errorContainer` | `#B3261E`, `#F9DEDC` | `#FFB4AB`, `#6A1B16` |

### Measured contrast

The limits are those of WCAG 2.2 AA: 4.5 for text, 3 for icons, borders, and progress. `ContrastTest` measures every pair in both themes, so a changed color cannot break this unnoticed.

| Pair | Light | Dark |
|---|---:|---:|
| Main text on the page / on a card | 14.0 / 15.3 | 15.3 / 12.9 |
| Note on the page / on a card / on a highlighted card | 6.7 / 7.3 / 5.7 | 10.1 / 8.5 / 5.1 |
| Label on the bottom bar | 6.2 | 9.2 |
| Primary button | 7.6 | 8.5 |
| Disabled button | 5.7 | 7.2 |
| Text button on the page / on a highlighted card | 6.8 / 5.8 | 11.4 / 5.7 |
| Heading of a right answer / of one to try again | 6.1 / 6.3 | 6.7 / 7.3 |
| Border on the page / around a card color | 4.3 / 4.7 | 6.0 / 5.0 |
| Orange on the page / on the goal card / on its track | 3.6 / 3.1 / 3.1 | 8.7 / 4.4 / 6.2 |

A plain card is only slightly lighter than the page. That is fine, because a card without a border is never something to tap.

## Typography

The font of the phone. It has all Polish and Spanish letters, adds no file, and follows the learner's own choice. Hierarchy comes from size and weight.

| Style | Size / line | Use |
|---|---|---|
| `displaySmall` | 34 / 40, bold | The daily goal, the one big number on the home screen |
| `headlineMedium` | 28 / 34, bold | Title of a screen, a new Spanish word |
| `headlineSmall` | 24 / 31, medium | The question or sentence to answer |
| `titleLarge` | 21 / 28, semibold | Translation of a new word, title of a level |
| `titleMedium` | 17 / 24, semibold | Title of a section or card |
| `titleSmall` | 15 / 21, semibold | A detail that stands out |
| `bodyLarge` | 17 / 25 | Text to read, answers |
| `bodyMedium` | 15 / 21 | Notes |
| `labelLarge` | 16 / 22, semibold | Buttons |
| `labelMedium`, `labelSmall` | 13 / 18, 12 / 16, medium | State of a tile, bottom bar |

## Spacing, sizes, and shapes

| Token | Value | Use |
|---|---|---|
| `Spacing.xs` / `sm` / `md` | 4 / 8 / 12 dp | Lines that belong together / tiles, buttons, rows / parts of a card |
| `Spacing.lg` / `xl` | 16 / 24 dp | Parts of a screen, inside of a card / before a new section |
| `Spacing.screen` | 20 dp | Edge of the screen |
| `Sizes.touchTarget` / `button` | 48 / 52 dp | Smallest thing to touch / main buttons and answers |
| Shapes `small` / `medium` / `large` / `extraLarge` | 16 / 20 / 24 / 26 dp | Text field / tile / card / button and goal card |

Buttons and tiles have a minimum height, never a fixed one, so a label can take two lines.

## Components

| Component | Use |
|---|---|
| `PrimaryButton` | The next step. At most one on a screen, full width. After a failed save it is the new try. |
| `SecondaryButton` | Another way on, as good as the primary one. |
| `TonalButton` | An action on the content next to it, such as playing a clip. |
| `QuietButton` | A way out or a small change. |
| `AppCard` | A group of facts. Its `CardTone` is plain, highlight (what matters today), success, retry, or error. |
| `InfoRow`, `IconBadge` | One fact with its icon. |
| `UnitHeader` | The title of a unit. A tap shows or hides its lessons; the arrow and, for a screen reader, words say which. |
| `RadioRow`, `Tile`, `MinutesPicker` | Things to choose from. Chosen: a filled radio button, a word, or a check mark, besides the color. |
| `OrangeProgress` | The daily goal: six oranges that fill up one segment at a time. |
| `ProgressBar` | A part of a whole: a session, or one day next to the longest day. Any progress shows, so a very small part looks a little larger. |
| `Heading`, `SectionTitle`, `Body`, `Note`, `AppText` | Text with its style and language. |
| `Illustration` | A decorative picture above the text that says the same. |
| `ScreenScaffold`, `ScreenWithActions` | Layout of a tab, and of a step with its actions fixed at the bottom. |

### Representative states

- **Home:** the highlighted goal card, the plan as `InfoRow`s, one primary button, then points and the week.
- **Exercise:** the step and progress bar, the task, the answer, and the actions at the bottom. "Sprawdź" is disabled but readable until the answer is complete.
- **Feedback:** a success or retry card with an icon and a heading in words, then the right answer.
- **End of a session and no reviews:** an illustration, the result in words, and what can be done next.
- **Failed save:** an error card above the actions with the reason; the answer stays on the screen.

## Light and dark

The theme follows the phone; there is no switch in the app. Dark is not an inversion: cards stay lighter than the page, the orange becomes softer, and text on buttons becomes dark. Check every new screen in both.

## Accessibility

- **Language:** Polish text goes through `AppText` or `polish()`, Spanish through `spanish()`. A screen reader then changes its voice, also on a phone set to another language. Never use a plain `Text` with a string.
- **Font up to 200%:** content scrolls and buttons grow. Bottom-bar labels grow only until the longest one fills its place, because a cut label hides what the tab is; all of them keep one size. Tables of three columns become rows.
- **Keyboard:** the row of Spanish letters and "Sprawdź" are fixed above the keyboard, and the question scrolls.
- **Matching:** a paired tile says which word it is paired with, not only the number of the pair.
- **Sentence ordering:** the sentence built so far is announced once after every change, and the words are not read again one by one.
- **Decoration:** icons next to text, oranges, and illustrations have no description, because the text says the same.

### Known limits

- Descriptions of buttons and states ("Posłuchaj: …", "para 1, razem z: …") are plain strings in Android and cannot carry a language. A Polish voice reads the Spanish word in them.
- In sentence ordering, TalkBack moves to the top of the screen after a word is removed, because the focused tile is gone. The new sentence can then be cut off; the learner can read it by touching the sentence.
- TalkBack was tried only on the emulator, on the home screen and in the matching and ordering exercises, by reading its on-screen text. Nobody has listened to it, gone through a whole lesson with it, or tried a physical phone.

## Adding or changing something

1. Look for a component first. Add a new one only when a second screen needs it or when it carries a rule from this document.
2. A new color needs a role, both themes, a pair in `ContrastTest`, and a row above.
3. Look at the screen in light and dark, at 100% and 200% font size, on a small screen (360 × 640 dp), and with the keyboard open. [DEVELOPMENT.md](DEVELOPMENT.md) has the commands.
