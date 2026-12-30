package uk.heatherherbert.outofshot.domain.model

import kotlinx.serialization.Serializable

/** Current JSON schema version for persisted [ProjectState] payloads. */
const val CURRENT_SCHEMA_VERSION = 1

/** Default duration for still photos and blank clips when imported. */
const val DEFAULT_STILL_DURATION_MS = 5_000L

/** Minimum allowed duration of any clip or overlay after trimming or splitting. */
const val MIN_CLIP_DURATION_MS = 100L

/** Default canvas aspect ratio used for new projects. */
val DEFAULT_ASPECT_RATIO = AspectRatioPreset.PORTRAIT_9_16

/** Immutable, non-destructive editing state for a single Out of Shot project. */
@Serializable
data class ProjectState(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val id: String,
    val title: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val canvas: CanvasConfig = CanvasConfig(),
    val videoClips: List<VideoClip> = emptyList(),
    val audioClips: List<AudioClip> = emptyList(),
    val overlays: List<OverlayItem> = emptyList(),
    val effectRanges: List<EffectRange> = emptyList(),
    val globalFilter: FilterConfig = FilterConfig(),
    val globalAdjustments: ColorAdjustments = ColorAdjustments(),
    val exportConfig: ExportConfig = ExportConfig(),
    val clipAudioMuted: Boolean = false,
)

/** Aspect ratio and background settings for the output frame. */
@Serializable
data class CanvasConfig(
    val aspectRatio: AspectRatioPreset = DEFAULT_ASPECT_RATIO,
    val fitMode: CanvasFitMode = CanvasFitMode.FIT,
    val background: CanvasBackground = CanvasBackground.ColorFill(0xFF1F1B2E),
)

/** Standard mobile and landscape canvas ratios matching InShot. */
@Serializable
enum class AspectRatioPreset(val label: String, val widthRatio: Float, val heightRatio: Float) {
    ORIGINAL("Original", 9f, 16f),
    PORTRAIT_9_16("9:16", 9f, 16f),
    PORTRAIT_4_5("4:5", 4f, 5f),
    SQUARE_1_1("1:1", 1f, 1f),
    PORTRAIT_3_4("3:4", 3f, 4f),
    LANDSCAPE_16_9("16:9", 16f, 9f),
    PORTRAIT_2_3("2:3", 2f, 3f),
}

/** Determines whether source clips fit inside or crop to fill the canvas. */
@Serializable
enum class CanvasFitMode {
    FIT,
    FILL,
}

/** Background fill rendered behind letterboxed clips. */
@Serializable
sealed interface CanvasBackground {
    @Serializable
    data class ColorFill(val argbColor: Long) : CanvasBackground

    @Serializable
    data class BlurredFrame(val intensity: Float = 0.5f) : CanvasBackground
}

/** Type of source media on the main video track or PIP layer. */
@Serializable
enum class MediaKind {
    VIDEO,
    IMAGE,
    BLANK,
}

/** A single clip on the main sequential video track. */
@Serializable
data class VideoClip(
    val id: String,
    val uriString: String,
    val displayName: String,
    val kind: MediaKind,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val speed: Float = 1.0f,
    val speedCurve: SpeedCurvePreset = SpeedCurvePreset.NONE,
    val volume: Float = 1.0f,
    val isMuted: Boolean = false,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val isReversed: Boolean = false,
    val cropZoom: Float = 1.0f,
    val filter: FilterConfig? = null,
    val adjustments: ColorAdjustments? = null,
    val transitionAfter: TransitionType = TransitionType.NONE,
    val transitionDurationMs: Long = 500L,
    val isMissing: Boolean = false,
    val blankColorArgb: Long = 0xFF1F1B2E,
) {
    /** Effective playback duration on the timeline after trimming and speed scaling. */
    val effectiveDurationMs: Long
        get() {
            val trimmed = (trimEndMs - trimStartMs).coerceAtLeast(MIN_CLIP_DURATION_MS)
            val safeSpeed = speed.coerceIn(0.1f, 10.0f)
            return (trimmed / safeSpeed).toLong().coerceAtLeast(MIN_CLIP_DURATION_MS)
        }
}

/** Speed ramp preset applied across a video clip. */
@Serializable
enum class SpeedCurvePreset(val label: String) {
    NONE("Normal"),
    MONTAGE("Montage"),
    HERO("Hero"),
    BULLET("Bullet"),
    JUMP_CUT("Jump"),
    FLASH_IN("Flash In"),
}

/** Transition played between consecutive video clips. */
@Serializable
enum class TransitionType(val label: String) {
    NONE("None"),
    FADE("Fade"),
    DISSOLVE("Dissolve"),
    SLIDE_LEFT("Slide L"),
    SLIDE_RIGHT("Slide R"),
    ZOOM_IN("Zoom In"),
    GLITCH("Glitch"),
}

/** An audio track item (music, SFX, extracted audio, or voice-over). */
@Serializable
data class AudioClip(
    val id: String,
    val uriString: String,
    val title: String,
    val sourceDurationMs: Long,
    val timelineStartMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val volume: Float = 1.0f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val isVoiceOver: Boolean = false,
    val isExtracted: Boolean = false,
) {
    /** Effective duration of this audio segment on the timeline. */
    val effectiveDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(MIN_CLIP_DURATION_MS)
}

/** Spatial transform keyframe applied to an overlay layer. */
@Serializable
data class Keyframe(
    val timeOffsetMs: Long,
    val offsetX: Float,
    val offsetY: Float,
    val scale: Float = 1.0f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1.0f,
)

/** In/out/combo motion animation for overlays. */
@Serializable
enum class OverlayAnimation(val label: String) {
    NONE("None"),
    FADE("Fade"),
    POP("Pop"),
    SLIDE_UP("Slide Up"),
    BOUNCE("Bounce"),
    TYPEWRITER("Type"),
}

/** Font choices bundled with Out of Shot (all SIL OFL). */
@Serializable
enum class OverlayFont(val label: String) {
    FREDOKA("Fredoka"),
    NUNITO_SANS("Nunito Sans"),
    BANGERS("Bangers"),
}

/** Visual style preset for caption overlays. */
@Serializable
enum class CaptionTemplate(
    val label: String,
    val textColorArgb: Long,
    val backgroundColorArgb: Long,
) {
    CLASSIC("Classic", 0xFFFFFFFF, 0x991F1B2E),
    TRANS_BLUE_PILL("Sky Pill", 0xFF1F1B2E, 0xE655CDFC),
    TRANS_PINK_PILL("Blush Pill", 0xFF1F1B2E, 0xE6F7A8B8),
    GLOW("Glow", 0xFF55CDFC, 0x00000000),
    VLOG("Vlog", 0xFFFFFFFF, 0xCC2D2B35),
}

/** Green-screen removal settings for a PIP layer. */
@Serializable
data class ChromaKeyConfig(
    val enabled: Boolean = false,
    val keyColorArgb: Long = 0xFF00C853,
    val similarity: Float = 0.35f,
    val smoothness: Float = 0.15f,
)

/** Clipping mask shape applied to a PIP overlay. */
@Serializable
enum class PipMaskShape(val label: String) {
    NONE("Rect"),
    ROUNDED("Rounded"),
    CIRCLE("Circle"),
    PILL("Pill"),
}

/** Blend mode applied when compositing a PIP overlay over the main track. */
@Serializable
enum class PipBlendMode(val label: String) {
    NORMAL("Normal"),
    SCREEN("Screen"),
    MULTIPLY("Multiply"),
    OVERLAY("Overlay"),
}

/** A single freehand stroke drawn in Doodle mode using normalized (0..1) coordinates. */
@Serializable
data class DoodleStroke(
    val brush: DoodleBrush,
    val colorArgb: Long,
    val widthDp: Float,
    val opacity: Float,
    val points: List<NormalizedPoint>,
)

/** Point in normalized preview coordinates (`0f..1f`). */
@Serializable
data class NormalizedPoint(val x: Float, val y: Float)

/** Brush styles matching the reference InShot doodle panel. */
@Serializable
enum class DoodleBrush(val label: String) {
    SOLID("Solid"),
    DASHED("Dashed"),
    ARROW("Arrow"),
    GLOW("Glow"),
}

/** Sealed hierarchy of timeline overlays rendered on top of the main video track. */
@Serializable
sealed interface OverlayItem {
    val id: String
    val startMs: Long
    val durationMs: Long
    val offsetX: Float
    val offsetY: Float
    val scale: Float
    val rotationDegrees: Float
    val opacity: Float
    val zIndex: Int
    val animation: OverlayAnimation
    val keyframes: List<Keyframe>

    /** End time of this overlay on the project timeline. */
    val endMs: Long
        get() = startMs + durationMs

    @Serializable
    data class Text(
        override val id: String,
        val text: String,
        val font: OverlayFont = OverlayFont.FREDOKA,
        val textColorArgb: Long = 0xFFFFFFFF,
        val backgroundColorArgb: Long = 0x991F1B2E,
        val useBackgroundPill: Boolean = true,
        val fontSizeSp: Float = 28f,
        override val startMs: Long,
        override val durationMs: Long = 3_000L,
        override val offsetX: Float = 0f,
        override val offsetY: Float = 0f,
        override val scale: Float = 1.0f,
        override val rotationDegrees: Float = 0f,
        override val opacity: Float = 1.0f,
        override val zIndex: Int = 10,
        override val animation: OverlayAnimation = OverlayAnimation.NONE,
        override val keyframes: List<Keyframe> = emptyList(),
    ) : OverlayItem

    @Serializable
    data class Sticker(
        override val id: String,
        val emojiOrLabel: String,
        val imageUriString: String? = null,
        override val startMs: Long,
        override val durationMs: Long = 3_000L,
        override val offsetX: Float = 0f,
        override val offsetY: Float = -0.15f,
        override val scale: Float = 1.0f,
        override val rotationDegrees: Float = 0f,
        override val opacity: Float = 1.0f,
        override val zIndex: Int = 11,
        override val animation: OverlayAnimation = OverlayAnimation.POP,
        override val keyframes: List<Keyframe> = emptyList(),
    ) : OverlayItem

    @Serializable
    data class Doodle(
        override val id: String,
        val strokes: List<DoodleStroke>,
        override val startMs: Long,
        override val durationMs: Long = 3_000L,
        override val offsetX: Float = 0f,
        override val offsetY: Float = 0f,
        override val scale: Float = 1.0f,
        override val rotationDegrees: Float = 0f,
        override val opacity: Float = 1.0f,
        override val zIndex: Int = 12,
        override val animation: OverlayAnimation = OverlayAnimation.NONE,
        override val keyframes: List<Keyframe> = emptyList(),
    ) : OverlayItem

    @Serializable
    data class Pip(
        override val id: String,
        val uriString: String,
        val displayName: String,
        val kind: MediaKind,
        val volume: Float = 1.0f,
        val chromaKey: ChromaKeyConfig = ChromaKeyConfig(),
        val maskShape: PipMaskShape = PipMaskShape.ROUNDED,
        val blendMode: PipBlendMode = PipBlendMode.NORMAL,
        val scaleX: Float = 1.0f,
        val scaleY: Float = 1.0f,
        val skewX: Float = 0f,
        val skewY: Float = 0f,
        override val startMs: Long,
        override val durationMs: Long = 3_000L,
        override val offsetX: Float = 0.2f,
        override val offsetY: Float = 0.2f,
        override val scale: Float = 0.45f,
        override val rotationDegrees: Float = 0f,
        override val opacity: Float = 1.0f,
        override val zIndex: Int = 5,
        override val animation: OverlayAnimation = OverlayAnimation.FADE,
        override val keyframes: List<Keyframe> = emptyList(),
    ) : OverlayItem

    @Serializable
    data class Caption(
        override val id: String,
        val text: String,
        val template: CaptionTemplate = CaptionTemplate.CLASSIC,
        val font: OverlayFont = OverlayFont.FREDOKA,
        override val startMs: Long,
        override val durationMs: Long = 2_500L,
        override val offsetX: Float = 0f,
        override val offsetY: Float = 0.35f,
        override val scale: Float = 1.0f,
        override val rotationDegrees: Float = 0f,
        override val opacity: Float = 1.0f,
        override val zIndex: Int = 15,
        override val animation: OverlayAnimation = OverlayAnimation.FADE,
        override val keyframes: List<Keyframe> = emptyList(),
    ) : OverlayItem
}

/** Timed video effect block displayed on the effects lane above the main track. */
@Serializable
data class EffectRange(
    val id: String,
    val effect: VideoEffectType,
    val category: EffectCategory,
    val startMs: Long,
    val durationMs: Long = 2_000L,
    val intensity: Float = 0.65f,
) {
    /** End timestamp on the project timeline. */
    val endMs: Long
        get() = startMs + durationMs
}

/** Effect category tabs mirroring InShot. */
@Serializable
enum class EffectCategory(val label: String) {
    BASIC("Basic"),
    GLITCH("Glitch"),
    FADE("Fade"),
    FILM("Film"),
    BLUR("Blur"),
    BEATS("Beats"),
}

/** Built-in offline video effects rendered via Media3 GL/Matrix effects. */
@Serializable
enum class VideoEffectType(val label: String, val category: EffectCategory) {
    ZOOM_IN("Zoom In", EffectCategory.BASIC),
    ZOOM_OUT("Zoom Out", EffectCategory.BASIC),
    TREMBLE("Tremble", EffectCategory.BASIC),
    RGB_SPLIT("RGB Split", EffectCategory.GLITCH),
    VHS("VHS", EffectCategory.GLITCH),
    WHITE_FADE("White Fade", EffectCategory.FADE),
    BLACK_FADE("Black Fade", EffectCategory.FADE),
    WARM_GRAIN("Warm Grain", EffectCategory.FILM),
    SEPIA_NOIR("Noir", EffectCategory.FILM),
    SOFT_BLUR("Soft Blur", EffectCategory.BLUR),
    PULSE("Pulse", EffectCategory.BEATS),
}

/** Colour grading preset applied globally or per clip. */
@Serializable
data class FilterConfig(
    val preset: FilterPreset = FilterPreset.ORIGINAL,
    val intensity: Float = 1.0f,
)

/** Offline colour filter presets with warm, welcoming tones by default. */
@Serializable
enum class FilterPreset(val label: String) {
    ORIGINAL("Original"),
    BRIGHT("Bright"),
    BLUSH("Blush"),
    LATTE("Latte"),
    VINTAGE("Vintage"),
    MOODY("Moody"),
    CREAM("Cream"),
    MINT("Mint"),
    AMBER("Amber"),
    MONO("Mono"),
}

/** Manual colour adjustment sliders (`-1f..1f`, except vignette/fade/sharpen `0f..1f`). */
@Serializable
data class ColorAdjustments(
    val lightness: Float = 0f,
    val contrast: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val saturation: Float = 0f,
    val hue: Float = 0f,
    val fade: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val vignette: Float = 0f,
    val sharpen: Float = 0f,
    val curveShadows: Float = 0f,
    val curveMidtones: Float = 0f,
    val curveHighlights: Float = 0f,
) {
    /** True when all adjustment sliders remain at their neutral default values. */
    val isNeutral: Boolean
        get() = lightness == 0f &&
            contrast == 0f &&
            warmth == 0f &&
            tint == 0f &&
            saturation == 0f &&
            hue == 0f &&
            fade == 0f &&
            highlights == 0f &&
            shadows == 0f &&
            vignette == 0f &&
            sharpen == 0f &&
            curveShadows == 0f &&
            curveMidtones == 0f &&
            curveHighlights == 0f
}

/** User-selected MP4 export parameters. */
@Serializable
data class ExportConfig(
    val resolution: ExportResolution = ExportResolution.FHD_1080P,
    val frameRate: ExportFrameRate = ExportFrameRate.FPS_30,
    val formatLabel: String = "MP4",
)

/** Supported export heights (filtered at runtime to device encoder capabilities). */
@Serializable
enum class ExportResolution(val label: String, val shortSidePx: Int) {
    HD_720P("720p", 720),
    FHD_1080P("1080p", 1080),
    QHD_2K("2K", 1440),
    UHD_4K("4K", 2160),
}

/** Supported export frame rates. */
@Serializable
enum class ExportFrameRate(val label: String, val fps: Int) {
    FPS_24("24fps", 24),
    FPS_25("25fps", 25),
    FPS_30("30fps", 30),
    FPS_50("50fps", 50),
    FPS_60("60fps", 60),
}
