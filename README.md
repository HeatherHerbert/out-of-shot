# Out of Shot

A free, offline-first, ad-free, watermark-free Android video editor mirroring InShot's portrait editing layout and styled with The Polycule visual identity.

## Features
- **Zero ads, zero paywalls, zero watermarks, zero `INTERNET` permission**
- Drafts home with autosave, crash recovery, rename, duplicate, delete, and missing-media handling
- Multi-select in-app media picker (`Video` / `Photo` / `All` + `Blank` canvas)
- Multi-track portrait editor with preview canvas, drag/pinch/rotate overlays, playback strip, and scrollable toolbars
- Clip trim, split, delete, reorder, duplicate, replace, mute/volume, fade-in/out
- Canvas aspect ratios (`Original`, `9:16`, `16:9`, `1:1`, `4:5`, `3:4`, `2:3`) and colour/blur backgrounds
- Audio tracks (device music picker, SAF open, extract audio from video, voice-over recording, waveform preview)
- Text overlays (Fredoka, Nunito Sans, Bangers fonts, colours, pill backgrounds, animations)
- Stickers (bundled emoji/shapes + local image/GIF import) & Doodle brush canvas (solid, dashed, arrow, glow)
- Picture-in-Picture (PIP) layers with ordering and chroma key controls
- Colour Filters, Adjustments (Lightness, Contrast, Warmth, Tint, Saturation, Fade, Highlights, Shadows, Vignette, Sharpen), and Video Effects (Basic, Glitch, Fade, Film, Blur, Beats)
- Speed controls (constant `0.1x–10x` and curve ramps), Transitions, and Keyframes
- On-device Auto Captions studio with style templates (100% local, zero server uploads)
- Hardware-accelerated MP4 export via AndroidX Media3 Transformer (resolution/FPS encoder checks, storage check, foreground notification, cancel cleanup, Share Sheet)

## Building & Testing
```bash
./gradlew ktlintCheck lintDebug testDebugUnitTest assembleDebug
```

## Spec & Documentation
- [docs/spec.md](docs/spec.md)
- [docs/dependencies.md](docs/dependencies.md)
- [docs/fix-log.md](docs/fix-log.md)
- [REVIEW.md](REVIEW.md)
