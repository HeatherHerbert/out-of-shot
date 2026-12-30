# Fix Log

Every bug fix is recorded here with its root cause, unit regression test, and Maestro E2E flow.

| Date | Issue | Root Cause | Unit Test | E2E Flow |
|------|-------|------------|-----------|----------|
| 2026-12-30 | Playhead position bar stayed stuck during playback | `LaunchedEffect` captured stale `uiState.playheadMs` and `TimelinePanel` did not scroll with `playheadMs` while playing | `TimelineOperationsTest.advancePlayhead_advancesAcrossTicksAndStopsAtEnd` | `.maestro/playback_playhead_moves.yaml` |
| 2026-12-30 | PIP showed filename placeholder box and effects did not visibly render in preview | `InteractiveOverlayLayer` rendered a text placeholder instead of the decoded PIP bitmap, and `PreviewCanvas` only drew an effect label without applying motion/colour transforms | `TimelineOperationsTest.moveAndResizeOverlay_updatesStartAndDurationWithinBounds`, `TimelineOperationsTest.captionSegmenter_splitsTranscriptAcrossWindow` | `.maestro/timeline_edit_and_pip.yaml` |
| 2026-12-30 | Video effects (e.g. Glitch -> VHS) did not visibly transform playing video | `PlayerView` defaulted to `SurfaceView` which ignores Compose `graphicsLayer` transforms and muted subtle overlays; switched to `TextureView` and strengthened VHS/Glitch/Film overlays | `LiveEffectTransformTest.computeLiveEffectTransform_appliesVhsJitterAndTrembleAndZoom` | `.maestro/effect_vhs_visible.yaml` |
| 2026-12-30 | Selecting an effect left the bottom sheet open, hiding the preview and timeline update | `EffectSheet`, `TransitionSheet`, and `AnimationSheet` did not invoke `onDismiss()` after applying the selected item | `LiveEffectTransformTest.computeLiveEffectTransform_appliesVhsJitterAndTrembleAndZoom` | `.maestro/effect_vhs_visible.yaml` |
