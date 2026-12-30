package uk.heatherherbert.outofshot.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Original vector icons for Out of Shot's editor toolbar and playback controls. */
object EditorIcons {
    val Canvas: ImageVector by lazy {
        strokeIcon("Canvas") {
            moveTo(4f, 6f)
            lineTo(20f, 6f)
            lineTo(20f, 18f)
            lineTo(4f, 18f)
            close()
            moveTo(8f, 10f)
            lineTo(16f, 10f)
            lineTo(16f, 14f)
            lineTo(8f, 14f)
            close()
        }
    }

    val Audio: ImageVector by lazy {
        strokeIcon("Audio") {
            moveTo(9f, 18f)
            lineTo(9f, 6f)
            lineTo(19f, 4f)
            lineTo(19f, 16f)
            moveTo(6f, 18f)
            lineTo(9f, 18f)
            moveTo(16f, 16f)
            lineTo(19f, 16f)
        }
    }

    val Sticker: ImageVector by lazy {
        strokeIcon("Sticker") {
            moveTo(12f, 3f)
            lineTo(14.8f, 8.8f)
            lineTo(21f, 9.6f)
            lineTo(16.5f, 14f)
            lineTo(17.6f, 20.2f)
            lineTo(12f, 17.2f)
            lineTo(6.4f, 20.2f)
            lineTo(7.5f, 14f)
            lineTo(3f, 9.6f)
            lineTo(9.2f, 8.8f)
            close()
        }
    }

    val Text: ImageVector by lazy {
        strokeIcon("Text") {
            moveTo(5f, 6f)
            lineTo(19f, 6f)
            moveTo(12f, 6f)
            lineTo(12f, 19f)
            moveTo(9f, 19f)
            lineTo(15f, 19f)
        }
    }

    val Captions: ImageVector by lazy {
        strokeIcon("Captions") {
            moveTo(3f, 5f)
            lineTo(21f, 5f)
            lineTo(21f, 19f)
            lineTo(3f, 19f)
            close()
            moveTo(7f, 12f)
            lineTo(13f, 12f)
            moveTo(7f, 15f)
            lineTo(17f, 15f)
        }
    }

    val Doodle: ImageVector by lazy {
        strokeIcon("Doodle") {
            moveTo(4f, 18f)
            lineTo(9f, 13f)
            lineTo(14f, 16f)
            lineTo(20f, 6f)
        }
    }

    val Effect: ImageVector by lazy {
        strokeIcon("Effect") {
            moveTo(12f, 3f)
            lineTo(12f, 7f)
            moveTo(12f, 17f)
            lineTo(12f, 21f)
            moveTo(3f, 12f)
            lineTo(7f, 12f)
            moveTo(17f, 12f)
            lineTo(21f, 12f)
            moveTo(6f, 6f)
            lineTo(9f, 9f)
            moveTo(15f, 15f)
            lineTo(18f, 18f)
            moveTo(18f, 6f)
            lineTo(15f, 9f)
            moveTo(9f, 15f)
            lineTo(6f, 18f)
        }
    }

    val Filter: ImageVector by lazy {
        strokeIcon("Filter") {
            moveTo(12f, 4f)
            lineTo(17f, 11f)
            lineTo(7f, 11f)
            close()
            moveTo(5f, 15f)
            lineTo(11f, 15f)
            lineTo(8f, 20f)
            close()
            moveTo(13f, 15f)
            lineTo(19f, 15f)
            lineTo(16f, 20f)
            close()
        }
    }

    val Adjust: ImageVector by lazy {
        strokeIcon("Adjust") {
            moveTo(4f, 7f)
            lineTo(20f, 7f)
            moveTo(9f, 5f)
            lineTo(9f, 9f)
            moveTo(4f, 12f)
            lineTo(20f, 12f)
            moveTo(15f, 10f)
            lineTo(15f, 14f)
            moveTo(4f, 17f)
            lineTo(20f, 17f)
            moveTo(11f, 15f)
            lineTo(11f, 19f)
        }
    }

    val Pip: ImageVector by lazy {
        strokeIcon("Pip") {
            moveTo(3f, 5f)
            lineTo(21f, 5f)
            lineTo(21f, 19f)
            lineTo(3f, 19f)
            close()
            moveTo(12f, 11f)
            lineTo(19f, 11f)
            lineTo(19f, 17f)
            lineTo(12f, 17f)
            close()
        }
    }

    val Split: ImageVector by lazy {
        strokeIcon("Split") {
            moveTo(12f, 4f)
            lineTo(12f, 20f)
            moveTo(4f, 8f)
            lineTo(8f, 12f)
            lineTo(4f, 16f)
            moveTo(20f, 8f)
            lineTo(16f, 12f)
            lineTo(20f, 16f)
        }
    }

    val Delete: ImageVector by lazy {
        strokeIcon("Delete") {
            moveTo(5f, 7f)
            lineTo(19f, 7f)
            moveTo(9f, 4f)
            lineTo(15f, 4f)
            moveTo(7f, 7f)
            lineTo(8f, 20f)
            lineTo(16f, 20f)
            lineTo(17f, 7f)
            moveTo(10f, 11f)
            lineTo(10f, 16f)
            moveTo(14f, 11f)
            lineTo(14f, 16f)
        }
    }

    val Volume: ImageVector by lazy {
        strokeIcon("Volume") {
            moveTo(4f, 9f)
            lineTo(8f, 9f)
            lineTo(13f, 5f)
            lineTo(13f, 19f)
            lineTo(8f, 15f)
            lineTo(4f, 15f)
            close()
            moveTo(16f, 9f)
            lineTo(18f, 12f)
            lineTo(16f, 15f)
            moveTo(19f, 7f)
            lineTo(21f, 12f)
            lineTo(19f, 17f)
        }
    }

    val Speed: ImageVector by lazy {
        strokeIcon("Speed") {
            moveTo(4f, 16f)
            lineTo(6f, 9f)
            lineTo(12f, 6f)
            lineTo(18f, 9f)
            lineTo(20f, 16f)
            moveTo(12f, 16f)
            lineTo(16f, 10f)
        }
    }

    val Crop: ImageVector by lazy {
        strokeIcon("Crop") {
            moveTo(7f, 3f)
            lineTo(7f, 17f)
            lineTo(21f, 17f)
            moveTo(3f, 7f)
            lineTo(17f, 7f)
            lineTo(17f, 21f)
        }
    }

    val Rotate: ImageVector by lazy {
        strokeIcon("Rotate") {
            moveTo(19f, 7f)
            lineTo(14f, 4f)
            lineTo(14f, 10f)
            close()
            moveTo(14f, 7f)
            lineTo(8f, 7f)
            lineTo(5f, 11f)
            lineTo(6f, 16f)
            lineTo(11f, 19f)
            lineTo(17f, 18f)
            lineTo(19f, 14f)
        }
    }

    val Flip: ImageVector by lazy {
        strokeIcon("Flip") {
            moveTo(12f, 4f)
            lineTo(12f, 20f)
            moveTo(4f, 17f)
            lineTo(9f, 7f)
            lineTo(9f, 17f)
            close()
            moveTo(20f, 17f)
            lineTo(15f, 7f)
            lineTo(15f, 17f)
            close()
        }
    }

    val Reverse: ImageVector by lazy {
        strokeIcon("Reverse") {
            moveTo(11f, 6f)
            lineTo(5f, 12f)
            lineTo(11f, 18f)
            close()
            moveTo(19f, 6f)
            lineTo(13f, 12f)
            lineTo(19f, 18f)
            close()
        }
    }

    val Transition: ImageVector by lazy {
        strokeIcon("Transition") {
            moveTo(4f, 6f)
            lineTo(10f, 12f)
            lineTo(4f, 18f)
            close()
            moveTo(20f, 6f)
            lineTo(14f, 12f)
            lineTo(20f, 18f)
            close()
        }
    }

    val Animation: ImageVector by lazy {
        strokeIcon("Animation") {
            moveTo(4f, 16f)
            lineTo(10f, 16f)
            lineTo(10f, 10f)
            lineTo(4f, 10f)
            close()
            moveTo(12f, 8f)
            lineTo(20f, 8f)
            lineTo(20f, 16f)
            moveTo(15f, 5f)
            lineTo(20f, 8f)
        }
    }

    val Duplicate: ImageVector by lazy {
        strokeIcon("Duplicate") {
            moveTo(8f, 8f)
            lineTo(19f, 8f)
            lineTo(19f, 19f)
            lineTo(8f, 19f)
            close()
            moveTo(5f, 15f)
            lineTo(5f, 5f)
            lineTo(15f, 5f)
        }
    }

    val ChromaKey: ImageVector by lazy {
        strokeIcon("ChromaKey") {
            moveTo(4f, 5f)
            lineTo(20f, 5f)
            lineTo(20f, 19f)
            lineTo(4f, 19f)
            close()
            moveTo(12f, 8f)
            lineTo(15f, 14f)
            lineTo(9f, 14f)
            close()
        }
    }

    val LayerFront: ImageVector by lazy {
        strokeIcon("LayerFront") {
            moveTo(12f, 5f)
            lineTo(20f, 9f)
            lineTo(12f, 13f)
            lineTo(4f, 9f)
            close()
            moveTo(6f, 15f)
            lineTo(12f, 18f)
            lineTo(18f, 15f)
        }
    }

    val LayerBack: ImageVector by lazy {
        strokeIcon("LayerBack") {
            moveTo(6f, 9f)
            lineTo(12f, 6f)
            lineTo(18f, 9f)
            moveTo(12f, 11f)
            lineTo(20f, 15f)
            lineTo(12f, 19f)
            lineTo(4f, 15f)
            close()
        }
    }

    val Undo: ImageVector by lazy {
        strokeIcon("Undo") {
            moveTo(9f, 7f)
            lineTo(4f, 11f)
            lineTo(9f, 15f)
            moveTo(5f, 11f)
            lineTo(16f, 11f)
            lineTo(19f, 14f)
            lineTo(19f, 18f)
        }
    }

    val Redo: ImageVector by lazy {
        strokeIcon("Redo") {
            moveTo(15f, 7f)
            lineTo(20f, 11f)
            lineTo(15f, 15f)
            moveTo(19f, 11f)
            lineTo(8f, 11f)
            lineTo(5f, 14f)
            lineTo(5f, 18f)
        }
    }

    val Pause: ImageVector by lazy {
        strokeIcon("Pause") {
            moveTo(8f, 5f)
            lineTo(8f, 19f)
            moveTo(16f, 5f)
            lineTo(16f, 19f)
        }
    }

    val Keyframe: ImageVector by lazy {
        strokeIcon("Keyframe") {
            moveTo(12f, 4f)
            lineTo(20f, 12f)
            lineTo(12f, 20f)
            lineTo(4f, 12f)
            close()
        }
    }

    val Fullscreen: ImageVector by lazy {
        strokeIcon("Fullscreen") {
            moveTo(4f, 9f)
            lineTo(4f, 4f)
            lineTo(9f, 4f)
            moveTo(15f, 4f)
            lineTo(20f, 4f)
            lineTo(20f, 9f)
            moveTo(20f, 15f)
            lineTo(20f, 20f)
            lineTo(15f, 20f)
            moveTo(9f, 20f)
            lineTo(4f, 20f)
            lineTo(4f, 15f)
        }
    }

    private fun strokeIcon(name: String, buildPath: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = buildPath,
            )
        }.build()
}
