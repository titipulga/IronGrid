# IronGrid

![IronGrid: active workout, weekly muscle heatmap, plate calculator and warm-up ramp](docs/preview.png)

Native Android gym logger for hypertrophy training. Kotlin, Jetpack Compose, Material 3, Room, DataStore. German UI, works fully offline, no account.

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
| `data/seed` | `ExerciseCatalog.kt`, the 45 exercises added on first start |
| `data/repository` | All reads and writes, backup, CSV export, photos |
| `domain/calculator` | e1RM, plates, warm-up ramp, strength levels |
| `domain/hypertrophy` | Weekly volume and double progression |
| `timer` | Rest timer and its foreground service |
| `ui/components/body` | Body map: paths, hit testing, drawing |
| `ui/screens` | One package per tab |

## Where to change the numbers

- Volume landmarks: in the app under Einstellungen, defaults in `data/model/AppSettings.kt`
- Strength levels per movement and sex: `StrengthStandards` in `domain/calculator/StrengthCalculator.kt`. The thresholds are rough estimates, not population data.
- Warm-up percentages and reps: `PROTOCOL` in `domain/calculator/WarmupCalculator.kt`
- Progression rules: `domain/hypertrophy/ProgressionEngine.kt`

Raise the version and add a migration in `data/db/IronGridDatabase.kt` whenever an entity changes. The schemas are exported to `app/schemas`.

## License

[MIT](LICENSE)
