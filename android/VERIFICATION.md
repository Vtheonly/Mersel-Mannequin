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


## 2026-11-30 — rendering recovery: actual device evidence and isolated probe

**P0 remains open.** Device evidence was downloaded, extracted, and visually inspected for runs [46399488844](https://github.com/Vtheonly/Mersel-Mannequin/actions/runs/46399488844) (c38b363) and [46399992041](https://github.com/Vtheonly/Mersel-Mannequin/actions/runs/46399992041) (99d1029). Their viewport PNGs contain exactly one RGB value, (254, 248, 239), across 664×734 and 664×697 pixels respectively. Both full-screen images show normal surrounding UI with a blank viewport. Latest logcat reports 398 scene nodes, 396 renderables, a submitted first frame at 664×697, and front camera [0.0, 0.035, 1.0, 0.0, -0.12, 0.0]. The runner also logs invalid emulator color buffer errors; this is a lead, not a confirmed root cause. Both runs fail the existing blank-viewport assertion.

| ID | Status | Evidence / next action |
|---|---|---|
| RENDER-001 | Reproduced in CI evidence; not fixed | Above runs. Do not accept an APK solely because it builds. |
| RENDER-002 | Diagnostic implemented, CI pending | e83c8d0, 616aac0, de0184a. Independent texture-free, unlit, five-color glTF triangles; same SurfaceView, Filament engine, camera, asset loader and swapchain as normal rendering. Enabled only by explicit instrumentation intent in debuggable builds. Separate test requires actual nonblank PixelCopy and substantial RGB-dominant regions. |
| RENDER-003 | Open | Inspect probe and product captures independently. If probe fails, isolate renderer lifecycle, swapchain and GPU backend with a physical device or alternate emulator graphics implementation. If probe succeeds, introduce production torso unlit, lit without textures, textured, then add construction geometry and morphs incrementally. |

The existing 99 product-state captures and their assertions are unchanged. No rendering recovery, visual approval, geometry correctness, performance, UI redesign, or installable final APK is claimed in this pass. Local environment has Java/Kotlin but no Android SDK, ADB, emulator, or GitHub DNS access; connector writes and GitHub device workflows are the available execution path. The probe is valid only after build and device evidence confirm that it actually renders. Once root cause is identified and corrected, retain the regression and remove any temporary production diagnostic path not needed for testing.


## Rendering recovery follow-up

Run [46401214765](https://github.com/Vtheonly/Mersel-Mannequin/actions/runs/46401214765) failed both the independent unlit probe and production viewport; each capture is a single RGBA value (254,248,239,255). Build [46401214803](https://github.com/Vtheonly/Mersel-Mannequin/actions/runs/46401214803) succeeded. This rules out production geometry/textures as the sole cause, not the shared renderer/loader/driver. The exact underlying cause remains open.

- 777017d: follow Filament v1.56.0 ModelViewer resource-ready queue, display attachment, resize fence, and startup frame warmup. Retain source data until resource completion.
- 4bfb39e / 04d5a21 / 6c43759: validate real SurfaceView pixels before labeling the viewport interactive, attempt non-destructive swapchain recovery, and assert runtime readiness in device tests while preserving failure captures.
- 625815d / 2abb46a: second recovery attempt bypasses post-processing targets, retaining actual scene geometry, camera and state. Explicit compatibility-mode label; manual retry returns to normal pipeline. If recovery fails, show a retryable error instead of falsely claiming a working viewport.

These are candidate corrections, not verified recovery. Do not weaken the original pixel checks or ship the APK as visually verified until both the independent probe and all 99 production states pass on the exact final source SHA and screenshots are inspected. Physical-device testing and material/geometry approval remain required. Compatibility mode sacrifices post-processing and may change appearance; it is not a normal-mode quality sign-off.


## Garment and rendering follow-up

Run 46406252450 recovered actual rendering in compatibility mode: independent unlit probe passed and nine original lesson viewport captures exist. The full-screen captures may contain an emulator Quickstep ANR overlay; not a visual approval. The process aborted entering Pattern: OpenGL base_unlit_opaque failed to link, vertex uniforms exceeded GL_MAX_VERTEX_UNIFORM_VECTORS (256). Remove glTF morph targets from the production paper mesh, preserve the same five-stage interpolation in CPU dynamic vertex buffers (including markings and selection borders), and compute the actual dynamic bounding box. Preserve all existing pattern pieces and strict screenshot checks. The previous capture count also omitted the independent probe; the expected count is now 103 (99 original, 1 probe, 3 garment angles). Added a fifth lesson, Karakou, with original illustrative fitted velvet jacket, sleeves, raised gold trim and stylized embroidery generated as actual glTF geometry; not a scanned garment, certified pattern, or cloth simulation. A licensed external garment would require a fit and license review before bundling. New implementation is pending build and device verification; no final APK approval.


## Open-shell Karakou revision

The preceding a69b2cb device workflow 46464406749 passed; however, the garment appearance was rejected. Replace the separate intersecting cylinder sleeves with a single connected fabric mesh: explicit open front/neck/hem boundary, two cut armholes joined to lofted sleeve rings, and no cuff or body caps. Boundary-constrained Taubin relaxation preserves openings, with mannequin cross-section radial depth projection after smoothing. All thread positions are barycentric samples on the final fabric triangles. Added topology, connectedness, boundary-loop count, finite normals, UV, and sampled clearance tests. Garment camera now frames the clothing rather than the stand. Single fabric surface has no artificial filled volume or thickness; model units are uncalibrated. Radial clearance checks are sampled and do not prove full triangle/triangle collision freedom or cloth simulation. Final rendered screenshots and physical fit remain to be inspected. No paid AI model used.
