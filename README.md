# IronGrid

![IronGrid: active workout, weekly muscle heatmap with the low-volume preset, relative strength and plate calculator](docs/preview.png)

Native Android gym logger for hypertrophy training. Kotlin, Jetpack Compose, Material 3, Room, DataStore. German UI, works fully offline, no account.

## What it does

- Logs sets with weight, extra plates, reps and RIR, with a rest timer and double progression.
- Weekly sets per muscle on a body map. Three volume presets: Low-Volume / Intensität (5–10 sets), Standard Hypertrophie (10–20) and High-Volume (14–24), adjustable per muscle.
- e1RM and relative strength for six movement patterns, for free weights as well as machines and isolation exercises.
- Plate, pin and warm-up calculators, machine setups with photos, JSON backup and CSV export.

## Build

Needs JDK 17 or newer and the Android SDK (platform 35). Open the folder in Android Studio, or:

```
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The debug build installs as `com.irongrid.app.debug`, next to a release build.

`./gradlew assembleRelease` creates a shrunk, unsigned APK. Add a `signingConfig` in `app/build.gradle.kts` before you install or publish it.

## Tests

```
./gradlew testDebugUnitTest                # logic, database and UI flows
./gradlew testDebugUnitTest -Pscreenshots  # also writes app/build/screenshots/*.png
```

## Structure (`app/src/main/java/com/irongrid/app`)

| Package | Content |
|---|---|
| `data/db`, `data/model` | Room entities and DAOs, enums, settings, backup format |
| `data/seed` | `ExerciseCatalog.kt`, the 49 exercises added on first start. `MovementDefaults.kt`, which movement pattern and load factor fit an exercise name |
| `data/repository` | All reads and writes, backup, CSV export, photos |
| `domain/calculator` | e1RM, plates, warm-up ramp, strength levels |
| `domain/hypertrophy` | Weekly volume and double progression |
| `timer` | Rest timer and its foreground service |
| `ui/components/body` | Body map: paths, hit testing, drawing |
| `ui/screens` | One package per tab |

## Where to change the numbers

- Volume landmarks: in the app under Einstellungen, presets in `VolumePreset` in `data/model/AppSettings.kt`
- Strength levels per movement and sex: `StrengthStandards` in `domain/calculator/StrengthCalculator.kt`. The thresholds are rough estimates, not population data.
- How carefully machines and isolation exercises are rated: `MACHINE_MARGIN` and `ISOLATION_MARGIN` in the same file. Also estimates: `× BW` on a machine is best used as a personal benchmark.
- Warm-up percentages and reps: `PROTOCOL` in `domain/calculator/WarmupCalculator.kt`
- Progression rules: `domain/hypertrophy/ProgressionEngine.kt`

Raise the version and add a migration in `data/db/Migrations.kt` whenever an entity changes, and raise `BackupFile.VERSION` if old backups need the same change. The schemas are exported to `app/schemas`. `UpgradeTest` checks both against files that v1.0 wrote (`app/src/test/resources/v1`).

## License

[MIT](LICENSE)
