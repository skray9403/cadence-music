package com.cadence.music.appleui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Tight-bounds custom Apple Music vector glyphs so declared dp sizes equal actual visual ink
 * (fixing Material icon internal padding that made Play/Rewind/Forward render at half weight).
 */
object AppleVectorIcons {
    val Play: ImageVector by lazy {
        ImageVector.Builder(
            name = "ApplePlay",
            defaultWidth = 39.dp,
            defaultHeight = 39.dp,
            viewportWidth = 36f,
            viewportHeight = 36f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(6.5f, 3.2f)
                curveTo(6.5f, 1.3f, 8.6f, 0.2f, 10.2f, 1.2f)
                lineTo(32.5f, 15.8f)
                curveTo(34.0f, 16.8f, 34.0f, 19.2f, 32.5f, 20.2f)
                lineTo(10.2f, 34.8f)
                curveTo(8.6f, 35.8f, 6.5f, 34.7f, 6.5f, 32.8f)
                close()
            }
        }.build()
    }

    val Pause: ImageVector by lazy {
        ImageVector.Builder(
            name = "ApplePause",
            defaultWidth = 39.dp,
            defaultHeight = 39.dp,
            viewportWidth = 36f,
            viewportHeight = 36f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                // Left rounded bar
                moveTo(7.5f, 3.0f)
                horizontalLineTo(12.5f)
                curveTo(14.1f, 3.0f, 15.0f, 3.9f, 15.0f, 5.5f)
                verticalLineTo(30.5f)
                curveTo(15.0f, 32.1f, 14.1f, 33.0f, 12.5f, 33.0f)
                horizontalLineTo(7.5f)
                curveTo(5.9f, 33.0f, 5.0f, 32.1f, 5.0f, 30.5f)
                verticalLineTo(5.5f)
                curveTo(5.0f, 3.9f, 5.9f, 3.0f, 7.5f, 3.0f)
                close()
                // Right rounded bar
                moveTo(23.5f, 3.0f)
                horizontalLineTo(28.5f)
                curveTo(30.1f, 3.0f, 31.0f, 3.9f, 31.0f, 5.5f)
                verticalLineTo(30.5f)
                curveTo(31.0f, 32.1f, 30.1f, 33.0f, 28.5f, 33.0f)
                horizontalLineTo(23.5f)
                curveTo(21.9f, 33.0f, 21.0f, 32.1f, 21.0f, 30.5f)
                verticalLineTo(5.5f)
                curveTo(21.0f, 3.9f, 21.9f, 3.0f, 23.5f, 3.0f)
                close()
            }
        }.build()
    }

    val Forward: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleForward",
            defaultWidth = 45.dp,
            defaultHeight = 25.dp,
            viewportWidth = 45f,
            viewportHeight = 25f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                // Left triangle
                moveTo(1.5f, 3.0f)
                curveTo(1.5f, 1.5f, 3.1f, 0.6f, 4.4f, 1.4f)
                lineTo(21.2f, 11.1f)
                curveTo(22.4f, 11.8f, 22.4f, 13.2f, 21.2f, 13.9f)
                lineTo(4.4f, 23.6f)
                curveTo(3.1f, 24.4f, 1.5f, 23.5f, 1.5f, 22.0f)
                close()
                // Right triangle
                moveTo(22.8f, 3.0f)
                curveTo(22.8f, 1.5f, 24.4f, 0.6f, 25.7f, 1.4f)
                lineTo(42.5f, 11.1f)
                curveTo(43.7f, 11.8f, 43.7f, 13.2f, 42.5f, 13.9f)
                lineTo(25.7f, 23.6f)
                curveTo(24.4f, 24.4f, 22.8f, 23.5f, 22.8f, 22.0f)
                close()
            }
        }.build()
    }

    val Rewind: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleRewind",
            defaultWidth = 45.dp,
            defaultHeight = 25.dp,
            viewportWidth = 45f,
            viewportHeight = 25f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                // Right triangle pointing left
                moveTo(43.5f, 3.0f)
                curveTo(43.5f, 1.5f, 41.9f, 0.6f, 40.6f, 1.4f)
                lineTo(23.8f, 11.1f)
                curveTo(22.6f, 11.8f, 22.6f, 13.2f, 23.8f, 13.9f)
                lineTo(40.6f, 23.6f)
                curveTo(41.9f, 24.4f, 43.5f, 23.5f, 43.5f, 22.0f)
                close()
                // Left triangle pointing left
                moveTo(22.2f, 3.0f)
                curveTo(22.2f, 1.5f, 20.6f, 0.6f, 19.3f, 1.4f)
                lineTo(2.5f, 11.1f)
                curveTo(1.3f, 11.8f, 1.3f, 13.2f, 2.5f, 13.9f)
                lineTo(19.3f, 23.6f)
                curveTo(20.6f, 24.4f, 22.2f, 23.5f, 22.2f, 22.0f)
                close()
            }
        }.build()
    }

    val LyricsBubble: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleLyricsBubble",
            defaultWidth = 22.dp,
            defaultHeight = 22.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Rounded speech bubble outline with two quotation marks inside (matches 1000145678.png)
            path(
                fill = SolidColor(Color.White),
                pathFillType = PathFillType.EvenOdd
            ) {
                // Outer bubble
                moveTo(5f, 3f)
                horizontalLineTo(19f)
                curveTo(20.66f, 3f, 22f, 4.34f, 22f, 6f)
                verticalLineTo(15f)
                curveTo(22f, 16.66f, 20.66f, 18f, 19f, 18f)
                horizontalLineTo(11.5f)
                lineTo(7.2f, 21.4f)
                curveTo(6.6f, 21.9f, 5.7f, 21.5f, 5.7f, 20.7f)
                verticalLineTo(18f)
                horizontalLineTo(5f)
                curveTo(3.34f, 18f, 2f, 16.66f, 2f, 15f)
                verticalLineTo(6f)
                curveTo(2f, 4.34f, 3.34f, 3f, 5f, 3f)
                close()
                // Inner cutout
                moveTo(5.2f, 5.2f)
                curveTo(4.65f, 5.2f, 4.2f, 5.65f, 4.2f, 6.2f)
                verticalLineTo(14.8f)
                curveTo(4.2f, 15.35f, 4.65f, 15.8f, 5.2f, 15.8f)
                horizontalLineTo(7.8f)
                verticalLineTo(18.2f)
                lineTo(10.8f, 15.8f)
                horizontalLineTo(18.8f)
                curveTo(19.35f, 15.8f, 19.8f, 15.35f, 19.8f, 14.8f)
                verticalLineTo(6.2f)
                curveTo(19.8f, 5.65f, 19.35f, 5.2f, 18.8f, 5.2f)
                close()
            }
            // Quote dots inside
            path(fill = SolidColor(Color.White)) {
                moveTo(8.0f, 8.2f)
                horizontalLineTo(10.6f)
                verticalLineTo(10.9f)
                curveTo(10.6f, 12.1f, 9.8f, 12.9f, 8.6f, 13.1f)
                lineTo(8.2f, 12.2f)
                curveTo(8.9f, 12.0f, 9.3f, 11.6f, 9.3f, 11.0f)
                horizontalLineTo(8.0f)
                close()
                moveTo(13.2f, 8.2f)
                horizontalLineTo(15.8f)
                verticalLineTo(10.9f)
                curveTo(15.8f, 12.1f, 15.0f, 12.9f, 13.8f, 13.1f)
                lineTo(13.4f, 12.2f)
                curveTo(14.1f, 12.0f, 14.5f, 11.6f, 14.5f, 11.0f)
                horizontalLineTo(13.2f)
                close()
            }
        }.build()
    }

    val MoreVert: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleMoreVert",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Top dot (cx=12, cy=6, r=2)
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 4f)
                curveTo(13.1f, 4f, 14f, 4.9f, 14f, 6f)
                curveTo(14f, 7.1f, 13.1f, 8f, 12f, 8f)
                curveTo(10.9f, 8f, 10f, 7.1f, 10f, 6f)
                curveTo(10f, 4.9f, 10.9f, 4f, 12f, 4f)
                close()
            }
            // Middle dot (cx=12, cy=12, r=2)
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 10f)
                curveTo(13.1f, 10f, 14f, 10.9f, 14f, 12f)
                curveTo(14f, 13.1f, 13.1f, 14f, 12f, 14f)
                curveTo(10.9f, 14f, 10f, 13.1f, 10f, 12f)
                curveTo(10f, 10.9f, 10.9f, 10f, 12f, 10f)
                close()
            }
            // Bottom dot (cx=12, cy=18, r=2)
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 16f)
                curveTo(13.1f, 16f, 14f, 16.9f, 14f, 18f)
                curveTo(14f, 19.1f, 13.1f, 20f, 12f, 20f)
                curveTo(10.9f, 20f, 10f, 19.1f, 10f, 18f)
                curveTo(10f, 16.9f, 10.9f, 16f, 12f, 16f)
                close()
            }
        }.build()
    }

    val Cast: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleCast",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                // Outer screen frame (Material Cast 24x24)
                moveTo(21f, 3f)
                lineTo(3f, 3f)
                curveTo(1.9f, 3f, 1f, 3.9f, 1f, 5f)
                lineTo(1f, 8f)
                lineTo(3f, 8f)
                lineTo(3f, 5f)
                lineTo(21f, 5f)
                lineTo(21f, 19f)
                lineTo(14f, 19f)
                lineTo(14f, 21f)
                lineTo(21f, 21f)
                curveTo(22.1f, 21f, 23f, 20.1f, 23f, 19f)
                lineTo(23f, 5f)
                curveTo(23f, 3.9f, 22.1f, 3f, 21f, 3f)
                close()
                // Inner corner dot
                moveTo(1f, 18f)
                lineTo(1f, 21f)
                lineTo(4f, 21f)
                curveTo(4f, 19.34f, 2.66f, 18f, 1f, 18f)
                close()
                // Middle wave
                moveTo(1f, 14f)
                lineTo(1f, 16f)
                curveTo(3.76f, 16f, 6f, 18.24f, 6f, 21f)
                lineTo(8f, 21f)
                curveTo(8f, 17.13f, 4.87f, 14f, 1f, 14f)
                close()
                // Outer wave
                moveTo(1f, 10f)
                lineTo(1f, 12f)
                curveTo(5.97f, 12f, 10f, 16.03f, 10f, 21f)
                lineTo(12f, 21f)
                curveTo(12f, 14.92f, 7.07f, 10f, 1f, 10f)
                close()
            }
        }.build()
    }

    /** Apple Music iconic triple-wave Lossless badge glyph. */
    val LosslessWave: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleLosslessWave",
            defaultWidth = 18.dp,
            defaultHeight = 12.dp,
            viewportWidth = 24f,
            viewportHeight = 16f,
        ).apply {
            // Top tilted wave
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(2.0f, 6.2f)
                curveTo(5.6f, 2.0f, 9.2f, 2.0f, 12.0f, 4.8f)
                curveTo(14.8f, 7.6f, 18.4f, 7.6f, 22.0f, 3.4f)
            }
            // Middle tilted wave
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(2.0f, 9.6f)
                curveTo(5.6f, 5.4f, 9.2f, 5.4f, 12.0f, 8.2f)
                curveTo(14.8f, 11.0f, 18.4f, 11.0f, 22.0f, 6.8f)
            }
            // Bottom tilted wave
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(2.0f, 13.0f)
                curveTo(5.6f, 8.8f, 9.2f, 8.8f, 12.0f, 11.6f)
                curveTo(14.8f, 14.4f, 18.4f, 14.4f, 22.0f, 10.2f)
            }
        }.build()
    }
}
