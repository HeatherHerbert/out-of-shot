# Fix Log

Every bug fix is recorded here with its root cause, unit regression test, and Maestro E2E flow.

| Date | Issue | Root Cause | Unit Test | E2E Flow |
|------|-------|------------|-----------|----------|
| 2026-12-30 | Playhead position bar stayed stuck during playback | `LaunchedEffect` captured stale `uiState.playheadMs` and `TimelinePanel` did not scroll with `playheadMs` while playing | `TimelineOperationsTest.advancePlayhead_advancesAcrossTicksAndStopsAtEnd` | `.maestro/playback_playhead_moves.yaml` |
| 2026-12-30 | PIP showed filename placeholder box and effects did not visibly render in preview | `InteractiveOverlayLayer` rendered a text placeholder instead of the decoded PIP bitmap, and `PreviewCanvas` only drew an effect label without applying motion/colour transforms | `TimelineOperationsTest.moveAndResizeOverlay_updatesStartAndDurationWithinBounds`, `TimelineOperationsTest.captionSegmenter_splitsTranscriptAcrossWindow` | `.maestro/timeline_edit_and_pip.yaml` |
