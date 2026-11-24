# Orthodox Synaxarion | Ορθόδοξο Συναξάρι — Design Decisions

Native Android app (Kotlin, Jetpack Compose, Material 3) that shows the daily
Greek Orthodox Synaxaria offline, following the New Calendar (Church of Greece).

## Decisions

| # | Topic | Decision |
|---|-------|----------|
| 1 | App id / min SDK | `gr.orthodox.synaxarion`, minSdk 26 (java.time without desugaring) |
| 2 | UI language | ~~Greek + English following the device locale~~ superseded by #15 |
| 3 | Feast rules | `fixed` (month/day), `paschaOffset`, `sundayWithinDays` (Sunday inside a fixed date window) and a transfer rule (`beforePaschaMoveTo`, e.g. St. George to Bright Monday) |
| 4 | Sync semantics | Append-only plus a small per-entry `rev` (optional, default 1). Higher `rev` replaces the stored entry; nothing is ever deleted. |
| 5 | Attribution | Per-entry `source` field shown in the reader footer. Seed entries are marked as sample text. |
| 6 | Manifest URL | Build-time constant (`BuildConfig.MANIFEST_URL`), overridable with `-PmanifestUrl=...`. Not user-editable. |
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
| 24 | saint.gr source (debug builds) | On demand only: opening a day fetches its list (1 request), opening a saint fetches its text (1 request). Everything is cached; nothing is fetched twice. Search covers cached content only (saint.gr has no search of its own). |
| 25 | Sample data in debug builds | Hidden: no bundled seed and no sample batches; only saint.gr content. |
| 26 | Code location | saint.gr code lives in the debug source set only; release builds bind a no-op source. |
| 27 | Saints per day | All of them, in saint.gr's order. |
| 28 | Other years | saint.gr day pages always describe the current year, so they are fetched only for current-year dates. Other years show cached entries (assumed fixed until their own page says Pascha-based) with a note. |
| 29 | Back navigation | The reader is a separate activity (`ReaderActivity`), so opening it and going back, including the predictive back gesture, use Android's standard system animations. Tabs stay inside `MainActivity`. A notification tap opens the reader on top of the main screen. |
| 30 | Animations | Stock everywhere: no custom transitions. Tabs use the navigation library's stock transitions and stock predictive back; back from Αναζήτηση/Ρυθμίσεις returns to Σήμερα first, then exits. |

## Calendar engine

- Pascha: Julian Pascha via Meeus's algorithm, converted to the civil (Gregorian)
  calendar by adding 13 days (valid 1900–2099).
- Revised Julian dates equal Gregorian dates until 2800, so fixed feasts map
  directly to civil dates.
- Feb 29 entries are read on Feb 28 in non-leap years.
- SQL only pre-filters candidate rows for a date; `OrthodoxCalendarCalculator`
  decides whether a rule occurs on that date.

## Data format (seed and remote batches)

One format for `assets/seed_synaxaria.json` and every remote batch:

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
- Transfer: fixed rule + `beforePaschaMoveTo` (if the fixed date falls on or before Pascha, it moves to `Pascha + value`)

Optional fields: `rev` (default 1), `rank` (default 5; lower is shown first), `source`,
`icon` (absolute URL of the saint's icon, e.g. `https://files.saint.gr/photos/standard/1124/AgiosKlimis01.jpg`).

Remote `manifest.json`:

```json
{
  "latestBatch": 2,
  "batches": [
    { "version": 1, "path": "batches/batch_0001.json" },
    { "version": 2, "path": "batches/batch_0002.json" }
  ]
}
```

`path` is relative to the manifest URL. Each batch is applied in one database
transaction and `lastSyncedBatchVersion` is advanced after each batch, so an
interrupted sync resumes where it stopped.

## Search

FTS4 table (external content) over normalized copies of title/summary/body.
Normalization: NFD, strip combining marks, uppercase (`Locale.ROOT`). The query
is normalized the same way, and each token becomes a prefix match (`TOKEN*`).
