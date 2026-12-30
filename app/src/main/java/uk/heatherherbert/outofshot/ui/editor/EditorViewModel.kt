package uk.heatherherbert.outofshot.ui.editor

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uk.heatherherbert.outofshot.data.media.DeviceAudioItem
import uk.heatherherbert.outofshot.data.media.DeviceMediaItem
import uk.heatherherbert.outofshot.data.media.LocalMediaScanner
import uk.heatherherbert.outofshot.data.repository.DraftRepository
import uk.heatherherbert.outofshot.domain.editor.TimelineOperations
import uk.heatherherbert.outofshot.domain.editor.UndoHistory
import uk.heatherherbert.outofshot.domain.model.AspectRatioPreset
import uk.heatherherbert.outofshot.domain.model.AudioClip
import uk.heatherherbert.outofshot.domain.model.CanvasBackground
import uk.heatherherbert.outofshot.domain.model.CanvasFitMode
import uk.heatherherbert.outofshot.domain.model.CaptionTemplate
import uk.heatherherbert.outofshot.domain.model.ChromaKeyConfig
import uk.heatherherbert.outofshot.domain.model.ColorAdjustments
import uk.heatherherbert.outofshot.domain.model.DEFAULT_STILL_DURATION_MS
import uk.heatherherbert.outofshot.domain.model.DoodleStroke
import uk.heatherherbert.outofshot.domain.model.EffectRange
import uk.heatherherbert.outofshot.domain.model.ExportConfig
import uk.heatherherbert.outofshot.domain.model.FilterConfig
import uk.heatherherbert.outofshot.domain.model.FilterPreset
import uk.heatherherbert.outofshot.domain.model.MediaKind
import uk.heatherherbert.outofshot.domain.model.OverlayAnimation
import uk.heatherherbert.outofshot.domain.model.OverlayFont
import uk.heatherherbert.outofshot.domain.model.OverlayItem
import uk.heatherherbert.outofshot.domain.model.PipBlendMode
import uk.heatherherbert.outofshot.domain.model.PipMaskShape
import uk.heatherherbert.outofshot.domain.model.ProjectState
import uk.heatherherbert.outofshot.domain.model.SpeedCurvePreset
import uk.heatherherbert.outofshot.domain.model.TransitionType
import uk.heatherherbert.outofshot.domain.model.VideoClip
import uk.heatherherbert.outofshot.domain.model.VideoEffectType
import uk.heatherherbert.outofshot.media.AudioExtractor
import uk.heatherherbert.outofshot.media.AutoCaptionResult
import uk.heatherherbert.outofshot.media.BundledSfx
import uk.heatherherbert.outofshot.media.ExportUiState
import uk.heatherherbert.outofshot.media.OfflineSfxLibrary
import uk.heatherherbert.outofshot.media.OnDeviceCaptionGenerator
import uk.heatherherbert.outofshot.media.VideoExporter
import uk.heatherherbert.outofshot.media.VoiceOverRecorder

/** Active bottom tool panel opened inside the editor. */
enum class EditorToolSheet {
    NONE,
    CANVAS,
    AUDIO,
    STICKER,
    TEXT,
    DOODLE,
    EFFECT,
    FILTER,
    ADJUST,
    SPEED,
    VOLUME,
    CROP,
    TRANSITION,
    CAPTIONS,
    CHROMA_KEY,
    PIP_TRANSFORM,
    ANIMATION,
    EXPORT,
}

/** UI state emitted by [EditorViewModel]. */
data class EditorUiState(
    val project: ProjectState,
    val playheadMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isFullscreenPreview: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val selectedClipId: String? = null,
    val selectedOverlayId: String? = null,
    val selectedAudioId: String? = null,
    val selectedEffectId: String? = null,
    val activeSheet: EditorToolSheet = EditorToolSheet.NONE,
    val deviceAudioItems: List<DeviceAudioItem> = emptyList(),
    val isRecordingVoiceOver: Boolean = false,
    val isGeneratingCaptions: Boolean = false,
    val captionStatusMessage: String? = null,
    val timelineZoom: Float = 1.0f,
) {
    /** Total timeline duration across clips and overlays. */
    val totalDurationMs: Long
        get() = TimelineOperations.totalDurationMs(project)
}

/**
 * Coordinates non-destructive editing, undo/redo, autosave, local audio/voice-over, and export.
 */
@HiltViewModel
@UnstableApi
class EditorViewModel @Inject constructor(
    private val draftRepository: DraftRepository,
    private val mediaScanner: LocalMediaScanner,
    private val audioExtractor: AudioExtractor,
    private val voiceOverRecorder: VoiceOverRecorder,
    private val captionGenerator: OnDeviceCaptionGenerator,
    private val offlineSfxLibrary: OfflineSfxLibrary,
    private val videoExporter: VideoExporter,
) : ViewModel() {
    /** Offline sound effect presets bundled in the app. */
    val bundledSfxPresets: List<BundledSfx> = offlineSfxLibrary.presets
    private val initialProject = ProjectState(
        id = UUID.randomUUID().toString(),
        title = "Untitled Edit",
        createdAtMs = System.currentTimeMillis(),
        updatedAtMs = System.currentTimeMillis(),
    )
    private val history = UndoHistory(initialProject)

    private val _uiState = MutableStateFlow(EditorUiState(project = initialProject))

    /** Current editor screen state. */
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    /** Observable export progress/result stream. */
    val exportState: StateFlow<ExportUiState> = videoExporter.state

    /** Creates a new draft populated from [items] and opens it for editing. */
    fun startNewProject(items: List<DeviceMediaItem>) {
        val now = System.currentTimeMillis()
        val clips = items.map { item ->
            VideoClip(
                id = UUID.randomUUID().toString(),
                uriString = item.uriString,
                displayName = item.displayName,
                kind = item.kind,
                sourceDurationMs = item.durationMs.coerceAtLeast(1_000L),
            )
        }
        val project = ProjectState(
            id = UUID.randomUUID().toString(),
            title = "Edit ${java.text.SimpleDateFormat(
                "dd MMM HH:mm",
                java.util.Locale.UK,
            ).format(java.util.Date(now))}",
            createdAtMs = now,
            updatedAtMs = now,
            videoClips = clips,
        )
        history.reset(project)
        _uiState.value = EditorUiState(
            project = project,
            selectedClipId = clips.firstOrNull()?.id,
        )
        persist(project)
    }

    /** Creates a new draft containing a single blank canvas clip. */
    fun startBlankProject() {
        val now = System.currentTimeMillis()
        val blank = VideoClip(
            id = UUID.randomUUID().toString(),
            uriString = "",
            displayName = "Blank",
            kind = MediaKind.BLANK,
            sourceDurationMs = DEFAULT_STILL_DURATION_MS,
        )
        val project = ProjectState(
            id = UUID.randomUUID().toString(),
            title = "Blank Edit",
            createdAtMs = now,
            updatedAtMs = now,
            videoClips = listOf(blank),
        )
        history.reset(project)
        _uiState.value = EditorUiState(
            project = project,
            selectedClipId = blank.id,
        )
        persist(project)
    }

    /** Loads an existing draft by [draftId] from local Room storage. */
    fun loadDraft(draftId: String) {
        viewModelScope.launch {
            val loaded = draftRepository.loadDraft(draftId) ?: return@launch
            history.reset(loaded)
            _uiState.value = EditorUiState(
                project = loaded,
                selectedClipId = loaded.videoClips.firstOrNull()?.id,
            )
        }
    }

    /** Appends clips picked from the Media Picker into the current project. */
    fun appendClips(items: List<DeviceMediaItem>) {
        if (items.isEmpty()) {
            return
        }
        val newClips = items.map { item ->
            VideoClip(
                id = UUID.randomUUID().toString(),
                uriString = item.uriString,
                displayName = item.displayName,
                kind = item.kind,
                sourceDurationMs = item.durationMs.coerceAtLeast(1_000L),
            )
        }
        commitEdit(
            _uiState.value.project.copy(
                videoClips =
                    _uiState.value.project.videoClips + newClips,
            ),
        )
    }

    /** Appends a blank clip at the end of the timeline. */
    fun appendBlankClip() {
        val blank = VideoClip(
            id = UUID.randomUUID().toString(),
            uriString = "",
            displayName = "Blank",
            kind = MediaKind.BLANK,
            sourceDurationMs = DEFAULT_STILL_DURATION_MS,
        )
        commitEdit(
            _uiState.value.project.copy(
                videoClips =
                    _uiState.value.project.videoClips + blank,
            ),
        )
    }

    fun undo() {
        val previous = history.undo() ?: return
        _uiState.value = _uiState.value.copy(
            project = previous,
            canUndo = history.canUndo,
            canRedo = history.canRedo,
        )
        persist(previous)
    }

    fun redo() {
        val next = history.redo() ?: return
        _uiState.value = _uiState.value.copy(
            project = next,
            canUndo = history.canUndo,
            canRedo = history.canRedo,
        )
        persist(next)
    }

    fun seekTo(positionMs: Long) {
        val maxDuration = _uiState.value.totalDurationMs
        _uiState.value = _uiState.value.copy(playheadMs = positionMs.coerceIn(0L, maxDuration))
    }

    /** Advances the playhead atomically by [deltaMs] using the latest state. */
    fun advancePlayhead(deltaMs: Long) {
        val current = _uiState.value
        if (!current.isPlaying) {
            return
        }
        val step = TimelineOperations.advancePlayhead(
            currentMs = current.playheadMs,
            deltaMs = deltaMs,
            totalDurationMs = current.totalDurationMs,
        )
        _uiState.value = current.copy(
            playheadMs = step.nextPositionMs,
            isPlaying = !step.reachedEnd,
        )
    }

    fun togglePlayback() {
        _uiState.value = _uiState.value.copy(isPlaying = !_uiState.value.isPlaying)
    }

    fun setPlaying(playing: Boolean) {
        _uiState.value = _uiState.value.copy(isPlaying = playing)
    }

    fun toggleFullscreenPreview() {
        _uiState.value = _uiState.value.copy(
            isFullscreenPreview = !_uiState.value.isFullscreenPreview,
        )
    }

    fun setTimelineZoom(zoom: Float) {
        _uiState.value = _uiState.value.copy(timelineZoom = zoom.coerceIn(0.5f, 3.0f))
    }

    fun openSheet(sheet: EditorToolSheet) {
        if (sheet == EditorToolSheet.AUDIO) {
            loadDeviceAudio()
        }
        _uiState.value = _uiState.value.copy(activeSheet = sheet)
    }

    fun closeSheet() {
        _uiState.value = _uiState.value.copy(activeSheet = EditorToolSheet.NONE)
    }

    fun selectClip(clipId: String?) {
        _uiState.value = _uiState.value.copy(
            selectedClipId = clipId,
            selectedOverlayId = null,
            selectedAudioId = null,
            selectedEffectId = null,
        )
    }

    fun selectOverlay(overlayId: String?) {
        _uiState.value = _uiState.value.copy(
            selectedOverlayId = overlayId,
            selectedClipId = null,
            selectedAudioId = null,
            selectedEffectId = null,
        )
    }

    fun selectAudio(audioId: String?) {
        _uiState.value = _uiState.value.copy(
            selectedAudioId = audioId,
            selectedClipId = null,
            selectedOverlayId = null,
            selectedEffectId = null,
        )
    }

    fun selectEffect(effectId: String?) {
        _uiState.value = _uiState.value.copy(
            selectedEffectId = effectId,
            selectedClipId = null,
            selectedOverlayId = null,
            selectedAudioId = null,
        )
    }

    fun splitAtPlayhead() {
        val current = _uiState.value
        val updated = TimelineOperations.splitVideoClipAt(current.project, current.playheadMs)
        commitEdit(updated)
    }

    fun deleteSelected() {
        val current = _uiState.value
        when {
            current.selectedOverlayId != null -> {
                commitEdit(
                    TimelineOperations.deleteOverlay(current.project, current.selectedOverlayId),
                )
                _uiState.value = _uiState.value.copy(selectedOverlayId = null)
            }

            current.selectedAudioId != null -> {
                commitEdit(
                    TimelineOperations.deleteAudioClip(current.project, current.selectedAudioId),
                )
                _uiState.value = _uiState.value.copy(selectedAudioId = null)
            }

            current.selectedEffectId != null -> {
                commitEdit(
                    TimelineOperations.deleteEffectRange(current.project, current.selectedEffectId),
                )
                _uiState.value = _uiState.value.copy(selectedEffectId = null)
            }

            current.selectedClipId != null -> {
                val updated = TimelineOperations.deleteVideoClip(
                    current.project,
                    current.selectedClipId,
                )
                commitEdit(updated)
                _uiState.value = _uiState.value.copy(
                    selectedClipId = updated.videoClips.firstOrNull()?.id,
                )
            }
        }
    }

    fun duplicateSelectedClip() {
        val clipId = _uiState.value.selectedClipId ?: return
        commitEdit(TimelineOperations.duplicateVideoClip(_uiState.value.project, clipId))
    }

    fun reorderClip(fromIndex: Int, toIndex: Int) {
        commitEdit(TimelineOperations.reorderVideoClip(_uiState.value.project, fromIndex, toIndex))
    }

    fun toggleGlobalClipMute() {
        val proj = _uiState.value.project
        commitEdit(proj.copy(clipAudioMuted = !proj.clipAudioMuted))
    }

    fun updateSelectedClipVolume(volume: Float) {
        val clipId = _uiState.value.selectedClipId ?: return
        commitEdit(
            TimelineOperations.updateVideoClip(_uiState.value.project, clipId) {
                it.copy(volume = volume.coerceIn(0f, 2f), isMuted = volume <= 0f)
            },
        )
    }

    /** Updates fade-in and fade-out durations on the selected video clip. */
    fun updateSelectedClipFade(
        fadeInMs: Long? = null,
        fadeOutMs: Long? = null,
    ) {
        val clipId = _uiState.value.selectedClipId ?: return
        commitEdit(
            TimelineOperations.updateVideoClip(_uiState.value.project, clipId) { clip ->
                clip.copy(
                    fadeInMs = (fadeInMs ?: clip.fadeInMs).coerceIn(0L, 5_000L),
                    fadeOutMs = (fadeOutMs ?: clip.fadeOutMs).coerceIn(0L, 5_000L),
                )
            },
        )
    }

    /** Moves the selected video clip one slot earlier in the timeline. */
    fun moveSelectedClipLeft() {
        val clips = _uiState.value.project.videoClips
        val idx = clips.indexOfFirst { it.id == _uiState.value.selectedClipId }
        if (idx > 0) {
            reorderClip(idx, idx - 1)
        }
    }

    /** Moves the selected video clip one slot later in the timeline. */
    fun moveSelectedClipRight() {
        val clips = _uiState.value.project.videoClips
        val idx = clips.indexOfFirst { it.id == _uiState.value.selectedClipId }
        if (idx in 0 until clips.lastIndex) {
            reorderClip(idx, idx + 1)
        }
    }

    /** Replaces the selected (or first missing) clip's source media with [item]. */
    fun replaceSelectedOrMissingClip(item: DeviceMediaItem) {
        val clips = _uiState.value.project.videoClips
        val targetId = _uiState.value.selectedClipId
            ?: clips.firstOrNull { it.isMissing }?.id
            ?: clips.firstOrNull()?.id
            ?: return
        commitEdit(
            TimelineOperations.replaceVideoClipMedia(
                state = _uiState.value.project,
                clipId = targetId,
                newUriString = item.uriString,
                newDisplayName = item.displayName,
                newKind = item.kind,
                newDurationMs = item.durationMs,
            ),
        )
    }

    /** Removes all clips whose source media files are missing from the device. */
    fun removeMissingClips() {
        val cleaned = _uiState.value.project.videoClips.filterNot { it.isMissing }
        commitEdit(_uiState.value.project.copy(videoClips = cleaned))
    }

    /** Synthesizes and adds a bundled offline sound effect at the current playhead. */
    fun addBundledSfx(sfx: BundledSfx) {
        viewModelScope.launch {
            val uri = offlineSfxLibrary.ensureUri(sfx)
            val clip = AudioClip(
                id = UUID.randomUUID().toString(),
                uriString = uri.toString(),
                title = sfx.title,
                sourceDurationMs = sfx.durationMs,
                timelineStartMs = _uiState.value.playheadMs,
            )
            commitEdit(TimelineOperations.addAudioClip(_uiState.value.project, clip))
            selectAudio(clip.id)
        }
    }

    /** Updates mask shape and blend mode on the currently selected PIP layer. */
    fun updateSelectedPipMaskAndBlend(
        maskShape: PipMaskShape? = null,
        blendMode: PipBlendMode? = null,
    ) {
        val overlayId = _uiState.value.selectedOverlayId ?: return
        commitEdit(
            TimelineOperations.updateOverlay(_uiState.value.project, overlayId) { item ->
                if (item is OverlayItem.Pip) {
                    item.copy(
                        maskShape = maskShape ?: item.maskShape,
                        blendMode = blendMode ?: item.blendMode,
                    )
                } else {
                    item
                }
            },
        )
    }

    fun updateSelectedClipSpeed(speed: Float, curve: SpeedCurvePreset = SpeedCurvePreset.NONE) {
        val clipId = _uiState.value.selectedClipId ?: return
        commitEdit(
            TimelineOperations.updateVideoClip(_uiState.value.project, clipId) {
                it.copy(speed = speed.coerceIn(0.1f, 10f), speedCurve = curve)
            },
        )
    }

    fun rotateSelectedClip() {
        val clipId = _uiState.value.selectedClipId ?: return
        commitEdit(
            TimelineOperations.updateVideoClip(_uiState.value.project, clipId) {
                it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360)
            },
        )
    }

    fun flipSelectedClipHorizontal() {
        val clipId = _uiState.value.selectedClipId ?: return
        commitEdit(
            TimelineOperations.updateVideoClip(_uiState.value.project, clipId) {
                it.copy(flipHorizontal = !it.flipHorizontal)
            },
        )
    }

    fun toggleSelectedClipReverse() {
        val clipId = _uiState.value.selectedClipId ?: return
        commitEdit(
            TimelineOperations.updateVideoClip(_uiState.value.project, clipId) {
                it.copy(isReversed = !it.isReversed)
            },
        )
    }

    fun updateSelectedClipCropZoom(zoom: Float) {
        val clipId = _uiState.value.selectedClipId ?: return
        commitEdit(
            TimelineOperations.updateVideoClip(_uiState.value.project, clipId) {
                it.copy(cropZoom = zoom.coerceIn(1f, 4f))
            },
        )
    }

    fun updateSelectedClipTransition(type: TransitionType) {
        val clipId = _uiState.value.selectedClipId ?: return
        commitEdit(
            TimelineOperations.updateVideoClip(_uiState.value.project, clipId) {
                it.copy(transitionAfter = type)
            },
        )
    }

    fun updateCanvas(
        aspectRatio: AspectRatioPreset? = null,
        fitMode: CanvasFitMode? = null,
        background: CanvasBackground? = null,
    ) {
        val current = _uiState.value.project.canvas
        val updated = current.copy(
            aspectRatio = aspectRatio ?: current.aspectRatio,
            fitMode = fitMode ?: current.fitMode,
            background = background ?: current.background,
        )
        commitEdit(_uiState.value.project.copy(canvas = updated))
    }

    fun updateGlobalFilter(preset: FilterPreset, intensity: Float) {
        commitEdit(
            _uiState.value.project.copy(
                globalFilter = FilterConfig(
                    preset = preset,
                    intensity = intensity.coerceIn(0f, 1f),
                ),
            ),
        )
    }

    fun updateGlobalAdjustments(adjustments: ColorAdjustments) {
        commitEdit(_uiState.value.project.copy(globalAdjustments = adjustments))
    }

    fun addEffect(type: VideoEffectType) {
        val effect = EffectRange(
            id = UUID.randomUUID().toString(),
            effect = type,
            category = type.category,
            startMs = _uiState.value.playheadMs,
            durationMs = 2_000L,
        )
        commitEdit(TimelineOperations.addEffectRange(_uiState.value.project, effect))
        selectEffect(effect.id)
    }

    fun addTextOverlay(
        text: String,
        font: OverlayFont,
        textColorArgb: Long,
        backgroundColorArgb: Long,
        useBackgroundPill: Boolean,
        animation: OverlayAnimation,
    ) {
        if (text.isBlank()) {
            return
        }
        val overlay = OverlayItem.Text(
            id = UUID.randomUUID().toString(),
            text = text.trim(),
            font = font,
            textColorArgb = textColorArgb,
            backgroundColorArgb = backgroundColorArgb,
            useBackgroundPill = useBackgroundPill,
            startMs = _uiState.value.playheadMs,
            animation = animation,
        )
        commitEdit(TimelineOperations.addOverlay(_uiState.value.project, overlay))
        selectOverlay(overlay.id)
    }

    fun addStickerOverlay(emojiOrLabel: String, imageUriString: String? = null) {
        val overlay = OverlayItem.Sticker(
            id = UUID.randomUUID().toString(),
            emojiOrLabel = emojiOrLabel,
            imageUriString = imageUriString,
            startMs = _uiState.value.playheadMs,
        )
        commitEdit(TimelineOperations.addOverlay(_uiState.value.project, overlay))
        selectOverlay(overlay.id)
    }

    fun addDoodleOverlay(strokes: List<DoodleStroke>) {
        if (strokes.isEmpty()) {
            return
        }
        val overlay = OverlayItem.Doodle(
            id = UUID.randomUUID().toString(),
            strokes = strokes,
            startMs = _uiState.value.playheadMs,
        )
        commitEdit(TimelineOperations.addOverlay(_uiState.value.project, overlay))
        selectOverlay(overlay.id)
    }

    fun addPipOverlay(item: DeviceMediaItem) {
        val overlay = OverlayItem.Pip(
            id = UUID.randomUUID().toString(),
            uriString = item.uriString,
            displayName = item.displayName,
            kind = item.kind,
            startMs = _uiState.value.playheadMs,
            durationMs = item.durationMs.coerceAtLeast(2_000L),
        )
        commitEdit(TimelineOperations.addOverlay(_uiState.value.project, overlay))
        selectOverlay(overlay.id)
    }

    fun addCaptionOverlay(text: String, template: CaptionTemplate) {
        if (text.isBlank()) {
            return
        }
        val overlay = OverlayItem.Caption(
            id = UUID.randomUUID().toString(),
            text = text.trim(),
            template = template,
            startMs = _uiState.value.playheadMs,
        )
        commitEdit(TimelineOperations.addOverlay(_uiState.value.project, overlay))
        selectOverlay(overlay.id)
    }

    fun removeAllCaptions() {
        val filtered = _uiState.value.project.overlays.filterNot { it is OverlayItem.Caption }
        commitEdit(_uiState.value.project.copy(overlays = filtered))
    }

    fun updateOverlayTransform(
        overlayId: String,
        offsetX: Float,
        offsetY: Float,
        scale: Float,
        rotationDegrees: Float,
    ) {
        commitEdit(
            TimelineOperations.updateOverlay(_uiState.value.project, overlayId) { item ->
                TimelineOperations.copyOverlayTransform(
                    item = item,
                    offsetX = offsetX.coerceIn(-0.9f, 0.9f),
                    offsetY = offsetY.coerceIn(-0.9f, 0.9f),
                    scale = scale.coerceIn(0.25f, 3.5f),
                    rotationDegrees = rotationDegrees,
                )
            },
        )
    }

    fun updateSelectedOverlayAnimation(animation: OverlayAnimation) {
        val overlayId = _uiState.value.selectedOverlayId ?: return
        commitEdit(
            TimelineOperations.updateOverlay(_uiState.value.project, overlayId) { item ->
                when (item) {
                    is OverlayItem.Text -> item.copy(animation = animation)
                    is OverlayItem.Sticker -> item.copy(animation = animation)
                    is OverlayItem.Doodle -> item.copy(animation = animation)
                    is OverlayItem.Pip -> item.copy(animation = animation)
                    is OverlayItem.Caption -> item.copy(animation = animation)
                }
            },
        )
    }

    fun updateSelectedPipChromaKey(config: ChromaKeyConfig) {
        val overlayId = _uiState.value.selectedOverlayId ?: return
        commitEdit(
            TimelineOperations.updateOverlay(_uiState.value.project, overlayId) { item ->
                if (item is OverlayItem.Pip) item.copy(chromaKey = config) else item
            },
        )
    }

    /** Updates independent stretch (X/Y scale), skew (X/Y shear), rotation, and opacity on PIP. */
    fun updateSelectedPipGeometry(
        scaleX: Float? = null,
        scaleY: Float? = null,
        skewX: Float? = null,
        skewY: Float? = null,
        rotationDegrees: Float? = null,
        opacity: Float? = null,
    ) {
        val overlayId = _uiState.value.selectedOverlayId ?: return
        commitEdit(
            TimelineOperations.updateOverlay(_uiState.value.project, overlayId) { item ->
                if (item is OverlayItem.Pip) {
                    item.copy(
                        scaleX = (scaleX ?: item.scaleX).coerceIn(0.25f, 3.0f),
                        scaleY = (scaleY ?: item.scaleY).coerceIn(0.25f, 3.0f),
                        skewX = (skewX ?: item.skewX).coerceIn(-0.8f, 0.8f),
                        skewY = (skewY ?: item.skewY).coerceIn(-0.8f, 0.8f),
                        rotationDegrees = rotationDegrees ?: item.rotationDegrees,
                        opacity = (opacity ?: item.opacity).coerceIn(0.1f, 1.0f),
                    )
                } else {
                    item
                }
            },
        )
    }

    /** Runs strictly on-device speech-to-text on the project's video sound and adds captions. */
    fun generateAutoCaptions(
        template: CaptionTemplate,
        languageTag: String? = null,
    ) {
        if (_uiState.value.isGeneratingCaptions) {
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isGeneratingCaptions = true,
                captionStatusMessage = "Listening to clip audio on-device…",
            )
            when (
                val result = captionGenerator.generateForProject(
                    project = _uiState.value.project,
                    languageTag = languageTag,
                )
            ) {
                is AutoCaptionResult.Success -> {
                    val existingWithoutOldCaptions = _uiState.value.project.overlays
                        .filterNot { it is OverlayItem.Caption }
                    val generated = result.segments.map { seg ->
                        OverlayItem.Caption(
                            id = UUID.randomUUID().toString(),
                            text = seg.text,
                            template = template,
                            startMs = seg.startMs,
                            durationMs = seg.durationMs,
                        )
                    }
                    commitEdit(
                        _uiState.value.project.copy(
                            overlays = existingWithoutOldCaptions + generated,
                        ),
                    )
                    _uiState.value = _uiState.value.copy(
                        isGeneratingCaptions = false,
                        captionStatusMessage = "Added ${generated.size} on-device captions.",
                    )
                }

                is AutoCaptionResult.Unavailable -> {
                    _uiState.value = _uiState.value.copy(
                        isGeneratingCaptions = false,
                        captionStatusMessage = result.reason,
                    )
                }
            }
        }
    }

    /** Moves an overlay along the timeline by [deltaMs]. */
    fun moveOverlay(overlayId: String, deltaMs: Long) {
        commitEdit(TimelineOperations.moveOverlay(_uiState.value.project, overlayId, deltaMs))
    }

    /** Shortens or lengthens an overlay from its start or end edge. */
    fun resizeOverlay(overlayId: String, deltaStartMs: Long, deltaEndMs: Long) {
        commitEdit(
            TimelineOperations.resizeOverlay(
                _uiState.value.project,
                overlayId,
                deltaStartMs,
                deltaEndMs,
            ),
        )
    }

    /** Moves an audio clip along the timeline by [deltaMs]. */
    fun moveAudio(audioId: String, deltaMs: Long) {
        commitEdit(TimelineOperations.moveAudioClip(_uiState.value.project, audioId, deltaMs))
    }

    /** Shortens or lengthens an audio clip from its start or end edge. */
    fun resizeAudio(audioId: String, deltaStartMs: Long, deltaEndMs: Long) {
        commitEdit(
            TimelineOperations.resizeAudioClip(
                _uiState.value.project,
                audioId,
                deltaStartMs,
                deltaEndMs,
            ),
        )
    }

    /** Moves a timed video effect range along the timeline by [deltaMs]. */
    fun moveEffect(effectId: String, deltaMs: Long) {
        commitEdit(TimelineOperations.moveEffectRange(_uiState.value.project, effectId, deltaMs))
    }

    /** Shortens or lengthens a timed video effect range from its start or end edge. */
    fun resizeEffect(effectId: String, deltaStartMs: Long, deltaEndMs: Long) {
        commitEdit(
            TimelineOperations.resizeEffectRange(
                _uiState.value.project,
                effectId,
                deltaStartMs,
                deltaEndMs,
            ),
        )
    }

    /** Shortens or lengthens a main video clip by dragging its left or right trim handle. */
    fun trimVideoClipByDelta(clipId: String, deltaStartMs: Long, deltaEndMs: Long) {
        val clip = _uiState.value.project.videoClips.firstOrNull { it.id == clipId } ?: return
        commitEdit(
            TimelineOperations.trimVideoClip(
                state = _uiState.value.project,
                clipId = clipId,
                newTrimStartMs = clip.trimStartMs + deltaStartMs,
                newTrimEndMs = clip.trimEndMs + deltaEndMs,
            ),
        )
    }

    fun bringSelectedOverlayToFront() {
        val overlayId = _uiState.value.selectedOverlayId ?: return
        commitEdit(TimelineOperations.bringOverlayToFront(_uiState.value.project, overlayId))
    }

    fun sendSelectedOverlayToBack() {
        val overlayId = _uiState.value.selectedOverlayId ?: return
        commitEdit(TimelineOperations.sendOverlayToBack(_uiState.value.project, overlayId))
    }

    fun toggleKeyframeAtPlayhead() {
        val overlayId = _uiState.value.selectedOverlayId ?: return
        commitEdit(
            TimelineOperations.toggleKeyframe(
                _uiState.value.project,
                overlayId,
                _uiState.value.playheadMs,
            ),
        )
    }

    fun loadDeviceAudio() {
        viewModelScope.launch {
            val items = mediaScanner.loadAudioMedia()
            _uiState.value = _uiState.value.copy(deviceAudioItems = items)
        }
    }

    fun addAudioClip(item: DeviceAudioItem) {
        val clip = AudioClip(
            id = UUID.randomUUID().toString(),
            uriString = item.uriString,
            title = item.title,
            sourceDurationMs = item.durationMs.coerceAtLeast(1_000L),
            timelineStartMs = _uiState.value.playheadMs,
        )
        commitEdit(TimelineOperations.addAudioClip(_uiState.value.project, clip))
        selectAudio(clip.id)
    }

    fun extractAudioFromVideo(videoUri: Uri) {
        viewModelScope.launch {
            val extracted = audioExtractor.extractFromVideo(videoUri) ?: return@launch
            val clip = AudioClip(
                id = UUID.randomUUID().toString(),
                uriString = Uri.fromFile(java.io.File(extracted.filePath)).toString(),
                title = "Extracted Audio",
                sourceDurationMs = extracted.durationMs,
                timelineStartMs = _uiState.value.playheadMs,
                isExtracted = true,
            )
            commitEdit(TimelineOperations.addAudioClip(_uiState.value.project, clip))
            selectAudio(clip.id)
        }
    }

    fun toggleVoiceOverRecording() {
        if (_uiState.value.isRecordingVoiceOver) {
            val recorded = voiceOverRecorder.stopRecording()
            _uiState.value = _uiState.value.copy(isRecordingVoiceOver = false)
            if (recorded != null) {
                val clip = AudioClip(
                    id = UUID.randomUUID().toString(),
                    uriString = Uri.fromFile(java.io.File(recorded.filePath)).toString(),
                    title = "Voice-over",
                    sourceDurationMs = recorded.durationMs,
                    timelineStartMs = _uiState.value.playheadMs,
                    isVoiceOver = true,
                )
                commitEdit(TimelineOperations.addAudioClip(_uiState.value.project, clip))
                selectAudio(clip.id)
            }
        } else {
            val started = voiceOverRecorder.startRecording()
            _uiState.value = _uiState.value.copy(isRecordingVoiceOver = started)
        }
    }

    fun updateExportConfig(config: ExportConfig) {
        commitEdit(_uiState.value.project.copy(exportConfig = config))
    }

    fun startExport() {
        viewModelScope.launch {
            videoExporter.export(_uiState.value.project)
        }
    }

    fun cancelExport() {
        videoExporter.cancel()
    }

    fun resetExportState() {
        videoExporter.resetState()
    }

    private fun commitEdit(updated: ProjectState) {
        val next = history.push(updated.copy(updatedAtMs = System.currentTimeMillis()))
        _uiState.value = _uiState.value.copy(
            project = next,
            canUndo = history.canUndo,
            canRedo = history.canRedo,
        )
        persist(next)
    }

    private fun persist(project: ProjectState) {
        viewModelScope.launch {
            draftRepository.saveDraft(project)
        }
    }
}
