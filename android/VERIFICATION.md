# Native studio verification ledger

This is a partial engineering correction pass, not a declaration of completion. The original HTML sources remain untouched.

## Original reference inventory (source inspection only)

| Reference file | Educational content identified | Native coverage / open gap |
|---|---|---|
| ai_studio_code.html | Side profile, horizontal balance planes, seven teaching stages | Side lesson; original stages and overlays not verified |
| ai_studio_code (1).html | Expanded side profile and balance-plane teaching sequence | Side lesson; detailed animation parity unverified |
| ai_studio_code (2).html | Pins, correct lines, crooked lines | Side reference pins and editable balance lines; animated pin attachment and manipulation open |
| ai_studio_code (3).html | Back, circled annotations, meeting and separated lines | Back lesson, circles, gap controls; actual intersections and annotation accuracy unverified |
| ai_studio_code (4).html | Front/side/back balance sequence | Three lessons; full transition parity unverified |
| mannequin_motion_studio.html | Interactive draping balance studio | Native interaction and comparisons; feature parity unverified |

No reference images were present in the inspected repository tree. No HTML demonstration was executed or visually inspected in this session.

## Defect ledger

| ID | Defect | Status | Evidence |
|---|---|---|---|
| CI-001 | SDK action installs removed `tools` package | Automatically verified | 6978edf; Actions run 46386148127 succeeded; APK and reports published |
| GEO-001 | Oblique shaft misses intended surface anchor | Automatically verified | 315e1b2; standalone Kotlin test of copied production math across 1,040 cases; Actions run 46386398664 succeeded. Maximum sampled axis miss reduced from 0.007249 to 3.38e-17 geometry units |
| GEO-002 | Tube cross section jumps when tangent switches reference axis | Automatically verified | 05a1d847; four independent curves tested for radius, unit normals, triangle orientation, smoothness and loop closure; worst old sampled frame jump 180 degrees, new sampled maxima below 3 degrees. Actions run 46386769597 succeeded; visual inspection required |
| GEO-003 | Static waist/hip pins do not track animated balance bands | Discovered | SceneModel builds static pins; StudioRenderer morphs only bands. Needs shared animated surface anchors |
| GEO-004 | Combined band morph weights can leave the surface and make intersections inconsistent | Discovered | Independent linear vertex displacement fields; exact surface re-evaluation and combined-state validation needed |
| GEO-005 | Panel deformation is illustrative linear morphing, not validated drafting or cloth | Discovered / documented limitation | Five panel meshes exist; measurement formulas, darts, notches and seam allowances absent or incomplete |
| QA-001 | Launch smoke test did not establish renderer readiness | Device evidence workflow introduced; pending validation | RenderEvidenceTest waits for renderer readiness, copies actual viewport pixels and records 34 states. Nonblank checks do not establish geometric or aesthetic correctness |
| QA-002 | Actual visual inspection and reference comparison not completed | Blocked in current local environment | No Android SDK, ADB, emulator, or direct GitHub network access; use device evidence workflow / Android device |

## Handoff priorities

1. Run and inspect the Android device evidence workflow; resolve any emulator, instrumentation, or rendering failures before accepting captures.
2. Open every screenshot at full resolution; compare with original demonstrations and supplied reference images, including oblique and pin/intersection close-ups. Capture animation video and portrait/landscape variants. Do not mark visual defects closed until verified by inspection.
3. Replace independently blended band edits with exact shared surface parameter evaluation; drive pin anchor, shaft and head from the same state. Validate mixed slider configurations, join endpoints, clearance and surface distance.
4. Validate body mesh, shoulder/neck and base geometry and material quality; fix topology and surface continuity as evidenced.
5. Implement independently selectable pins and markings, full state persistence, accessible localized UI and measurement-driven drafting. Validate any actual cutting pattern independently.
6. Profile actual Android hardware; test lifecycle, repeated lesson switching, animation and gestures; document all remaining limitations.

The device workflow produces evidence, not an automatic approval baseline. APK compilation and screenshot capture alone do not satisfy the full definition of done.


## 2026-11-30 — startup and inspector correction pass

- **APP-001 (source corrected; device confirmation pending):** runs [46395457874](https://github.com/Vtheonly/Mersel-Mannequin/actions/runs/46395457874) and [46395688486](https://github.com/Vtheonly/Mersel-Mannequin/actions/runs/46395688486) crashed with `UninitializedPropertyAccessException: lateinit property showSet has not been initialized`. Commit a5a785b creates the matching-piece switch before adding it to the view hierarchy or syncing state. This is an application startup failure, not proof of an emulator graphics defect.
- **APP-002 (source corrected; device confirmation pending):** direct paper selection no longer cancels playback or creates a history entry. The inspector resumes only an animation it actually paused; deliberately paused playback stays paused. Commit eea0791 binds individual animation updates to their original panel even when another matching piece is selected.
- **QA-003 (regression added, not yet executed successfully):** 14090bb checks contextual tools are shown before activating switches and tests the matching-piece switch; f407874 captures the real inspector and asserts that opening and closing it preserves timeline progress. Current evidence matrix is 18 panels × 5 progress samples plus 9 lesson states = 99 viewport captures, with an additional inspector screenshot.
- Build and device workflows triggered on the feature branch; their conclusions must be checked against the exact final source SHA. Do not distribute an older successful APK as proof of these fixes.

### Remaining acceptance gates

The local execution environment has Java/Kotlin but no Android SDK, ADB, emulator or direct GitHub network access. GitHub connector writes are available; device workflows are the execution path. No actual new rendered screenshots or videos were visually inspected in this pass. The professional UI redesign, material approval, exact combined-state line geometry, moving pin attachment, direct picking regression across camera angles, mark correspondence, orientation/lifecycle testing, accessibility/localization, performance profiling and validated APK delivery all remain open. Do not declare the product complete or downgrade visual tests. First confirm startup and all 99 captures, inspect the real evidence, then iterate on rendering and workspace design.
