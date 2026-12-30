package uk.heatherherbert.outofshot.domain.serialization

import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import uk.heatherherbert.outofshot.domain.model.CURRENT_SCHEMA_VERSION
import uk.heatherherbert.outofshot.domain.model.ProjectState

/** Result returned when decoding a persisted project JSON payload. */
sealed interface ProjectDecodeResult {
    data class Success(
        val state: ProjectState,
    ) : ProjectDecodeResult

    data class Failure(
        val reason: String,
    ) : ProjectDecodeResult
}

/**
 * Serializes and deserializes [ProjectState] JSON with explicit schema version checks.
 */
object ProjectSerializer {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "kind_type"
    }

    /** Encodes [state] into a versioned JSON string. */
    fun encode(state: ProjectState): String = json.encodeToString(
        state.copy(schemaVersion = CURRENT_SCHEMA_VERSION),
    )

    /** Decodes [payload], migrating older schema versions where supported. */
    fun decode(payload: String): ProjectDecodeResult = try {
        val root = json.parseToJsonElement(payload).jsonObject
        val schemaVersion = root["schemaVersion"]?.jsonPrimitive?.intOrNull ?: 1
        if (schemaVersion > CURRENT_SCHEMA_VERSION) {
            ProjectDecodeResult.Failure(
                "Project schema v$schemaVersion is newer than supported v$CURRENT_SCHEMA_VERSION.",
            )
        } else {
            val decoded = json.decodeFromString<ProjectState>(payload)
            ProjectDecodeResult.Success(decoded.copy(schemaVersion = CURRENT_SCHEMA_VERSION))
        }
    } catch (e: SerializationException) {
        ProjectDecodeResult.Failure(e.message ?: "Unable to parse project data.")
    } catch (e: IllegalArgumentException) {
        ProjectDecodeResult.Failure(e.message ?: "Invalid project JSON structure.")
    }
}
