# Out of Shot — Product & Technical Specification

> A free, open, ad-free, watermark-free phone video editor mirroring the layout and workflow of InShot, styled with The Polycule visual identity.

---

## 1. Goals & Non-Goals

### Goals
- Mirror InShot's fast, portrait-first mobile editing layout and multi-track timeline (as captured in `XRecorder_20261230_01.mp4`), using original icons, assets and styling rather than InShot's own.
- **Zero** ads, **zero** Pro paywalls or upsell banners, **zero** watermarks on export.
- **Privacy-first & offline-first:** no accounts, no analytics, no Firebase/Play Services/Crashlytics, no cloud uploads.
- Warm, welcoming UI using The Polycule palette and typography.
- Full adherence to Heather's Kotlin/Compose standards, atomic commits, `ktlint`, Android Lint (`warningsAsErrors`), unit regression tests, and Maestro E2E tests.

### Non-Goals (for initial releases)
- Cloud asset marketplaces / stock music & sticker stores (users import their own local audio/images/GIFs and use bundled open-licensed packs).
- Social media direct-login publishing (use standard Android Share Sheet after export).
- Desktop or iOS builds in v1 (Android-first; architecture keeps timeline/project model platform-agnostic).

---

## 2. Recommended Tech Stack

Matching the existing Android setup in `transition-toolkit` and `Kotlin coding standards & style specification.md`:

- **Platform:** Android (minSdk 26 / targetSdk latest stable available locally)
- **Language:** Kotlin 2.x, Coroutines & `StateFlow`
- **UI:** Jetpack Compose + Material 3 (custom theme tokens from Visual Style Guide)
- **Media Engine:**
  - **AndroidX Media3 (`media3-exoplayer`, `media3-transformer`, `media3-effect`, `media3-ui`)** for playback, trimming, effects, audio and hardware-accelerated MP4 export.
  - **Timeline preview:** `CompositionPlayer` (in `media3-transformer`), so preview and export are built from the same `Composition`. ExoPlayer is only for single-file previews, such as the picker and the finished export.
  - **Risk:** as of December 2026 `CompositionPlayer` is experimental. Its guide supports one video sequence plus one audio sequence; previews with several video sequences, including PIP, are still in development. See the feasibility checks in section 6.
  - **Custom Canvas / GLSL shaders** (via Media3 `GlEffect`) for video effects (glitch, tremble/zoom, fade, blur, film grain) and colour adjustments.
- **Persistence:** Room (draft projects, recent media metadata) + JSON-serialisable non-destructive timeline model (`kotlinx.serialization`)
- **DI:** Hilt (matching `transition-toolkit`)
- **Fonts:** Bundled static TTFs — **Fredoka** (Bold/SemiBold/Medium/Regular), **Nunito Sans** (Regular/SemiBold), **Bangers** (optional video overlay font)
- **Tooling & QA:** Gradle version catalogue (`gradle/libs.versions.toml`), `ktlint` (`android_studio` style), Android Lint (`warningsAsErrors`), JUnit + coroutines-test for unit/regression tests, **Maestro** (`.maestro/`) for E2E flows.
- **Branch Prefix:** `OOSH` (Out Of SHot — to be registered in `Obsidian/Coding/Best practices/Git commits, branches and releases.md`).

> **Note:** Every third-party dependency will be vetted in `docs/dependencies.md` following `Third-party package evaluation.md`.

---

## 3. Visual Design System

From `YouTube videos/Visual style guide.md`:

### Colour Tokens
| Token | Hex | Role in Out of Shot |
|-------|-----|---------------------|
| **Trans Blue** | `#55CDFC` | Primary accent, active tool indicator, selected clip border, Export CTA (with Warm Dark text), sliders |
| **Trans Pink** | `#F7A8B8` | Secondary accent, `+` add-clip FAB, audio/keyframe highlights, warmth accents |
| **White** | `#FFFFFF` | Primary text on dark editor surface, playhead line, icons |
| **Warm Dark** | `#1F1B2E` | Default editor background, toolbar, timeline panel, bottom sheets |
| **Soft Lavender** | `#F2EEFF` | Optional light mode surface, card fills, draft list tiles |
| **Text Dark** | `#2D2B35` | Body text on light surfaces |

- Soft elevated surface for dark mode panels/sheets: `#2A243D` (derived warm tint, no cold greys).
- Rounded corners throughout (`12.dp`–`20.dp` sheets/cards, pill buttons, `48.dp` minimum touch targets).
- No neon/acid accents, no harsh drop shadows, no all-caps shouting.
- Text and icons on Trans Blue or Trans Pink fills use Warm Dark (`#1F1B2E`), never white, for readable contrast.

### Typography
- **Fredoka:** Screen titles, toolbar labels, buttons, dialog headers.
- **Nunito Sans:** Timecodes, secondary labels, export stats, settings copy.
- **Bangers:** Available as a user-selectable video overlay font (alongside Fredoka & Nunito Sans).

---

## 4. Screen & Feature Specification (from `XRecorder_20261230_01.mp4`)

### 4.1 Home & Media Picker
- **Drafts Home:** Recent editable projects with thumbnail, duration, last-modified timestamp, rename/duplicate/delete. Big rounded "New Project" button.
- **Missing media:** If a draft's source file has gone, the draft still opens, marks the affected clips and offers Replace or Remove.
- **Media Picker:** Tabs for `Video`, `Photo`, `All`; album dropdown (`Recent`, folders); `Blank` canvas tile; duration badge per clip; multi-select with order numbers; confirm button.

### 4.2 Main Editor Layout (Portrait)
1. **Top Bar:**
   - Back/Save Draft button (left)
   - Undo / Redo indicator (or in playback strip, matching InShot)
   - **Export** button (top right, Trans Blue pill)
2. **Preview Canvas (~50–55% height):**
   - Live video composition respecting selected aspect ratio (`Canvas`).
   - Direct manipulation gestures: drag, pinch-to-scale, rotate, snap-to-centre guides for Text, Stickers, Doodles, and PIP overlays.
   - Fullscreen preview toggle.
3. **Playback Control Strip:**
   - Undo, Redo, Play/Pause (centre), Keyframe diamond / Link element, Fullscreen.
4. **Main Horizontal Toolbar:**
   - `Canvas` (aspect ratio presets: Original, 9:16, 16:9, 1:1, 4:5, 3:4, 2:3; fit/fill; background blur, colour, gradient/pattern)
   - `Audio` (switches to Audio lane toolbar)
   - `Sticker` (switches to Overlay lane toolbar: Sticker, Text, Captions, Doodle)
   - `Text` (add/edit text overlay directly)
   - `Effect` (switches to Effect/Filter/Adjust toolbar)
   - `Filter` (colour filters + intensity slider)
   - `PIP` (Picture-in-Picture video/image overlay with crop, mask, opacity, chroma key, blend)
   - `Precut` / `Trim` (trim/cut/cut-out range on selected clip)
   - `Split` (split clip or overlay at playhead)
   - `Delete` (remove selected clip or overlay)
   - `Volume` (clip audio volume, fade in/out, mute)
   - `Speed` (constant `0.1x`–`10x` + curve/ramp presets)
   - `Crop` / `Rotate` / `Flip` / `Reverse`
   - `Animation` (in/out/combo transitions for overlays & clips)
   - `Duplicate` / `Replace`
5. **Multi-Track Timeline (bottom ~25–30%):**
   - Left fixed controls: `+` button (add clip/photo/blank) and `Mute Clip` toggle.
   - Vertical white playhead fixed at centre; timecode ruler above (`00:00`, `00:02`, ...) and current/total duration (`0:00.0 / 0:06.0`).
   - Pinch-to-zoom timeline scale.
   - **Main Video Track:** Filmstrip thumbnail blocks, long-press to reorder clips, transition badges between clips.
   - **Overlay Lanes:** Stacked colour-coded pills above main track for Doodle, Sticker, Text, Effect/Filter ranges, PIP clips, and Audio waveforms.
   - **Contextual Sub-Toolbar:** Dynamically shown when a track item is selected (Edit, Split, Trim, Delete, Duplicate, Layer Order/Front, Keyframe, Filter, Volume, etc.).

### 4.3 Sub-Modes Captured in Reference Video
- **Sticker & Doodle Mode:**
  - Emoji / bundled sticker tabs + local image/GIF import.
  - Doodle canvas with brush styles (solid, dashed, arrow, neon/glow), size slider, opacity slider, rainbow colour picker, eraser, undo/redo, clear/reset.
- **Audio Picker & Track Mode:**
  - Tabs: `My Music` (device audio via MediaStore + `OPEN FROM >` file picker), `Effects` (optional bundled SFX), `Favourites` / `Recent`.
  - **Extract audio from video** action.
  - Inline waveform preview with scrub + `+` add button.
  - Voice-over `Record` directly onto timeline.
  - Volume, fade-in/out, split, delete, duplicate.
- **Effect, Filter & Adjust Mode:**
  - **Effects:** Categorised (`Basic`, `Glitch`, `Fade`, `Film`, `Blur`, `Beats`) with duration bar on timeline and strength/value slider.
  - **Filters:** Categorised presets with `0–100` intensity slider.
  - **Adjust:** Sliders for Lightness, Contrast, Warmth, Tint, Saturation, Fade, Highlights, Shadows, Sharpen, Vignette (with optional HSL & Curves in a later phase).
- **Text & Captions:**
  - Styled text overlays (fonts incl. Fredoka, Nunito Sans, Bangers; colour, outline, background pill, shadow, alignment, opacity, in/out animation).
  - **Auto Captions (optional phase):** On-device speech-to-text (bundled `whisper.cpp`, or Android's strictly on-device recogniser where available; never the default `SpeechRecognizer`, which may send audio to a server) with style templates (Classic, Glow, Lower-Third Pill), language selector, no 1-minute limit, no ads.
- **Export Flow:**
  - Sheet with Resolution (`720p`, `1080p`, `2K`, `4K`), Frame Rate (`24`, `25`, `30`, `50`, `60 fps`), Format (`MP4`), and **Estimated file size**.
  - Clean progress screen with percentage & cancel button.
  - Only offer resolutions and frame rates the device can encode.
  - Check free storage before starting. If an export fails or is cancelled, explain why and delete the partial file.
  - Export continues when the app is in the background, with a progress notification.
  - Completion screen with playback preview, "Saved to Gallery" confirmation, and Android Share Sheet shortcuts. **Zero watermark, zero ads.**

---

## 5. Architecture & Non-Destructive Model

```text
app/src/main/java/uk/heatherherbert/outofshot/
├── data/          # Room draft DB, MediaStore/SAF picker, JSON project serializer
├── domain/        # Pure Kotlin timeline model, command history (Undo/Redo), export config
├── media/         # Media3 preview engine, GlEffect shaders, audio mixer, Transformer exporter
├── ui/
│   ├── theme/     # Trans palette, Fredoka/Nunito typography, rounded shapes
│   ├── home/      # Drafts & project list
│   ├── picker/    # Media & audio pickers
│   ├── editor/    # Top bar, preview canvas, playback strip, toolbars, timeline
│   ├── tools/     # Canvas, Text, Sticker, Doodle, Effect, Filter, Adjust, Speed, PIP sheets
│   └── export/    # Export settings sheet & progress/share screen
└── util/          # Stripped logger wrapper, timecode formatters, file size estimator
```

- **Undo/Redo:** Immutable `ProjectState` snapshots (bounded command stack) so every edit is cleanly reversible and easily unit-tested.
- **Autosave & recovery:** Save the draft after every committed edit, and restore it after a crash or the system closing the app.
- **Source media:** Keep links to originals rather than copying large videos. Persist access for files opened through SAF, and copy into app storage anything whose access cannot be persisted, along with voice-overs and imported stickers.
- **Project format:** The JSON model carries a schema version, with tested migrations so app updates never break old drafts.
- **Mixed media:** Clips with different resolutions, frame rates and rotations are conformed to the project's settings. HDR clips are tone-mapped to SDR in v1.
- **StrictMode:** Enabled in debug builds to catch main-thread disk/network calls.
- **Permissions:** The in-app album picker uses `READ_MEDIA_VIDEO` / `READ_MEDIA_IMAGES` / `READ_MEDIA_AUDIO` on Android 13+, and `READ_EXTERNAL_STORAGE` on Android 8–12. Each is requested only when first needed. Handle Android 14+ partial access, and fall back to Photo Picker / SAF if access is refused. If the app is published on Google Play, check its photo and video permissions policy first, as Photo Picker may be required instead.
- **Other permissions:** `RECORD_AUDIO` when Voice-over is first used, plus the notification and foreground-service permissions needed for background export.
- **Privacy:** No `INTERNET` permission. Adding it later would need an explicit decision.

---

## 6. Phased Delivery Plan

### Phase 0 — Feasibility checks

Small throwaway prototypes, run on a real phone before the design is fixed:

| Check | Why | If it fails |
|-------|-----|-------------|
| `CompositionPlayer` previewing trimmed clips plus an audio track | Everything depends on it, and it is experimental | ExoPlayer playlist for Phase 1, with a custom preview compositor later |
| Preview matches export | Users must get what they saw | Share one effects pipeline between both |
| PIP and layered video preview | Multiple video sequences are still in development | Custom compositor, or delay PIP |
| Clip transitions, reverse, chroma key, blend modes, speed ramps | Built-in Media3 support has not been confirmed | Custom shaders or pre-rendered clips, or drop the feature |

### Delivery phases

1. **Phase 1 — Core Editor (MVP):**
   - Repo scaffold, theme (Trans palette + Fredoka/Nunito), `ktlint`/Lint CI, media picker.
   - Drafts with autosave, crash recovery and missing-media handling.
   - Main editor layout: preview, playback strip, main toolbar, single video track.
   - Import, trim, split, delete, reorder, undo/redo, and 1080p MP4 export with no watermark.
   - **Done when:** the targets below are met, and a Maestro flow covers import, trim, split, reorder, undo and export.
   - **Phase 1.1:** Canvas aspect ratio & background, clip volume/mute, Duplicate/Replace, and the remaining export resolutions and frame rates.
2. **Phase 2 — Overlays & Audio:**
   - Audio track (device music picker, extract audio from video, voice-over recording, volume/fade/waveform).
   - Text overlays (Fredoka/Nunito/Bangers, colours, backgrounds, drag/pinch/rotate).
   - Stickers (bundled emoji/graphics + local image/GIF import) & Doodle brush canvas (solid, dashed, glow).
   - PIP (Picture-in-Picture) overlays with layer ordering.
3. **Phase 3 — Effects, Filters & Motion:**
   - Filter presets + Adjust sliders (`GlEffect` pipeline).
   - Video Effects (glitch, zoom/tremble, fade, blur) on timeline bars.
   - Speed (constant + curve ramp), transitions between clips, keyframes, crop/rotate/flip/reverse.
   - Animation (in/out/combo) for clips and overlays.
4. **Phase 4 — Smart / Advanced Tools:**
   - On-device Auto Captions (Whisper / offline STT) with templates (no 1-min cap).
   - Chroma key (green screen), masks and blend modes for PIP layers.
   - HSL / Curves adjustment & optional AI/cutout tools.

### Phase 1 targets (starting proposals, to confirm on the target phone)
- A five-minute 1080p project of 20 clips plays at 30 fps without visible stutter.
- Scrubbing shows the new frame within 150 ms.
- Exported duration is within one frame of the timeline, with no audible or visible audio drift.
- Force-closing the app loses no more than the last edit.

---

## 7. Open Questions Before Implementation

1. **Repo visibility & name:** Should I create `Heather-Herbert/out-of-shot` as **public** or **private**, and are you happy with the 4-letter branch prefix **`OOSH`**?
2. **Platform & stack:** Confirming you want **native Android (Kotlin + Jetpack Compose + Media3)** matching `transition-toolkit` (rather than Flutter/React Native)? *Recommended: yes.*
3. **Minimum Android version & target device:** What Android version / phone are you targeting (your screen recording shows Android 17)? `minSdk 26` works broadly.
4. **AI / Pro-style features from InShot:** Do you want **on-device Auto Captions** in the roadmap (e.g. bundled Whisper model — larger APK, fully offline), or skip AI features (`AI Speech`, `AI Cut`, `AI Effect`, `Voice Enhance`) for now? *Recommended: leave captions until Phase 4 and skip the rest.*
5. **App icon & branding:** Do you want the warm dark (`#1F1B2E`) icon with trans blue/pink accents and a playful "out of shot" clapperboard/frame motif?
6. **Release scope:** Should Phase 1–3 be our target for `v1.0`, or do you want a usable Phase 1 APK on your phone first and iterate from there? *Recommended: Phase 1 APK first, then set the v1.0 scope.*
7. **Licence & distribution:** Which open-source licence should it use, and will it be released through Google Play, F-Droid, or direct APK downloads? This affects dependencies, bundled fonts/stickers and media permissions.
