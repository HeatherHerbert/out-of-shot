package uk.heatherherbert.outofshot.data.repository

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.FileNotFoundException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import uk.heatherherbert.outofshot.data.db.DraftDao
import uk.heatherherbert.outofshot.data.db.DraftEntity
import uk.heatherherbert.outofshot.domain.editor.TimelineOperations
import uk.heatherherbert.outofshot.domain.model.MediaKind
import uk.heatherherbert.outofshot.domain.model.ProjectState
import uk.heatherherbert.outofshot.domain.serialization.ProjectDecodeResult
import uk.heatherherbert.outofshot.domain.serialization.ProjectSerializer
import uk.heatherherbert.outofshot.util.AppLogger

/** Lightweight draft summary displayed on the Home screen. */
data class DraftSummary(
    val id: String,
    val title: String,
    val updatedAtMs: Long,
    val durationMs: Long,
    val clipCount: Int,
    val thumbnailUri: String?,
    val hasMissingMedia: Boolean,
)

/** Repository for autosaving, loading, duplicating, renaming, and deleting drafts. */
@Singleton
class DraftRepository @Inject constructor(
    private val draftDao: DraftDao,
    @ApplicationContext private val context: Context,
    private val ioDispatcher: CoroutineDispatcher,
) {
    /** Streams draft summaries ordered by most recently edited. */
    fun observeDrafts(): Flow<List<DraftSummary>> = draftDao.observeAll().map { entities ->
        entities.map { entity ->
            DraftSummary(
                id = entity.id,
                title = entity.title,
                updatedAtMs = entity.updatedAtMs,
                durationMs = entity.durationMs,
                clipCount = entity.clipCount,
                thumbnailUri = entity.thumbnailUri,
                hasMissingMedia = entity.hasMissingMedia,
            )
        }
    }

    /** Loads a draft by [id], marking any source media URIs that can no longer be opened. */
    suspend fun loadDraft(id: String): ProjectState? = withContext(ioDispatcher) {
        val entity = draftDao.getById(id) ?: return@withContext null
        when (val result = ProjectSerializer.decode(entity.payloadJson)) {
            is ProjectDecodeResult.Success -> {
                val checkedClips = result.state.videoClips.map { clip ->
                    if (clip.kind == MediaKind.BLANK) {
                        clip.copy(isMissing = false)
                    } else {
                        clip.copy(isMissing = !isUriReadable(clip.uriString))
                    }
                }
                result.state.copy(videoClips = checkedClips)
            }
            is ProjectDecodeResult.Failure -> {
                AppLogger.e("Failed to decode draft JSON.")
                null
            }
        }
    }

    /** Persists [state] immediately for autosave and crash recovery. */
    suspend fun saveDraft(state: ProjectState) = withContext(ioDispatcher) {
        val now = System.currentTimeMillis()
        val updated = state.copy(updatedAtMs = now)
        val firstMediaUri = updated.videoClips.firstOrNull { it.kind != MediaKind.BLANK }?.uriString
        val hasMissing = updated.videoClips.any { it.isMissing }
        val entity = DraftEntity(
            id = updated.id,
            title = updated.title,
            updatedAtMs = now,
            createdAtMs = updated.createdAtMs,
            durationMs = TimelineOperations.totalDurationMs(updated),
            clipCount = updated.videoClips.size,
            thumbnailUri = firstMediaUri,
            hasMissingMedia = hasMissing,
            payloadJson = ProjectSerializer.encode(updated),
        )
        draftDao.upsert(entity)
    }

    /** Renames the draft matching [id] to [newTitle]. */
    suspend fun renameDraft(
        id: String,
        newTitle: String,
    ) = withContext(ioDispatcher) {
        val existing = loadDraft(id) ?: return@withContext
        val trimmed = newTitle.trim().ifEmpty { existing.title }
        saveDraft(existing.copy(title = trimmed))
    }

    /** Creates an independent copy of the draft matching [id]. */
    suspend fun duplicateDraft(id: String): String? = withContext(ioDispatcher) {
        val existing = loadDraft(id) ?: return@withContext null
        val now = System.currentTimeMillis()
        val newId = UUID.randomUUID().toString()
        val copy = existing.copy(
            id = newId,
            title = "${existing.title} copy",
            createdAtMs = now,
            updatedAtMs = now,
        )
        saveDraft(copy)
        newId
    }

    /** Removes the draft matching [id] without touching original device media files. */
    suspend fun deleteDraft(id: String) = withContext(ioDispatcher) {
        draftDao.deleteById(id)
    }

    private fun isUriReadable(uriString: String): Boolean {
        if (uriString.isBlank()) {
            return false
        }
        return try {
            val uri = Uri.parse(uriString)
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        } catch (e: FileNotFoundException) {
            false
        } catch (e: SecurityException) {
            false
        } catch (e: IllegalArgumentException) {
            false
        }
    }
}
