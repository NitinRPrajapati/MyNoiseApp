# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

MyNoiseApp is an Android app for citizen noise-pollution measurement: LAeq from the phone's primary microphone, tagged with location and assessed against Indian CPCB limits. The full specification is `docs/requirement.md`; read the relevant numbered items before building a feature.

**Current state:** the acoustic calculations and live measurement (microphone, start/pause/resume/stop, results), calibration against a sound level meter, GPS/compass tagging with a live map, saving/exporting measurements, charts (level, spectrum, spectrogram), comparison with CPCB limits, WHO health effects, the measurement quality score and user guidance (spec items 16-24) work. Two noise indices (see Acoustics package) and the server connection are not built yet. Update this file as that changes.

## Commands

Use `.\gradlew.bat` in PowerShell, `./gradlew` in Bash.

```
.\gradlew.bat :app:assembleDebug               # build debug APK
.\gradlew.bat :app:installDebug                # install on a connected device/emulator
.\gradlew.bat :app:lintDebug                   # Android lint
.\gradlew.bat :app:testDebugUnitTest           # JVM unit tests (app/src/test)
.\gradlew.bat :app:testDebugUnitTest --tests "com.ahmedabad.noisemeter.ExampleUnitTest.addition_isCorrect"
.\gradlew.bat :app:connectedDebugAndroidTest   # instrumented tests (app/src/androidTest), needs a device
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.ahmedabad.noisemeter.ExampleInstrumentedTest"
```

## Build setup

- Single `:app` module, Kotlin and Jetpack Compose (Material 3), no XML layouts. Package and application ID are `com.ahmedabad.noisemeter`, although the project and theme are named MyNoiseApp.
- minSdk 28, compileSdk and targetSdk 37.
- AGP 9 has built-in Kotlin support, so `org.jetbrains.kotlin.android` is deliberately not applied; only the Compose compiler plugin is.
- Dependencies and versions go in `gradle/libs.versions.toml`. Repositories can only be declared in `settings.gradle.kts` (`FAIL_ON_PROJECT_REPOS`).
- Release builds run R8 through the `optimization { }` block, limited by `packageScope` to `androidx`, `kotlin` and `kotlinx`. Keep rules live in `app/src/main/keepRules/`, not `proguard-rules.pro`.
- The configuration cache is enabled, so custom build logic must be compatible with it.

## Acoustics package

Pure Kotlin with no Android imports, so it runs in JVM tests. Flow: audio chunks (floats, -1..1) → `LeqSampler` → one `LevelSample` per fast/slow interval → `NoiseIndices.of(...)` over the whole session.

- `LevelSample` levels are relative to digital full scale, not dB SPL. Add the device offset and calibration correction before display, statistics or CPCB comparison.
- `laeqDb` is A-weighted; `bandLeqDb` is unweighted.
- `LeqSampler` is stateful: use one instance per continuous stream.
- Noise Exposure Index and "Repartitioned Noise Exposure" are not implemented: their formulas await a decision from the user.

## Measurement package

`Microphone` (capture) → `LeqSampler` → `MeasurementSession` (accumulates) → `MeasurementViewModel` (`StateFlow`) → `MeasurementScreen`. `MainActivity` switches between the measurement, calibration, saved and guidance screens and reports when the app is hidden. `captureInto` is the capture loop shared by both features.

- `LeqSampler` always runs in FAST mode here; `MeasurementSession` builds slow samples from eight 0.125 s blocks, so the display can refresh every 0.5 s in both modes.
- `InputPath.nominalOffsetDb` converts digital level to an *estimated* dB SPL using the sensitivity in Android's Compatibility Definition. `MeasurementSession` adds its offset to every level: nominal offset + calibration gain when measuring, nominal offset only when calibrating, so an old gain never leaks into a new one.
- `UNPROCESSED` audio is used where the device supports it, otherwise `VOICE_RECOGNITION` with platform effects disabled.
- The first 0.5 s after each start or resume is discarded (microphone clicks, filter settling), and no sample spans a pause.
- Android silences the microphone for background apps, so measuring pauses when the activity stops. Continuous pure digital zeros also pause it, which is what an emulator with its microphone off produces.

## Calibration package

- A `Calibration` is only valid for the phone and `InputPath` it was measured with. `CalibrationStore.load` ignores one from another input path, and `res/xml` excludes its preferences file from backup and device transfer. Keep those exclusions if the file is renamed.
- Saving a calibration clears the finished measurement on screen, because its results used the previous gain.
- A calibration holds one or more `CalibrationPoint`s (levels). The gain is their mean. `linearity` is `NOT_LINEAR` when the gains differ by more than 2 dB, a sign of automatic gain control or a limiter, and `LINEAR` only when the levels also span at least 15 dB. `NOT_LINEAR` costs quality points. Thresholds are judged on values rounded to 0.1 dB.
- `CalibrationStore` still reads the single-level keys (`reference_db`, `device_db`) of calibrations saved before levels existed.
- In `_info.csv`, `calibration_reference_db` and `calibration_phone_db` hold one value per level, separated by spaces.

## Location package

`LocationTracker` (GPS + compass) → `LocationState` → `NoiseMap`, `LocationStatus` and the `SampleTag` on every `RecordedSample`.

- `MeasurementViewModel` owns the tracker. It runs only while the app is visible, and `onAppShown()` must also be called after a permission change.
- Uses the platform GPS provider, not Google's fused location, so there is no Play Services dependency. `fix` becomes null after 5 s without an update; samples are still recorded, with a null fix.
- `headingDeg` is where the phone points (true north), not the direction of travel.
- The map is MapLibre with OpenFreeMap tiles (no key). The OpenGL artifact is chosen on purpose for older phones. The credit text on the map is a licence requirement: do not remove it.
- The track has one point per GPS fix, not per sample. Its colour ranges are general, not CPCB limits.

## Storage package

Stop → `MeasurementRecord` → `MeasurementStore.save` writes one folder per measurement in `filesDir/measurements`: samples as CSV and GeoJSON, plus an `_info.csv` with the session details → `SavedScreen` shares, copies to Downloads or deletes.

- Both sample formats use the same `fields()` list in `MeasurementFiles.kt`; add new per-sample fields there.
- The saved list reads its summary back from `_info.csv`, so keep `STARTED_UTC`, `DURATION_S` and `LAEQ_DB` readable in old files.
- Files use `Locale.ROOT` and empty cells for unknown values. Sample times mark the end of each sample.
- `height_above_ground_m` is typed by the user (default 1.5); `gps_altitude_m` is a different quantity.
- The `measurements` folder name is repeated in `res/xml` (FileProvider paths and cloud backup exclusions).
- While measuring, `MeasurementJournal` appends new samples every 0.5 s to a hidden binary file in the same folder. `save` deletes it after success; `recover` (at launch) turns any left by a killed process into a normal saved measurement. Change its `VERSION` whenever the format changes, and add new `RecordedSample` or `MeasurementRecord` inputs to it.

## Charts package

`MeasurementSession.recent` → `liveChart` (last 60 s, every 0.5 s), or `wholeChart` after Stop → `ChartData` in the UI state → `LevelChart`, `SpectrumChart`, `SpectrogramChart`, shown in tabs beside the map.

- Drawn with Compose `Canvas`; there is no chart library.
- The time axis counts measured time, so pauses take no space.
- `wholeChart` condenses long measurements to `MAX_COLUMNS`, keeping each column's minimum and maximum.
- The spectrogram's colour range (20-90 dB, one hue) is fixed so that measurements can be compared. The level chart is A-weighted; the other two are unweighted.

## Assessment package

- `AreaType` holds the limits of the Noise Pollution (Regulation and Control) Rules, 2000. `LimitPeriod` is day (6 am to 10 pm) or night, from the phone's local time; a measurement crossing the boundary gets the period of its middle sample.
- The limits apply to a whole day or night average, so the app calls its comparison indicative. Keep that note.
- The difference is calculated from LAeq rounded to 0.1 dB, so it always agrees with the numbers on screen.
- `healthRisks` uses WHO levels, not CPCB limits, so effects can be shown where the CPCB limit is met. The sources are named beside each constant; WHO's 2018 guidelines replace its 1999 ones. Word effects as risks of long-term exposure, never as harm found by a measurement.
- `assessQuality` gives one `QualityFinding` per factor; the score is 10 minus the points lost, at least 1. The weights are the app's own choice, because the spec gives none. Duration is an extra factor based on spec item 24.
- `isHeldCorrectly` only detects a phone that is face down or upside down. It cannot tell an upright phone in a pocket from one in a hand.
- The area can be changed after Stop; `MeasurementStore.updateInfo` then rewrites the info file.

## Guidance package

- `GuidanceScreen` is static text covering spec items 16-24. Keep its 30 s, 5 km/h and phone position advice in step with `assessQuality` and `isHeldCorrectly`.

## Domain constraints from the spec

These cut across features and are easy to get wrong:

- **Audio capture:** must bypass the device's noise cancellation and measure raw environmental sound from the primary microphone.
- **Calibration:** correction factor = reference SLM LAeq − device LAeq. Always *add* this signed value to the raw level. The spec says to "subtract" a negative factor, which means reducing the level by its magnitude, not subtracting the signed value.
- **Sampling:** fast is 0.125 s, slow is 1 s. The on-screen Leq refreshes every 0.5 s, independently of the sampling interval.
- **Per-sample record:** 1/3-octave band Leq, overall Leq, timestamp, X/Y coordinates, height above ground, GPS accuracy (m), bearing and speed (m/s). Samples above 5 km/h get a high-speed tag; note the unit difference from the stored speed.
- **Export:** samples go to CSV (must open in Excel) or GeoJSON. Session metadata (duration, calibration and its method, average speed, device and sensor hardware) goes in a separate file.
- **Map:** must use an open-source map provider.
