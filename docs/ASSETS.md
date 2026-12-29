# Visual assets

How graphics are made, named, stored, and recorded. The visual language is in [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md); the approval gates are in [WORKFLOW.md](WORKFLOW.md).

## Kinds of assets

| Kind | Format | Size | Location and name |
|---|---|---|---|
| Interface icon | Vector drawable, 24 × 24 viewport, 2 px stroke, round caps and joins, black, tinted in code | 24 dp, 20 dp in a badge, 18 dp in a button | `res/drawable/ic_<what>.xml` |
| Launcher icon | Vector drawables: background color, foreground, and a one-color version for themed icons | 108 dp, with the subject inside the middle 66 dp | `res/drawable/ic_launcher_*.xml` |
| Small decoration | Drawn in Compose or a vector drawable, with theme colors | As needed | `ui/components/` or `res/drawable/art_<what>.xml` |
| Illustration | WebP with transparency, 960 × 640 px, below 80 KB | 240 × 160 dp | `res/drawable-xxxhdpi/illustration_<screen or state>.webp` |

- Only lowercase letters, digits, and underscores. A name says what the asset is for, not what it shows.
- One illustration file serves the light and the dark theme, so it has a transparent background and is checked on both.
- Illustrations are decoration: the text next to them says everything, so they have no content description. They leave the screen when the font is large.
- Master files (original PNG) are not kept in the repository. The brief below is enough to make the picture again.

## Adding a bespoke graphic

1. Write a complete brief below: purpose, subject, style, palette, composition, size and aspect ratio, background, output format, and use in the app.
2. The owner allows the use of ChatGPT through Claude in Chrome for the issue. Without that, leave the brief as open and report it.
3. Look at the result at its real size on a phone screen, in both themes. Check the edges, the palette, and the match with the other illustrations.
4. Show it to the owner, convert it, and record it in the register. The commit, the push, and the pull request need their own approvals.

Do not use stock pictures, artwork of other brands, flags, or pictures of real people. A brief must not contain private data.

## Illustration briefs

### Shared by all illustrations

- **Style:** flat vector-like illustration made of simple rounded shapes. No outlines, gradients, textures, or drop shadows; at most one darker tone for shading. Friendly and calm, not childish.
- **Palette:** olive green `#3C5D17`, leaf green `#8DB255`, light green `#D5E7B4`, orange `#EE7B30`, light orange `#FFD9A0`, lemon yellow `#F6C945`, cream `#FFF3DC`, coffee brown `#7A4A28`.
- **Composition:** one compact group in the middle, with about 8% free space on each side. Few details, readable at 240 × 160 dp.
- **Size:** 3:2 landscape, 1536 × 1024 px, shown at 240 × 160 dp.
- **Background:** fully transparent, without a floor, a backdrop, or a halo. The picture appears on `#F0F4E3` and on `#14190D`, so the outer edges must not be very dark or almost white.
- **Output:** PNG with an alpha channel.
- **Not allowed:** text, letters, numbers, logos, flags, people, animals, and tourist clichés.

### `illustration_placement`

- **Purpose and use:** the first screen of the placement test, above "Znajdź swój punkt startowy". It invites the learner to see what they already have.
- **Subject:** a small market stall with a striped orange and cream awning and three wooden crates in a row: one full of lemons, one half full of oranges, one with only a few olives.
- **Mood:** an inviting morning start.

### `illustration_session_done`

- **Purpose and use:** the end of a lesson or review session, above "Koniec sesji" and "Koniec powtórek". It shows a good result without confetti or trophies.
- **Subject:** a full wicker shopping basket with oranges, a lemon with a leaf, a loaf of bread, and an olive branch.
- **Mood:** satisfied and calm.

### `illustration_reviews_done`

- **Purpose and use:** the review tab when nothing is due. It tells the learner that a break is fine.
- **Subject:** an orange cup of coffee on a light green saucer, with two short wisps of steam and an orange slice next to it.
- **Mood:** a quiet break.

## Register

Every graphic in the app is listed here with its source. "Drawn for the project" means vector code written for this repository, without a source file from elsewhere.

| File | Source | Created | Notes |
|---|---|---|---|
| `illustration_placement.webp` (45 KB) | ChatGPT image generation, from the brief above | 2026-12-28 | See below |
| `illustration_session_done.webp` (41 KB) | ChatGPT image generation, from the brief above | 2026-12-28 | See below |
| `illustration_reviews_done.webp` (32 KB) | ChatGPT image generation, from the brief above | 2026-12-28 | See below |
| `art_lemon.xml` | Drawn for the project | 2026-12-28 | Goal card on the home screen |
| `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml` | Drawn for the project | 2026-12-28 | A slice of orange as a speech bubble |
| All other `ic_*.xml` | Drawn for the project | Issues #1–#20 | One style: 2 px stroke, round ends |

**The three illustrations** were made in one conversation through Claude in Chrome, on the owner's ChatGPT account, and the owner saw them and approved all three before they were added. No reference picture was used. The originals were 1536 × 1024 PNG files with an alpha channel. They were cropped to 3:2, cleaned of almost invisible pixels around the edges, scaled to 960 × 640, and saved as WebP with quality 82. Rights follow the OpenAI terms for output of the owner's account; pictures made by AI may not be protected by copyright everywhere, so others could use similar ones.
