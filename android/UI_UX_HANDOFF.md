# Mersel Studio — professional product-design handoff

## User priority
The user rejected the previous rounded-button redesign as still amateurish and prototype-like. Do not treat a color palette, rounded corners, or a successful APK build as a polished UI. The product should feel like a premium, purpose-built mobile tailoring/drafting studio. Reduce visual noise and make direct manipulation the main way to work.

## Current implementation
- Branch: feature/native-filament-studio. Preserve main and all original references.
- Commit 38721cc: compact contextual dock, expandable advanced tools, directly opening full-screen drafting inspector from a 3D piece tap, individual mark hit testing and measured flat lengths (model units).
- Previous rendering commit 0a5154e: textured linen, ambient fill, unlit paper, selection outline.
- Previous UI CI 46394792646 failed lint: both reported errors were the same Typeface WrongConstant issue at line 196. Corrected using Typeface.NORMAL in 38721cc. Do not suppress lint.
- Current build 46395457909 and emulator evidence 46395457874 must be checked; no actual new screenshots have been visually approved.

## Next agent: implement and verify, not just advise
1. Begin with actual APK screenshots and video on portrait and landscape phones, using the user's screenshots as evidence of what NOT to reproduce. Inspect before changing and after every iteration.
2. Establish a real design system: restrained neutral studio colors, consistent semantic accent, deliberate typography, spacing grid, consistent iconography, accessible contrast, 48dp touch targets and clear pressed/selected/disabled/focus states. Use a coherent Material 3 or equivalent native design implementation; do not simply recolor default Android widgets.
3. Make the workspace the hero. Remove redundant header text and explanatory paragraphs. Use a compact lesson navigation, small camera toolbar, contextual inspector sheet with a collapsed/expanded state, and an unobtrusive history/overflow menu. Keep the main model visible during everyday interaction. Support fullscreen teaching and adaptive layouts.
4. Make every paper piece pickable, whether wrapped, detached, partially unfolded or flat. A tap opens its actual drafting design, with clear selection feedback. Preserve set membership, animation progress, camera state and undo history. No destructive reset when inspecting a piece.
5. Develop the inspector as a real drafting tool: pan, zoom, fit, reset, select marks and edges, toggle annotation layers, read meaningful labels and length/distortion details; distinguish model units from calibrated real-world units. Verify that the drawn shape and marks are based on PatternLayout.sample / Panel.marks and correspond to the actual 3D mesh. Do not invent seam allowances or imply cutting validity.
6. Make transitions, animation playback, pause and resume predictable. Keep secondary tools discoverable but out of the default viewport. Test one-hand usage, small phones, landscape, font scaling and Arabic RTL/French strings when implemented.
7. Fix the emulator rendering/evidence pipeline rather than accepting blank captures. The last confirmed device run before 38721cc failed; physical device screenshots are valuable independent evidence. Inspect actual rendered screenshots of all lessons, pattern states and inspector interactions. Do not use mockups as proof.
8. Add automated tests for direct piece picking, opening/closing the inspector, selected mark hit testing, measurement agreement, preservation of animation progress and camera/state, tool expansion, and layout clipping on representative devices. Run build, lint, JVM, instrumentation and device visual tests. Publish a working APK and evidence. Update this handoff with remaining limitations.

## Acceptance gate
A new user can identify the active lesson, rotate/zoom the form, select a paper piece and inspect its real design with one tap, then return to the scene without losing context. The default screen is not a scrollable wall of buttons. Secondary controls are accessible on demand. The actual rendered fabric and papers are readable and the screenshot looks like a coherent finished design tool, not a developer utility. No critical clipping, invisible controls, unreadable markings or blank renderer. Human/visual review of actual device captures is mandatory. Do not mark done based only on CI compilation.
