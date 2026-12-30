package uk.heatherherbert.outofshot.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Room entity storing a single autosaved draft project. */
@Entity(tableName = "drafts")
data class DraftEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val updatedAtMs: Long,
    val createdAtMs: Long,
    val durationMs: Long,
    val clipCount: Int,
    val thumbnailUri: String?,
    val hasMissingMedia: Boolean,
    val payloadJson: String,
)
