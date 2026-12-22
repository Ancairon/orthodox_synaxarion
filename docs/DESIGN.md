# Orthodox Synaxarion | Ορθόδοξο Συναξάρι — Design Decisions

Native Android app (Kotlin, Jetpack Compose, Material 3) that shows the daily
Greek Orthodox Synaxaria offline, following the New Calendar (Church of Greece).

## Decisions

| # | Topic | Decision |
|---|-------|----------|
| 1 | App id / min SDK | `gr.orthodox.synaxarion`, minSdk 26 (java.time without desugaring) |
| 2 | UI language | ~~Greek + English following the device locale~~ superseded by #15 |
| 3 | Feast rules | `fixed` (month/day), `paschaOffset`, `sundayWithinDays` (Sunday inside a fixed date window) and a transfer rule (`beforePaschaMoveTo`, e.g. St. George to Bright Monday) |
| 4 | Sync semantics | Append-only plus a small per-entry `rev` (optional, default 1). Higher `rev` replaces the stored entry; nothing is ever deleted. The merge still applies to saint.gr entries; the batch download it was made for is removed (decision 83). |
| 5 | Attribution | Per-entry `source` field shown in the reader footer. ~~Seed entries are marked as sample text.~~ No seed since decision 83. |
| 6 | ~~Manifest URL~~ Places URL | ~~`BuildConfig.MANIFEST_URL`~~ superseded by decision 83: `BuildConfig.PLACES_URL` (`data/places.json` on GitHub `main`), overridable with `-PplacesUrl=...`. Not user-editable. |
| 7 | Notification timing | ~~Inexact only~~ superseded by #14 (inexact alarms ~24h ahead get up to a 1-hour window) |
| 8 | Season badge | Triodion, Great Lent, Holy Week, Bright Week, Pentecostarion, Apostles' Fast, Dormition Fast, Nativity Fast, Dodecaemeron, Ordinary time |
| 9 | Date range | 1900–2099 (Julian Pascha + 13 days). Pickers and navigation are clamped to this range. |
| 10 | Dependencies | Latest stable versions at creation time, verified by a real build |
| 11 | Tracking | This file. No SOW. |
| 12 | SDK | Android Studio's SDK (`~/Android/Sdk`), targetSdk 36 |
| 13 | compileSdk | 37.2 (Compose needs ≥ 37.1; required by the latest AndroidX/Compose/OkHttp releases); targetSdk stays 36 |
| 14 | Notification timing | Exact alarm (`setExactAndAllowWhileIdle`) when the user grants `SCHEDULE_EXACT_ALARM`; otherwise inexact (`setAndAllowWhileIdle`). Settings shows a row to grant it while it is missing. |
| 15 | UI language | Greek only. English strings removed; the app forces the `el` locale for its UI, dates and pickers. System dialogs still follow the device language. |
| 16 | Saint icon layout | Cards: fixed left slot with the saint icon, or the title's first letter in a tinted circle (Material You colors) when there is no icon. Reader: the first paragraph starts with a large colored drop cap. |
| 17 | Icon placement | Home cards, a larger icon at the top of the Reader, small icons in Search results |
| 18 | Icon storage | Sync downloads each icon once, crops a 256 px top square, stores it in app storage (fully offline). Files are named by a hash of the URL, so a changed URL downloads again; unreferenced files are deleted. |
| 19 | Fasting source | Computed offline by the calendar engine: periods + Wed/Fri rules + a small table of feast relaxations. Unit-tested day by day against saint.gr's computed fasting calendar. |
| 20 | Fasting typikon | Follow saint.gr exactly where traditions differ. |
| 21 | Fasting labels | Traditional terms: Αυστηρή νηστεία, Κατάλυση ιχθύος, Κατάλυση οίνου και ελαίου, Κατάλυση εις πάντα, Κατάλυση γαλακτοκομικών. Ordinary days show no label. |
| 22 | Fasting placement | Home chip next to the season badge and the first line of the daily notification. (The Reader date line was removed: the Reader shows only the saint.) |
| 23 | Vibrant colors | No library, no new palette generation: use the existing dynamic/fallback colors more boldly in the UI, in all themes including OLED (OLED keeps pure black backgrounds). |
| 24 | saint.gr source (all builds since decision 79) | On demand only: opening a day fetches its list (1 request), opening a saint fetches its text (1 request). Everything is cached; nothing is fetched twice. Search covers cached content only (saint.gr has no search of its own). |
| 25 | Sample data (all builds since decision 79) | Hidden: no bundled seed and no sample batches; only saint.gr content. Removed entirely by decision 83. |
| 26 | Code location | saint.gr code lives in the debug source set only; release builds bind a no-op source. Superseded by decision 79: saint.gr code is in the main source set. |
| 27 | Saints per day | All of them, in saint.gr's order. |
| 28 | Other years | saint.gr day pages always describe the current year, so they are fetched only for current-year dates. Other years show cached entries (assumed fixed until their own page says Pascha-based) with a note. |
| 29 | Back navigation | The reader is a separate activity (`ReaderActivity`), so opening it and going back, including the predictive back gesture, use Android's standard system animations. Tabs stay inside `MainActivity`. A notification tap opens the reader on top of the main screen. |
| 30 | Animations | Stock everywhere: no custom transitions. Tabs use the navigation library's stock transitions and stock predictive back; back from Αναζήτηση/Ρυθμίσεις returns to Σήμερα first, then exits. |
| 31 | Saint places: identity | Keyed by saint.gr entry id (`saintgr-<n>`). Each saint's record also stores its title and date rule, so the map can show saints that are not cached locally. |
| 32 | Saint places: data | Ordered points per saint: type `start` / `visited` / `end`, place name, lat/lon, optional note/century. The `end` point carries a manner of death: `peace`, `martyrdom` or `unknown`. Points are joined by a line in order. |
| 33 | Saint places: storage | One file, `data/places.json`, one saint per line; downloaded by sync. |
| 34 | Places editor access | Debug builds only (`app/src/debug`), like saint.gr. A fine-grained GitHub token (this repo only) is pasted once and stored encrypted on the device. Nothing is bundled in the APK. |
| 35 | Places editor entry | "Επεξεργασία χάρτη" button in the Reader top bar (debug builds only). |
| 36 | Adding a point | Long-press the map to drop a pin, or search a place name via OSM Nominatim (respecting its 1 req/s usage policy); then type the label. |
| 37 | Publishing edits | All edits pile up as commits in one open PR. When that PR is merged, the next save starts a new branch from `main` and opens a new PR. If the open PR was closed without merging, the next save also starts a new PR from `main` (the closed edits are dropped). |
| 38 | Map library | ~~MapLibre (Compose bindings)~~ superseded by #48 |
| 39 | Offline map | Viewed tiles are cached (MapLibre ambient cache). Default cache size (50 MB), no pre-download. |
| 40 | Map placement | Σήμερα: a toggle shows an interactive map card above the saint list, about the height of three saint cards, with an expand button to a full-screen map with filters (Σήμερα / date / range / all). Reader: a map card with its own toggle and an expand button (full-screen map of that saint). Both toggles are remembered. |
| 41 | GitHub repo | `Ancairon/orthodox_synaxarion` (public): code, releases (decision 76), synaxaria data and places. A build-time constant (like decision 6). Place edits go there as pull requests (decision 37). |
| 42 | Places on the device | `places.json` kept as a file in app storage and loaded into memory; no database table. |
| 43 | Saving without a repo | Edits are kept as local drafts, shown on the device at once, and pushed to the PR when the repo is reachable (next save or a "Αποστολή" button). |
| 44 | Marker tap | A sheet with name, date and places; an "Άνοιγμα" button only when the saint exists locally. |
| 45 | Multi-saint map | Every saint shows all its points joined by its line. Each saint gets its own colour and line pattern (solid, dashed, dotted, …). Saints without places are not drawn; the card says how many of the day's saints have no places, and shows a short message when none do. |
| 46 | Marker style | Start and visited points use the saint's colour (start hollow, visited filled). End points are coloured by manner of death (εν ειρήνη light blue — gold until #55, μαρτύριο red, unknown grey) with a ring in the saint's colour. A legend explains the colours. |
| 47 | Map theme | OpenFreeMap `liberty` in light mode, `dark` in dark/OLED mode. |
| 48 | Map library | MapLibre Android SDK (`org.maplibre.gl:android-sdk`) in an `AndroidView`, OpenFreeMap tiles; no API key, no Play Services. MapLibre Compose 0.21.0 ships without its native engine (the separate runtime needs Kotlin 2.5). |
| 49 | Σήμερα map toggle | A "Χάρτης" chip next to the season and fasting chips, not in the top bar, so the date title keeps its full width. |
| 50 | Journey lines | Each leg between two points is a smooth arc (quadratic curve, bulge 20% of the leg length), always bowing to the left of the direction of travel, instead of a straight segment. Map framing leaves extra room for the bulge. |
| 51 | Map credit | MapLibre logo and "i" button hidden; a small always-visible "© OpenStreetMap · © OpenMapTiles" text sits in the bottom-left corner of every map, as the OpenStreetMap licence and OpenFreeMap require. |
| 52 | Map legend toggle | A small round button in the top-left corner of every map (Σήμερα, reader, full map, editor) hides or shows the legend and saint key together. One remembered setting for all maps; shown by default. |
| 53 | Editor layout | Map fixed in the top 40%, place search always under it, then two tabs: "Κείμενο" (the saint's selectable text; selecting a word offers "Αναζήτηση τόπου" in the selection menu) and "Σημεία" (status, points, legend). Falls back to the summary, or a short message when the device has no text. |
| 54 | Editor save status | Each save or send outcome also shows once as a snackbar (with a close button), so it is seen from the Κείμενο tab; the status card in Σημεία stays. Quiet background sends on open only show failures. |
| 55 | Relics (λείψανα) | A fourth point kind "Λείψανα" (stored as `relics`), any number per saint, with the note for details. Marker: yellow `#FDD835` with the saint's ring; "εν ειρήνη" changes from gold to light blue `#4FC3F7` so the two are not confused. The journey arc continues through relics points in the listed order. |
| 56 | Editor map height | The editor map takes 30% of the screen (was 40%), so the place search and at least one result stay above the on-screen keyboard. |
| 57 | Churches on the map | Every map shows churches and monasteries (OpenMapTiles `poi` class `place_of_worship` or subclass `monastery`) from zoom 14, with the style's place-of-worship icon and the Greek name where available, in light and dark themes, under the saints' lines and markers. The map data records no religion, so mosques and synagogues show too. |
| 58 | Editor point form and motion | Tapping a search result flies the map to it (zoom 14, ~0.9 s) and shows a temporary white marker where the point will go; editing a listed point does the same. The point form opens beside the map instead of a dialog: map on the left, form on the right, in a row as tall as the map, with the form scrolling inside its column, so the saint's text keeps most of the room above the keyboard (on a phone a form stacked under the map left about two lines). In that narrow column the fields stack, the point types sit in a 2×2 grid and the death choices one per row; the date label stays on one line. The search field stays visible. When the map narrows, it moves to keep the pending point in view; a later pick or long-press moves it and keeps the typed name and note (an empty name takes the place name). While it is open only 2 results show. The editor lays out above the keyboard. Animations: map fly, results and form expand/collapse, legend fade (all maps), legend icon crossfade, tab crossfade, death choice expand, marker spring pop-in. |
| 59 | Point dates | Optional free-text date per point (e.g. "304", "περ. 304", "4ος αι."), stored as `date` and left out when empty; older app versions ignore it. Shown as a small label beside each dated marker while the legend is shown (fades with the legend toggle; overlapping labels are dropped), and after the point kind in the marker panel and the editor list ("Μαρτύριο · 304"). Editor: a "Χρονολογία" field beside the name. Place search unchanged: names exist only as stored in OpenStreetMap (e.g. "Chiesa dei Santi Geremia e Lucia"). |
| 60 | Map data robustness | A saint's line is drawn only when its path has two or more distinct places; a saint whose points are all in one place shows markers only. (One invalid line made MapLibre reject the whole data set, so no saint was drawn.) A unit test covers single-place saints. |
| 61 | Places pin on Σήμερα cards | A card whose saint has places shows a small map pin in its top-right corner; tapping the pin opens the saint's places sheet (decision 44). |
| 62 | Read saints | Opening a saint in the Reader marks it read for the current calendar year; read cards on Σήμερα are greyed. Marks from earlier years are ignored, so everything resets on 1 January. Stored in DataStore (no database change). No manual unmark. |
| 63 | Reading time | The Reader shows an estimated reading time under the title: words ÷ 200 per minute, rounded up, at least 1 minute; hidden while the text is missing. Not shown on cards. |
| 64 | Σήμερα cards | Title only: the summary is no longer shown on cards (it filled in once a saint was read). Notification and Search still use it. |
| 65 | Reader overscroll | A text shorter than the screen still stretches on drag, like a long one. Only the content moves; the bars stay. |
| 66 | Namedays source | [alexstyl/Greek-namedays](https://github.com/alexstyl/Greek-namedays) (Unlicense), bundled and offline, plus our own fixes: Γεώργιος (23/4, Bright Monday when earlier) and Μάρκος (25/4, Bright Tuesday when earlier) added, empty groups dropped, missing accents added. |
| 67 | Transfer rule | A fixed feast with `beforePaschaMoveTo = N` moves to Pascha + N when its fixed date falls before that day. Same as before for N = 1 (St George); for N = 2 it gives St Mark's Bright Tuesday also when 25/4 is Bright Monday (e.g. 2022). Refines decision 3. |
| 68 | Namedays on Σήμερα | A chip next to the fasting chip: "Γιορτάζουν: …" with each group's main name; tapping it opens a sheet with every name, short forms included. On All Saints (Pascha + 56): "Αγίων Πάντων · όσοι δεν έχουν δική τους γιορτή" instead of the long list. Days without names show no chip. |
| 69 | Nameday notification | A separate notification at the daily notification's time, under the same switch. Collapsed: as many main names as fit; expanded: all main names. Same All Saints text. No names, no notification. |
| 70 | Editor: tap places | In the places editor, tapping a church/monastery or a country capital on the map puts the point there with its name filled in, like a search result (decision 58). Other maps ignore these taps. |
| 71 | Shared places | A place used by 3 or more saints (same name, within ~25 km: one city can be geocoded several km apart), counted over all saints, gets an extra marker drawn on top of the saints' markers: white with a dark ring and the number of saints (in dark/OLED: dark fill with a white ring). Tapping it opens a sheet listing those saints; each opens its places sheet. Shown on the full map only (every filter, and the one-saint map), never on the inline map cards or in the places editor, where a count of saints the map does not show was confusing. |
| 72 | Inner-screen frame | On every screen the top bar and bottom bar form one solid frame around the content, which sits in a rounded "screen" with inverted (concave) corners where it meets the bars. No shadow. Content is clipped at the frame instead of scrolling under a fading bottom bar. Frame colour: `surfaceDim` in light mode (cards are close to `surfaceContainer`, which hid the bottom corners), `surfaceContainer` in dark mode, the background black in OLED, so the frame stays invisible there. The Σήμερα chips have plain 8 dp rounded corners (concave chip corners were tried and dropped). |
| 73 | Tap to zoom | On the full map: tapping a saint's marker or line fits the map to that saint's whole journey and opens its sheet; so does picking a saint in a shared-place list, even one the filter does not show (decision 75). Tapping a place in a saint's places sheet closes the sheet and flies to it at street level (zoom 14, where churches show). The inline map cards are previews (decision 74), so a place tapped in a sheet opened from Σήμερα or the reader opens the full map flown to that place. |
| 74 | Map previews | The map cards on Σήμερα and in the reader no longer pan, zoom or take saint taps, so a swipe over them scrolls the page; any tap opens the full map (that day's, or the saint's). |
| 75 | Full-map navigation | A "show all" button fits every saint again. A tap over several saints lists them to pick from. Once a saint is picked the other saints fade, its points are labelled with place name, reason and date, and its journey is fitted into the part of the map above the sheet. The pick outlasts its sheet, so the map can be explored: a chip with the saint's name at the top reopens the sheet, and its × shows every saint alike again; a filter that drops the saint clears it. A saint picked in a shared-place list that the filter does not show is drawn on the map for as long as it stays picked; clearing it, picking another saint or changing the filter removes it. ‹ › beside the date chip step one day when a single day is shown; the chip then shows that day's date. A "Άγιοι" button opens a searchable list of the saints on the map; picking one acts like tapping it. Rotation and tilt gestures are off on every map. |
| 76 | App updates from GitHub | Release builds check the latest GitHub release of `Ancairon/orthodox_synaxarion` (the app's own repo, which also hosts its data and places) (build property `updateRepo`) weekly in the background (WorkManager, network required) and on demand from Ρυθμίσεις → Ενημερώσεις εφαρμογής, which also has an on/off switch for the weekly check (on by default) and shows the installed version. A newer release (tag `vX.Y.Z`, compared with `versionName`) shows a notification once per version, or a message in Ρυθμίσεις after a manual check; both open the release page in the browser, and the user installs the APK there (no install permission). Debug builds neither check nor show the section. Releases: one click on the Release workflow's "Run workflow" button (pick patch, minor or major; it increases the latest tag), or pushing a tag `vX.Y.Z`, runs a GitHub Actions workflow that builds the release APK with `versionName = X.Y.Z` and `versionCode = X·10000 + Y·100 + Z`, signs it with a keystore kept in the repo's secrets, and publishes it as that tag's release. Locally, release builds are signed only when the keystore is configured (environment variables or `local.properties`). |
| 77 | Debug build beside release | Debug builds use the app id `gr.orthodox.synaxarion.debug` and the name "Συναξάρι (debug)", so the maintainer's phone holds both: the GitHub release (self-updating, what users get) and the debug build (saint.gr and the places editor), installed over USB. |
| 78 | Notification permission | On Android 13+ the app asks once, on first launch, for permission to post notifications (daily synaxarion, namedays, app updates). If it was refused, Ρυθμίσεις → Ενημερώσεις εφαρμογής shows a button that asks again or, when Android no longer allows asking, opens the system settings. |
| 79 | saint.gr in every build | Release builds read saint.gr on demand exactly like debug builds (decisions 24, 27, 28), so the public app has the real content; credited everywhere (decision 80). Sample entries seeded by release 1.0.0 are deleted on start (saint.gr entry ids all start with `saintgr-`). The places editor stays debug-only (decision 34). |
| 80 | Credits | Ρυθμίσεις → Σχετικά lists each source with a link: saint.gr (texts, icons, day lists, fasting typikon), OpenStreetMap contributors (ODbL), OpenFreeMap, OpenMapTiles, MapLibre, alexstyl/Greek-namedays, and the app's source code. Every map shows "OpenFreeMap · © OpenMapTiles · © OpenStreetMap"; the Reader shows "Πηγή: saint.gr" per saint; the editor's place search credits Nominatim / OpenStreetMap; `namedays.json` carries its source; the README lists all of them. |
| 81 | No location permission | The app never uses location. MapLibre's manifest declares `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION` for its optional position display, so the app manifest removes both at merge time. Showing the user's position on a map would need them back. |
| 82 | Settings: data section | Titled "Δεδομένα". Shows "Αποθηκευμένοι άγιοι: N" (saint.gr entries cached on the device, available offline) and "Χάρτες: N άγιοι" with "Τελευταία ενημέρωση" (time of the last successful places download, background or manual). Counts are of published places only, not local drafts. The button is "Ενημέρωση χαρτών"; its result says how many saints' places were added, changed or removed ("Ενημερώθηκαν N άγιοι"), "Καμία αλλαγή", or that the check failed. A failed places download fails a manual run and is retried by the daily run; icon failures stay silent. The manual run has no network condition, so offline it fails at once instead of waiting; the daily run still waits for a network. |
| 83 | Sample data system removed | The bundled seed, the remote manifest and batches (`data/manifest.json`, `data/batches/`), the batch downloader, the `usesSampleData` switch and their stored settings are removed: every build reads saint.gr (decision 79). The daily job downloads missing icons and `places.json`. Removing samples that release 1.0.0 seeded stays at start-up for now, to be dropped in a later release. 1.0.0 itself can no longer sync; it still gets the update notice (decision 76). |

## Calendar engine

- Pascha: Julian Pascha via Meeus's algorithm, converted to the civil (Gregorian)
  calendar by adding 13 days (valid 1900–2099).
- Revised Julian dates equal Gregorian dates until 2800, so fixed feasts map
  directly to civil dates.
- Feb 29 entries are read on Feb 28 in non-leap years.
- SQL only pre-filters candidate rows for a date; `OrthodoxCalendarCalculator`
  decides whether a rule occurs on that date.

## Entry format

The shape every cached entry has; saint.gr content is converted to it (decision 83 removed the seed and remote batches):

```json
{
  "entries": [
    {
      "id": "fixed-1206-nikolaos",
      "rev": 2,
      "month": 12, "day": 6,
      "title": "Άγιος Νικόλαος",
      "summary": "Short text for cards and the notification.",
      "body": "Full synaxarion text.",
      "rank": 1,
      "source": "saint.gr"
    }
  ]
}
```

Rule fields (exactly one rule shape per entry):

- Fixed: `month` + `day`
- Movable: `paschaOffset` (days relative to Pascha)
- Sunday window: `month` + `day` + `sundayWithinDays` (the Sunday falling in `[month/day, month/day + N - 1]`)
- Transfer: fixed rule + `beforePaschaMoveTo` (if the fixed date falls before `Pascha + value`, it moves to that day; decision 67)

Optional fields: `rev` (default 1), `rank` (default 5; lower is shown first), `source`,
`icon` (absolute URL of the saint's icon, e.g. `https://files.saint.gr/photos/standard/1124/AgiosKlimis01.jpg`).

## Search

FTS4 table (external content) over normalized copies of title/summary/body.
Normalization: NFD, strip combining marks, uppercase (`Locale.ROOT`). The query
is normalized the same way, and each token becomes a prefix match (`TOKEN*`).
