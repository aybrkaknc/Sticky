# Sticky design foundation

[Turkish version / Türkçe sürüm](DESIGN.tr.md)

One page that fixes how Sticky looks and behaves. When a screen needs something this page does not cover, extend the kit first, then the screen.

Source of truth in code: `ui/kit/StickyKit.kt` (tokens), `ui/kit/StickyType.kt` (type), `ui/theme/` (color schemes), `ui/components/` (components).

## 1. Principles

1. **Sticker, not form.** The app makes stickers, so the UI looks like one: hard edge, flat color. Buttons, cards and dialogs have no shadow; snackbars, text fields and sticker titles (also inside dialogs) keep a hard offset shadow. No soft elevation, no gradients, no blur.
2. **One look in both themes.** Every token resolves from the theme. A screen never hardcodes black, white or a hex value for chrome.
3. **Image first.** Where the user works on an image (editors), the chrome steps back: dark canvas, small controls, content large.
4. **Few steps, no surprises.** One main action per screen, reversible actions run at once, destructive actions ask once.
5. **Two languages, always.** Every user-facing string exists in `values/strings.xml` and `values-tr/strings.xml`. Layouts must survive the longer string.

## 2. Color

| Role | Light | Dark | Use |
| --- | --- | --- | --- |
| Background / surface | `#FFFBFF` | `#121014` | Screen |
| Surface container | `#F9F1EA` | `#1C1A1E` | Cards, text fields, settings groups |
| Surface container high | `#F3EBE4` | `#26242A` | Secondary buttons, sheets |
| Amber (`StickyKit.Amber`) | `#FFB872` | `#FFB872` | Primary button fill, title. Same in both themes |
| Primary | `#8B5000` | `#FFB872` | Text and icons that need the brand color (section headers) |
| On surface | `#201B16` | `#EBE0D9` | Body text |
| Ink (`StickyKit.ink`) | black | `#2C2831` | Borders |
| Shadow (`StickyKit.shadow`) | black | amber `#FFB872` | Offset shadows on snackbars, text fields and titles (not on buttons, cards and dialog panels). The sticker title uses `DeepAmber` `#6A3C00` in dark |

Rules:

- Chrome colors come from `MaterialTheme.colorScheme` or `StickyKit`. Literal `Color.Black`, `Color.White` and hex values are allowed only for image overlays (scrims, labels on photos) and inside the editor palette.
- Editors use `EditorColors` (always dark). Do not add new greys there; extend `EditorColors`.
- Text on a fill: black on amber, `onSurface` on neutral fills. A custom fill picks black or white by luminance (`StickyButton` does this).
- Error and warning colors come from `colorScheme.error` and `tertiary`. Do not invent a red.
- No dynamic (wallpaper) theme. The brand color must stay fixed.

## 3. Shape, border, shadow

| Token | Value | Use |
| --- | --- | --- |
| `Border` | 3 dp | Buttons, cards |
| `Shadow` | 5 dp | Offset for snackbars |
| `TileBorder` | 2 dp | Text fields, settings groups, small tiles |
| `TileShadow` | 3 dp | Offset for text fields |
| `PRESS_SCALE` | 0.97 | Press feedback on buttons and cards |

- Corners are square for anything with a border.
- Rounded corners are allowed for: image thumbnails inside a card, scrims and chips over images, sheets and dialogs from Material, circular progress and avatars.
- Pressing a bordered control shrinks it to `PRESS_SCALE` (`PRESS_MS` 120) and ticks the haptic. Cards also hold the click for `RELEASE_MS` 190 so the press finishes before the screen changes. Buttons and icon buttons fire at once. New bordered controls reuse `StickyButton` or `StickyCard`.
- Selected state on a card: `primaryContainer` fill. Never a thicker border.

## 4. Typography

Font: Poppins. Use the three kit styles for titles and the Material scale for body.

| Style | Size | Use |
| --- | --- | --- |
| `StickyType.B1` | 28 sp bold | Screen title |
| `StickyType.B2` | 20 sp semibold | Card or section title |
| `StickyType.B3` | 16 sp semibold | Entry title, field label |
| `bodyLarge` / `bodyMedium` | 16 / 14 sp | Body, descriptions |
| `bodySmall`, `labelSmall` | 12 / 11 sp | Counts, hints. Smallest allowed size is 11 sp |

- Buttons: uppercase, 16 sp, letter spacing 2 sp. The accessibility label keeps the original case.
- Heading family, one per level: B1 `StickerTitle` (amber fill, black outline, themed shadow; home and pack screens, and dialog titles at B2 size; the home title is lowercase with a star badge whose black outline is a thin 1.5dp; `StickerTitle(ripple = true)` (home and pack screens) turns a tap into a 1500 ms water ripple of light and dark rings that spreads from the tap point and shows only inside the letters and the star), B2 `StickerLabel` (amber label with border and offset shadow; settings group headers; it keeps vertical padding equal to `Border` so descenders such as g, p and y stay inside the border), B3 `StickerMark` (small amber square marker before the text; `StickyTextField` labels). Settings entry titles, card titles and other screen titles stay plain.
- Pack card: two rows, no publisher line. Row one is the tilted tray icon and the sticker-style name. Row two is a fan of up to seven slots (1.5dp borders, dashed for empties) (the pack's first stickers, the rest dashed empties; fewer on narrow cards, never fewer than three), overlapped so the fan fills the row up to 12dp short of a straight, untilted amber plus tile pinned to the right. The plus tile reads `+N` once the pack holds more stickers than slots. Pressing the card sends a water ripple (light and dark rings, 900 ms) from the touch point across the plus tile only; releasing makes the tile spring out with a quarter turn (520 ms, peak 1.25).
- Do not set `fontSize` in a screen. Pick a style. If none fits, add one to the kit.

## 5. Spacing

Scale: **4, 8, 12, 16, 24 dp.** Screen edge padding is 16 dp. Gap inside a card 8-12 dp. Gap between cards 10 dp (existing, keep). Bottom action bar sits 16 dp from the edge.

Off-scale values in the code today (6, 10, 14, 22 dp) are tolerated where they exist. Do not add new ones.

## 6. Components

Use the kit component first.

| Need | Component | Notes |
| --- | --- | --- |
| Main or secondary action | `StickyButton` (`secondary = true` for the quiet one) | One amber button per screen section |
| Screen primary action | `BottomActionBar` | Pinned, same label style |
| Card | `StickyCard`, `PackCard` | Long press opens the context menu |
| Text input | `StickyTextField` | Label above, counter near the limit |
| Settings | `SettingsGroup`, `SettingsEntry`, `SwitchSettingsEntry`, `EnumSelectorSettingsEntry` | |
| Top bar | `StickyTopBar` | Back left, at most two actions, rare ones in overflow |
| Menu item | `StickyMenuItem` | Icon plus text, always |
| Confirm | `ConfirmationDialog` | Title, one question, verb button |
| Dialog | `StickyDialog` | Flat bordered panel: tilted badge (amber, red when `danger`), sticker title, body, then `DialogButton`s. Confirm sits last, on the right |
| Limit or rule message | `StickyDialog` with an info badge | Says the limit and the current value, one OK button (pack size: 3 to 30 stickers) |
| Bottom sheet | `StickySheet` (`fullHeight` for tall ones) | |
| Progress bar | `StickyProgress` | Null progress slides a block |
| Tool button in editors | `ToolBarButton` | |
| Empty state | icon plus one sentence plus the screen's main action | Centered |

Also in the kit: `StickyTextButton` (quiet inline action), `DialogButton` (dialog action; `danger` paints it red), `StickyDialog` / `StickyDialogFrame`, `StickySheet`, `StickyProgress`. Circular progress stays stock.

## 7. Interaction and UX patterns

- **Navigation:** one activity, compose-destinations. Back is always top left. System back closes selection mode first.
- **Home tabs:** Sticker and GIF sit side by side as buttons and as pager pages. Swiping or tapping switches. The choice is remembered (`PackPreferences.gifTab`). The bottom action follows the tab ("New pack" or "New GIF pack").
- **Selection mode:** long press opens the menu (edit, select, delete). Selecting swaps the top bar for count plus delete and disables swiping.
- **Destructive actions:** always `ConfirmationDialog`, with the item count in the question. Undo-able actions (editor steps) need no dialog and get undo and redo.
- **Progress:** work longer than about half a second shows progress in place. Never block the screen without a way out.
- **Errors:** say what failed and what to do. No stack traces, no raw exception text. A limit that blocks an action (pack size) opens a `StickyDialog` with the limit and the current value, not a snackbar.
- **Editors:** dark canvas, tools in a bottom bar, parameters in a panel, sheets for choices. Leaving with unsaved work keeps a draft.
- **Feedback:** press shrink for bordered controls, toast only for results the user cannot see on screen.

## 8. Motion

Short and mechanical. Press shrink 120 ms with a haptic tick (`PressHaptic`). Button fill and label colors animate 150 ms. Cards delay the click by 190 ms, buttons do not. Screens slide in from the right and fade, 280 ms (`NAV_MS`). Dialogs fade and scale in, 160 ms. Lists use `animateItem`, images cross-fade (Glide). Pager and sheet motion use the Material defaults. No decorative animation.

## 9. Accessibility, language and copy

- Touch targets at least 48 dp. Contrast at least 4.5:1 for text. Check both themes.
- Every icon that acts has a `contentDescription`. Decorative icons use `null`.
- Sentence case for headings and labels. Buttons start with a verb. No terminal punctuation on labels, a full stop on descriptions.
- Turkish text uses correct characters (ç, ğ, ı, ö, ş, ü). Keep EN and TR in sync in the same change.
- Test every screen in light, dark, English and Turkish before merging.

## 10. Migration status

Done: `StickyDialog` (and `StickyDialogFrame` for custom layouts), `StickyTextButton`, `StickySheet`, `StickyTextField` for every text input, `StickyProgress` for every linear bar, compact `StickyButton` in editors.

Left:

1. **Editor rounding.** About 70 `RoundedCornerShape` uses in editors. Decide per use: keep for scrims and chips, square for tiles and tool buttons.
2. **Spacing and type literals.** Replace off-scale dp and raw `fontSize` with scale values and styles when a file is touched. No mass change.
3. **Screenshot tests.** `Screenshots.kt` covers Home, GIF tab, New pack, Settings, theme dialog, pack menu, delete dialog and a pack with stickers, in light and dark, English and Turkish. Add the editors.
4. **Remaining feedback and sheets.** Move the toasts that are still used to `StickySnackbar`, add the open and close animation to sheets, and make `VideoRangePicker` use `StickyDialogFrame`.
5. **Flat controls check.** Buttons, cards and dialogs lost their shadows. Look at every screen once in light theme and in Turkish, then at the red delete dialog in dark.
