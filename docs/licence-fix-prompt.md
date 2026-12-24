# Prompt: licence fixes before the Play Store

Before pasting: commit your work, type `/clear` in Claude Code and switch to plan mode (Shift+Tab). Then paste everything below the line. This prompt has not been run on your code.

---

Fix the licence information in this app before its first Play Store release. Read CLAUDE.md first and show me a plan before editing. Do not change audio, calibration, formulas, limits or file formats.

1. In strings.xml replace the four TODO_PLACEHOLDER values:
   - about_app_licence: GNU General Public License v3.0 (GPL-3.0-only)
   - about_copyright_owner: © 2026 Nitin Prajapati
   - about_organisation: none. Remove this string and its row on the About page.
   - about_contact: nrp.prajapati@gmail.com
   On the About page add a link to the app's source code, https://github.com/NitinRPrajapati/MyNoiseApp, and a way to read the full GPL text offline, taken from the LICENSE file.

2. The generated licence list shows an unfilled template for BSD-2-Clause ("Copyright (c) <<var;name=copyright;...>>"). Using AboutLibraries' config folder (app/config), give org.maplibre.gl:android-sdk-opengl and org.maplibre.gl:maplibre-android-gestures their real licence texts with the real copyright lines, each copied from its own official repository (maplibre/maplibre-native, maplibre/maplibre-gestures-android). Do not invent a copyright line.

3. MapLibre's native library contains further open-source code (Boost, earcut, protozero and others) that the Gradle list cannot see. Bundle the text of platform/android/LICENSE.md from maplibre/maplibre-native, at the tag that matches the version in libs.versions.toml, and show it offline from the licences page as "MapLibre Native: included software".

4. The com.ibm:plex entry must show the OFL text that starts "Copyright © 2017 IBM Corp. with Reserved Font Name "Plex"", from app/config/licenses/OFL-1.1.json. The last generated list used a generic OFL text instead. Find out why and fix it.

5. On the About page, extend the map credit: "Map style: OSM Liberty, design under CC BY 4.0, from OpenFreeMap." Link CC BY 4.0. Leave the credit on the map itself as it is.

6. Build the release variant. Check its generated aboutlibraries.json: no "<<var" text anywhere, the IBM copyright line present, both MapLibre copyright notices present. Report what you checked. Run the unit tests once.
