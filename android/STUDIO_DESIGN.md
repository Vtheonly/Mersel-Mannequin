# Studio appearance and pattern interaction pass

User evidence: actual Android screenshots showed nearly black mannequin and paper, tiny hard-to-read lines, old default button styling and a cramped controls region.

- Rendering: retained the existing generated linen color and normal textures, adjusted material values and normal-map strength, added uniform spherical-harmonic environment fill plus one directional key, enabled FXAA, switched paper to legible unlit colors. Selection borders use the existing animated mesh coordinates. Unlit paper intentionally prioritizes teaching clarity over simulated lighting.
- UI: native Views with a coherent light/teal palette, rounded ripple buttons, improved text hierarchy, contextual controls, portrait/landscape weighted layout, a flat preview and zoomable drafting inspector. No new dependencies or WebView. Existing animation, group, history and camera controls retained.
- Pattern inspector: draws actual PatternLayout.sample and Panel.marks geometry, not an illustration. Selection in the 3D scene updates the preview; explicit focus and full inspector actions are available. Double-tap focuses the selected piece in pattern mode. Board framing centers the visible pieces.
- Limitations: no certification as a sewing pattern; visual output and touch behavior must still be inspected on a device. The material and UI choices are design decisions, not measured proof of appearance. CI must pass before distributing a new APK.
