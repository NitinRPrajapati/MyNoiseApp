# Prompt: new layout for MyNoiseApp

Commit your current work in Android Studio first, so you can go back. Then type `/clear` in Claude Code, switch to plan mode with Shift+Tab, and paste everything below the line.

---

Restyle the app and reorganise its screens as described below. Read CLAUDE.md and docs/requirements.md first, look at the screens that already exist, and show me a plan before you edit.

Rules for this change
- Change UI and navigation only. Do not change audio, dsp, calibration maths, analysis formulas or the database schema.
- Reuse the existing ViewModels and Flows. If a feature behind a screen is not built yet, show an empty state that says so. Never show invented numbers.
- Kotlin, Jetpack Compose, Material 3. Every string goes in strings.xml.
- Do not copy code from NoiseCapture or OpeNoise. Both are GPL-3.0.
- Work in this order, with a build after each step: theme, navigation, Measure, Results, Saved, Calibration, More and its pages.

Theme
- Light theme by default, because the app is used in sunlight. Also provide a dark theme and a "Follow the phone" option. Turn dynamic colour off.
- Light colours: background #F3F6F7, surface #FFFFFF, text #10202B, secondary text #4A5C68, divider #D3DBE0, primary #0A5570, primary tint #E1EEF2, trace #1784A8, over the limit #A63A12 on #FBE9E1. In the dark theme keep text contrast at 4.5:1 or better.
- Level classes in dB(A): under 45 #8CCFC0, 45 to 55 #EFD36A, 55 to 65 #EC9A4C, 65 to 75 #C4453D, over 75 #651C4B. Always print the number or class name as well, so colour is never the only signal.
- Fonts: bundle IBM Plex Sans for text and IBM Plex Mono for readings in res/font (OFL 1.1). Readings always show one decimal, so digits do not jump.
- Sections are flat white bands with 1 dp dividers on the grey background. No shadows, gradients or dial gauges. Corner radius 6 dp. Touch targets at least 48 dp. Pages scroll when they do not fit, and large font sizes must not cut text off.

Navigation
- Bottom bar with four destinations: Measure, Saved, Calibrate, More.
- New measurement, Result, Calibration point, Settings, Methods and limits, About and licences, and Privacy are inner pages with a back arrow.

1. Measure
- Title bar with the calibration state on the right: "Calibrated +4.4 dB" or "Not calibrated". It opens Calibrate. Keep the start-up calibration pop-up.
- Fast / Slow switch, elapsed time, and the state: Ready, Measuring or Paused.
- "Leq" followed by the live value at about 84 sp and "dB(A)", refreshed every 0.5 s.
- Level bar from 30 to 100 dB with a mark at the CPCB limit of the chosen area for the current time of day. The bar changes to the over-limit colour above it.
- Lmin, LAeq so far, Lmax.
- Tabs: Time, Spectrum, Spectrogram, Map.
  - Time: last 30 s, fixed 20 to 100 dB axis, dashed limit line, solid LAeq line.
  - Spectrum: 1/3-octave bars, 20 Hz to 20 kHz.
  - Spectrogram: log frequency axis, plasma colour scale with a dB legend.
  - Map: track points coloured by level class, accuracy circle, "© OpenStreetMap contributors" always visible.
- One row: GPS accuracy, speed, bearing, height above ground.
- Buttons fixed above the bottom bar. Ready: Start, which opens New measurement. Running: Pause and "Stop and see results". Paused: Resume and "Stop and see results".
- Show a clear warning for clipping, for a silenced microphone, and for speed above 5 km/h.

2. New measurement (before each start)
- Area category as four options with the limit for the current time of day: Industrial 75/70, Commercial 65/55, Residential 55/45, Silence zone 50/40 (day/night). Day is 06:00 to 22:00.
- Phone height, default 1.5 m, with the existing warning outside 1.2 to 1.5 m.
- Field check: outdoors with no rain or strong wind; in the hand with the mic uncovered; stay quiet and walk, not ride; at least 60 seconds. "How to measure" in More shows all nine field rules.
- Instrument status: calibration, microphone source in use, GPS accuracy. Then "Start measurement".

3. Result
- Date, start and end time, duration, area. LAeq large. "x.x dB above/below the limit" and "Quality n / 10".
- Lmin, L90, L50, L10, Lmax, noise climate, LNP, TNI, NEI.
- Time spent at each level class as horizontal bars with percentages.
- WHO health text under the heading "If this level is typical of this place".
- Reasons for each quality deduction.
- Share icon, Export CSV, Export GeoJSON.

4. Saved
- List / Map switch and "Export all".
- Each row: level-class strip, LAeq, place, date, duration, area, quality, and the difference from the limit. Newest first. Tapping opens Result. Deleting asks first.
- The map shows each measurement as a coloured point with its LAeq.

5. Calibrate
- Correction in use, large, with one plain sentence on what it means and the date to recalibrate by (6 months). Recalibrate button.
- Chart of phone level against meter level: raw points, corrected points and the 1:1 line.
- Table: point, meter, phone, difference. State the spread and warn above 2 dB.
- Reference: meter, class, serial number, method, microphone source, date.
- Store and show a separate correction for each microphone source (UNPROCESSED and VOICE_RECOGNITION). If the current code keeps only one correction, stop and tell me what would have to change. Do not change it silently.

6. Calibration point (repeated for each point, normally 50, 60, 70, 80 and 90 dB(A))
- Step 1 set up, step 2 measure the phone's raw LAeq with progress and clipping status, step 3 type in the meter's LAeq. Show meter minus phone at once. "Save point and continue". Allow finishing with fewer points.

7. More
- Settings: default time weighting, default area, field check, tagging of samples above 5 km/h, time stamp format, device details file, theme, keep screen on.
- How to measure; Methods and limits (CPCB table, formulas, signal chain, accuracy statement); This phone; About and licences; Privacy; Send feedback.

8. About and licences
- App name, version and build from BuildConfig.
- App licence, copyright owner, organisation and contact, from strings.xml. Leave these as clearly marked placeholders: I will fill them in.
- Open-source software: generate the list from the real Gradle dependencies with a licence plugin, with the full licence texts readable offline. Do not type the list by hand.
- Data and standards: © OpenStreetMap contributors (ODbL, linked), CPCB noise limits, WHO guidelines.
- This phone: model, microphone source, calibration.
- Disclaimer: "Readings are indicative. They are not certified sound level meter results and cannot be used as legal evidence."

When finished
- Add Compose previews for every screen in light and dark, with sample data in preview code only.
- Run ./gradlew assembleDebug and ./gradlew test, fix failures, and list anything on these screens that is still an empty state.
