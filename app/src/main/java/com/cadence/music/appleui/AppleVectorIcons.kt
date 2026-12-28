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
 * (covering Now Playing transport/modes, bottom tab bar icons, detail top chrome, and Library rows).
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
                moveTo(1.5f, 3.0f)
                curveTo(1.5f, 1.5f, 3.1f, 0.6f, 4.4f, 1.4f)
                lineTo(21.2f, 11.1f)
                curveTo(22.4f, 11.8f, 22.4f, 13.2f, 21.2f, 13.9f)
                lineTo(4.4f, 23.6f)
                curveTo(3.1f, 24.4f, 1.5f, 23.5f, 1.5f, 22.0f)
                close()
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
                moveTo(43.5f, 3.0f)
                curveTo(43.5f, 1.5f, 41.9f, 0.6f, 40.6f, 1.4f)
                lineTo(23.8f, 11.1f)
                curveTo(22.6f, 11.8f, 22.6f, 13.2f, 23.8f, 13.9f)
                lineTo(40.6f, 23.6f)
                curveTo(41.9f, 24.4f, 43.5f, 23.5f, 43.5f, 22.0f)
                close()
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
            path(
                fill = SolidColor(Color.White),
                pathFillType = PathFillType.EvenOdd
            ) {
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
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 4f)
                curveTo(13.1f, 4f, 14f, 4.9f, 14f, 6f)
                curveTo(14f, 7.1f, 13.1f, 8f, 12f, 8f)
                curveTo(10.9f, 8f, 10f, 7.1f, 10f, 6f)
                curveTo(10f, 4.9f, 10.9f, 4f, 12f, 4f)
                close()
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 10f)
                curveTo(13.1f, 10f, 14f, 10.9f, 14f, 12f)
                curveTo(14f, 13.1f, 13.1f, 14f, 12f, 14f)
                curveTo(10.9f, 14f, 10f, 13.1f, 10f, 12f)
                curveTo(10f, 10.9f, 10.9f, 10f, 12f, 10f)
                close()
            }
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
                moveTo(1f, 18f)
                lineTo(1f, 21f)
                lineTo(4f, 21f)
                curveTo(4f, 19.34f, 2.66f, 18f, 1f, 18f)
                close()
                moveTo(1f, 14f)
                lineTo(1f, 16f)
                curveTo(3.76f, 16f, 6f, 18.24f, 6f, 21f)
                lineTo(8f, 21f)
                curveTo(8f, 17.13f, 4.87f, 14f, 1f, 14f)
                close()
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

    // -------------------------------------------------------------------------
    // Bottom Tab Bar Icons (1:1 Apple Music Android glyphs)
    // -------------------------------------------------------------------------

    /** Filled house silhouette with rounded roof peak and doorway cutout. */
    val HomeTab: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleHomeTab",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.White),
                pathFillType = PathFillType.EvenOdd,
            ) {
                // Outer house silhouette
                moveTo(10.8f, 3.0f)
                curveTo(11.5f, 2.4f, 12.5f, 2.4f, 13.2f, 3.0f)
                lineTo(20.6f, 9.2f)
                curveTo(21.1f, 9.6f, 21.4f, 10.2f, 21.4f, 10.9f)
                verticalLineTo(19.0f)
                curveTo(21.4f, 20.2f, 20.4f, 21.2f, 19.2f, 21.2f)
                horizontalLineTo(4.8f)
                curveTo(3.6f, 21.2f, 2.6f, 20.2f, 2.6f, 19.0f)
                verticalLineTo(10.9f)
                curveTo(2.6f, 10.2f, 2.9f, 9.6f, 3.4f, 9.2f)
                close()
                // Doorway cutout
                moveTo(9.8f, 21.2f)
                verticalLineTo(15.2f)
                curveTo(9.8f, 14.2f, 10.6f, 13.4f, 11.6f, 13.4f)
                horizontalLineTo(12.4f)
                curveTo(13.4f, 13.4f, 14.2f, 14.2f, 14.2f, 15.2f)
                verticalLineTo(21.2f)
                close()
            }
        }.build()
    }

    /** 2x2 rounded-square grid (Apple Music "New" tab icon). */
    val NewTab: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleNewTab",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            fun addRoundedSquare(left: Float, top: Float, size: Float = 8.4f, r: Float = 2.1f) {
                val right = left + size
                val bottom = top + size
                path(fill = SolidColor(Color.White)) {
                    moveTo(left + r, top)
                    horizontalLineTo(right - r)
                    curveTo(right, top, right, top + r, right, top + r)
                    verticalLineTo(bottom - r)
                    curveTo(right, bottom, right - r, bottom, right - r, bottom)
                    horizontalLineTo(left + r)
                    curveTo(left, bottom, left, bottom - r, left, bottom - r)
                    verticalLineTo(top + r)
                    curveTo(left, top, left + r, top, left + r, top)
                    close()
                }
            }
            addRoundedSquare(2.4f, 2.4f)
            addRoundedSquare(13.2f, 2.4f)
            addRoundedSquare(2.4f, 13.2f)
            addRoundedSquare(13.2f, 13.2f)
        }.build()
    }

    /** Concentric radio broadcast waves + center dot + tiny stem. */
    val RadioTab: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleRadioTab",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Center dot
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 9.9f)
                curveTo(13.16f, 9.9f, 14.1f, 10.84f, 14.1f, 12f)
                curveTo(14.1f, 13.16f, 13.16f, 14.1f, 12f, 14.1f)
                curveTo(10.84f, 14.1f, 9.9f, 13.16f, 9.9f, 12f)
                curveTo(9.9f, 10.84f, 10.84f, 9.9f, 12f, 9.9f)
                close()
            }
            // Inner left arc
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(8.5f, 8.5f)
                curveTo(6.6f, 10.4f, 6.6f, 13.6f, 8.5f, 15.5f)
            }
            // Inner right arc
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(15.5f, 8.5f)
                curveTo(17.4f, 10.4f, 17.4f, 13.6f, 15.5f, 15.5f)
            }
            // Outer left arc
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(5.6f, 5.6f)
                curveTo(2.2f, 9.1f, 2.2f, 14.9f, 5.6f, 18.4f)
            }
            // Outer right arc
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(18.4f, 5.6f)
                curveTo(21.8f, 9.1f, 21.8f, 14.9f, 18.4f, 18.4f)
            }
            // Center vertical stem
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 14.3f)
                verticalLineTo(20.2f)
            }
        }.build()
    }

    /** Apple Music stacked-albums / music-box Library icon. */
    val LibraryTab: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleLibraryTab",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Top shelf bar
            path(fill = SolidColor(Color.White)) {
                moveTo(8.0f, 2.4f)
                horizontalLineTo(16.0f)
                curveTo(16.5f, 2.4f, 16.9f, 2.8f, 16.9f, 3.3f)
                curveTo(16.9f, 3.8f, 16.5f, 4.2f, 16.0f, 4.2f)
                horizontalLineTo(8.0f)
                curveTo(7.5f, 4.2f, 7.1f, 3.8f, 7.1f, 3.3f)
                curveTo(7.1f, 2.8f, 7.5f, 2.4f, 8.0f, 2.4f)
                close()
            }
            // Middle shelf bar
            path(fill = SolidColor(Color.White)) {
                moveTo(6.0f, 5.2f)
                horizontalLineTo(18.0f)
                curveTo(18.5f, 5.2f, 18.9f, 5.6f, 18.9f, 6.1f)
                curveTo(18.9f, 6.6f, 18.5f, 7.0f, 18.0f, 7.0f)
                horizontalLineTo(6.0f)
                curveTo(5.5f, 7.0f, 5.1f, 6.6f, 5.1f, 6.1f)
                curveTo(5.1f, 5.6f, 5.5f, 5.2f, 6.0f, 5.2f)
                close()
            }
            // Main album box with eighth-note cutout
            path(
                fill = SolidColor(Color.White),
                pathFillType = PathFillType.EvenOdd,
            ) {
                // Outer rounded box
                moveTo(6.0f, 8.2f)
                horizontalLineTo(18.0f)
                curveTo(19.3f, 8.2f, 20.4f, 9.3f, 20.4f, 10.6f)
                verticalLineTo(19.0f)
                curveTo(20.4f, 20.3f, 19.3f, 21.4f, 18.0f, 21.4f)
                horizontalLineTo(6.0f)
                curveTo(4.7f, 21.4f, 3.6f, 20.3f, 3.6f, 19.0f)
                verticalLineTo(10.6f)
                curveTo(3.6f, 9.3f, 4.7f, 8.2f, 6.0f, 8.2f)
                close()
                // Inner eighth-note cutout
                moveTo(12.2f, 10.6f)
                lineTo(15.6f, 11.5f)
                verticalLineTo(13.2f)
                lineTo(13.5f, 12.6f)
                verticalLineTo(17.1f)
                curveTo(13.5f, 18.3f, 12.5f, 19.2f, 11.2f, 19.2f)
                curveTo(10.0f, 19.2f, 9.1f, 18.4f, 9.1f, 17.3f)
                curveTo(9.1f, 16.2f, 10.0f, 15.4f, 11.2f, 15.4f)
                curveTo(11.6f, 15.4f, 11.9f, 15.5f, 12.2f, 15.6f)
                close()
            }
        }.build()
    }

    /** Crisp uniform-stroke magnifying glass. */
    val SearchTab: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleSearchTab",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(10.6f, 3.8f)
                curveTo(14.36f, 3.8f, 17.4f, 6.84f, 17.4f, 10.6f)
                curveTo(17.4f, 14.36f, 14.36f, 17.4f, 10.6f, 17.4f)
                curveTo(6.84f, 17.4f, 3.8f, 14.36f, 3.8f, 10.6f)
                curveTo(3.8f, 6.84f, 6.84f, 3.8f, 10.6f, 3.8f)
                close()
                moveTo(15.6f, 15.6f)
                lineTo(20.6f, 20.6f)
            }
        }.build()
    }

    // -------------------------------------------------------------------------
    // Shared Chrome, Detail & Library Category Icons
    // -------------------------------------------------------------------------

    val ArrowBack: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleArrowBack",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19f, 12f)
                horizontalLineTo(5f)
                moveTo(11.5f, 5.5f)
                lineTo(5f, 12f)
                lineTo(11.5f, 18.5f)
            }
        }.build()
    }

    val ShareIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleShareIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Android share network nodes (matches Apple Music Android 1000147525/28)
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(15.5f, 6.5f)
                lineTo(8.5f, 10.8f)
                moveTo(8.5f, 13.2f)
                lineTo(15.5f, 17.5f)
            }
            fun dot(cx: Float, cy: Float, r: Float = 2.4f) {
                path(fill = SolidColor(Color.White)) {
                    moveTo(cx, cy - r)
                    curveTo(cx + r, cy - r, cx + r, cy + r, cx, cy + r)
                    curveTo(cx - r, cy + r, cx - r, cy - r, cx, cy - r)
                    close()
                }
            }
            dot(17.4f, 5.4f)
            dot(6.6f, 12.0f)
            dot(17.4f, 18.6f)
        }.build()
    }

    val CloseX: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleCloseX",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(6f, 6f)
                lineTo(18f, 18f)
                moveTo(18f, 6f)
                lineTo(6f, 18f)
            }
        }.build()
    }

    val PlusIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "ApplePlusIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 5f)
                verticalLineTo(19f)
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }.build()
    }

    val InfoGlyph: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleInfoGlyph",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 5.2f)
                curveTo(12.9f, 5.2f, 13.6f, 5.9f, 13.6f, 6.8f)
                curveTo(13.6f, 7.7f, 12.9f, 8.4f, 12f, 8.4f)
                curveTo(11.1f, 8.4f, 10.4f, 7.7f, 10.4f, 6.8f)
                curveTo(10.4f, 5.9f, 11.1f, 5.2f, 12f, 5.2f)
                close()
                moveTo(10.6f, 10.4f)
                horizontalLineTo(13.4f)
                verticalLineTo(18.6f)
                horizontalLineTo(10.6f)
                close()
            }
        }.build()
    }

    val StarOutline: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleStarOutline",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.2f)
                lineTo(14.7f, 8.7f)
                lineTo(20.8f, 9.6f)
                lineTo(16.4f, 13.9f)
                lineTo(17.4f, 20.0f)
                lineTo(12f, 17.1f)
                lineTo(6.6f, 20.0f)
                lineTo(7.6f, 13.9f)
                lineTo(3.2f, 9.6f)
                lineTo(9.3f, 8.7f)
                close()
            }
        }.build()
    }

    val StarFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleStarFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 2.8f)
                lineTo(14.9f, 8.6f)
                lineTo(21.2f, 9.5f)
                lineTo(16.6f, 14.0f)
                lineTo(17.7f, 20.3f)
                lineTo(12f, 17.3f)
                lineTo(6.3f, 20.3f)
                lineTo(7.4f, 14.0f)
                lineTo(2.8f, 9.5f)
                lineTo(9.1f, 8.6f)
                close()
            }
        }.build()
    }

    val PlaylistAdd: ImageVector by lazy {
        ImageVector.Builder(
            name = "ApplePlaylistAdd",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(4f, 7f)
                horizontalLineTo(14f)
                moveTo(4f, 12f)
                horizontalLineTo(14f)
                moveTo(4f, 17f)
                horizontalLineTo(10f)
                moveTo(17.5f, 13f)
                verticalLineTo(20f)
                moveTo(14f, 16.5f)
                horizontalLineTo(21f)
            }
        }.build()
    }

    val LibPlaylists: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleLibPlaylists",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(3.5f, 7.5f)
                horizontalLineTo(12.5f)
                moveTo(3.5f, 12.0f)
                horizontalLineTo(12.5f)
                moveTo(3.5f, 16.5f)
                horizontalLineTo(9.5f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(16.2f, 6.5f)
                lineTo(20.5f, 7.4f)
                verticalLineTo(9.4f)
                lineTo(17.7f, 8.8f)
                verticalLineTo(16.2f)
                curveTo(17.7f, 17.8f, 16.4f, 19.0f, 14.8f, 19.0f)
                curveTo(13.3f, 19.0f, 12.2f, 18.0f, 12.2f, 16.6f)
                curveTo(12.2f, 15.2f, 13.3f, 14.2f, 14.8f, 14.2f)
                curveTo(15.3f, 14.2f, 15.8f, 14.3f, 16.2f, 14.6f)
                close()
            }
        }.build()
    }

    val LibArtists: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleLibArtists",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Angled stage microphone (matches Apple Music Android 1000147537.png)
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(15.8f, 4.4f)
                curveTo(17.1f, 3.1f, 19.2f, 3.1f, 20.5f, 4.4f)
                curveTo(21.8f, 5.7f, 21.8f, 7.8f, 20.5f, 9.1f)
                lineTo(18.6f, 11.0f)
                lineTo(13.9f, 6.3f)
                close()
                moveTo(13.9f, 6.3f)
                lineTo(5.8f, 14.4f)
                lineTo(9.6f, 18.2f)
                lineTo(17.7f, 10.1f)
                moveTo(5.8f, 14.4f)
                lineTo(3.8f, 19.6f)
                lineTo(9.0f, 17.6f)
            }
        }.build()
    }

    val LibSongs: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleLibSongs",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(11.6f, 4.5f)
                lineTo(18.4f, 5.8f)
                verticalLineTo(8.5f)
                lineTo(13.6f, 7.6f)
                verticalLineTo(16.6f)
                curveTo(13.6f, 18.5f, 11.9f, 19.9f, 9.8f, 19.9f)
                curveTo(7.9f, 19.9f, 6.4f, 18.6f, 6.4f, 16.9f)
                curveTo(6.4f, 15.2f, 7.9f, 13.9f, 9.8f, 13.9f)
                curveTo(10.5f, 13.9f, 11.1f, 14.1f, 11.6f, 14.4f)
                close()
            }
        }.build()
    }

    val LibTvMovies: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleLibTvMovies",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.5f, 5.5f)
                horizontalLineTo(19.5f)
                curveTo(20.6f, 5.5f, 21.5f, 6.4f, 21.5f, 7.5f)
                verticalLineTo(15.5f)
                curveTo(21.5f, 16.6f, 20.6f, 17.5f, 19.5f, 17.5f)
                horizontalLineTo(4.5f)
                curveTo(3.4f, 17.5f, 2.5f, 16.6f, 2.5f, 15.5f)
                verticalLineTo(7.5f)
                curveTo(2.5f, 6.4f, 3.4f, 5.5f, 4.5f, 5.5f)
                close()
                moveTo(8.5f, 20.0f)
                horizontalLineTo(15.5f)
            }
        }.build()
    }
}
