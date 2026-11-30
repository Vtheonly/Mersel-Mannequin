# Mersel Studio — native Android prototype

Kotlin + Google Filament 1.56, glTF 2.0, no WebView, no JavaScript, no internet permission. All six original HTML prototypes remain intact at the repository root. This module consolidates their primary front, side and back teaching states rather than copying the videos.

## Build
Install Android Studio (SDK 35), Java 17 and Gradle 8.9. Open the android directory as the project, or execute:
```sh
gradle testDebugUnitTest lintDebug assembleDebug
```
Debug APK: app/build/outputs/apk/debug/app-debug.apk. GitHub Actions is configured to build/test and publish that file as an artifact. This is not a signed production release.

## Lessons
- Front: neckline/center front only; Reference restores waist and hip.
- Side: four horizontal levels, side seam, four surface-anchored pins and right-angle indicators; isolate lines with Reference off, adjust tilt and compare to a clean mannequin.
- Back: center seam, princess seam, equality marks and circled numerals; separate the horizontal endpoints, then compare.
- Paper: five illustrative panels (front bodice, back bodice, skirt quarter, back princess panel, side balance panel). Each uses matched flat/wrapped mesh topology. Outline, grainline and available balance marks travel with the panel; Unfold and Drape animate the lift and flattening stages.

## Controls
Drag rotates, pinch zooms, two-finger motion pans; tap a visible primary balance line to select; double tap or Focus line zooms to the selected height. Front/Side/Back buttons reset camera. Select a line using the dropdown, then change tilt, height or center separation, visibility, reference markers, correct/incorrect preset, or comparison. Undo/redo supports edits and lesson changes within the session.

## Engineering limitations
The form is procedural, not a scan. Panel flattening uses horizontal cross-sectional arc lengths and a geometric lift; it is NOT a strain-minimizing flattening algorithm, a cloth simulation, a certified pattern block, or a pattern suitable for cutting fabric. No seam allowances or darts are calculated yet. Real drafting needs measured, validated patterns and a fabric model. Individual pin editing and persistence are not included in this prototype. Combined morphs are linear approximations and require device-side visual verification. Material colors are procedural solid materials; fabric weave and shadows are not implemented. The supplied images inform the concept but are not digitized as scale-accurate patterns. Original timing, textual lesson overlays and every individual transition are not ported.

## Tests
JVM tests cover normals/winding, line alignment, tilt, pin insertion, panel topology, flat plane, GLB layout and state isolation. An instrumentation launch smoke test is included but is not executed by the default CI job. Use an Android device or emulator with a compatible GPU to validate rendering, picking, frame rate, lifecycle and touch controls. Run gradle connectedDebugAndroidTest when a device is available.
