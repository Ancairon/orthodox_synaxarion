# Ορθόδοξο Συναξάρι

Android app for the daily Greek Orthodox Synaxarion, following the New Calendar
(Church of Greece). Greek interface.

- The saints of each day, with their lives, icons and reading time
- Fasting for each day, and today's namedays
- A map of the saints' journeys: where they were born, travelled, died and rest
- A daily notification with the day's saints, and one with the day's namedays

## Download

Get the latest APK from [Releases](https://github.com/Ancairon/orthodox_synaxarion/releases).
The app checks for new releases weekly (Ρυθμίσεις → Ενημερώσεις εφαρμογής).

## Sources and credits

The app would not exist without these sources. Thank you.

| Source | Used for |
|--------|----------|
| [saint.gr](https://www.saint.gr) | Saints' lives and icons, the list of saints for each day, and the fasting typikon the app follows. Read on demand on the device and shown with "Πηγή: saint.gr". The fasting tests compare the app's calculation with saint.gr's calendar (`app/src/test/resources/saint_gr_fasting.json`). |
| [OpenStreetMap contributors](https://www.openstreetmap.org/copyright) | Map data, under the Open Database License (ODbL). |
| [OpenFreeMap](https://openfreemap.org) | Map hosting and styles. |
| [OpenMapTiles](https://openmaptiles.org) | Map data schema. |
| [MapLibre](https://maplibre.org) | Map rendering library. |
| [Greek-namedays](https://github.com/alexstyl/Greek-namedays) by alexstyl | Namedays (The Unlicense), with corrections; built by `tools/build_namedays.py`. |
| [Nominatim](https://nominatim.org) | Place search in the places editor (debug builds only), with OpenStreetMap data. |

The app shows these credits in Ρυθμίσεις → Σχετικά, and the map credit on every map.

## Building

Android Studio, or from the command line with the JDK bundled with Android Studio:

```sh
./gradlew :app:assembleDebug        # debug build: gr.orthodox.synaxarion.debug, includes the places editor
./gradlew :app:testDebugUnitTest    # unit tests
```

The debug build installs beside the release (as "Συναξάρι (debug)") and adds the places
editor, which sends place edits to this repository as pull requests.

## Releasing

One click: **Actions → Release → Run workflow**, pick `patch`, `minor` or `major`, and run.
The [Release workflow](.github/workflows/release.yml) increases the latest version, builds and
signs the APK with the keystore in the repository secrets, and publishes it with its tag.

Pushing a tag `vX.Y.Z` yourself does the same with that exact version.

## Design

Every decision, with its reasons, is in [docs/DESIGN.md](docs/DESIGN.md).
