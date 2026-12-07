package dev.alexjl.samazama.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

@Suppress("CheckReturnValue")
public val comment: ImageVector
    get() {
        if (_comment != null) {
            return _comment!!
        }
        _comment =
            ImageVector.Builder(
                name = "comment",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
                autoMirror = true,
            )
                .apply {
                    path(
                        fill = SolidColor(Color.Black),
                        fillAlpha = 1f,
                        stroke = null,
                        strokeAlpha = 1f,
                        strokeLineWidth = 1f,
                        strokeLineCap = StrokeCap.Butt,
                        strokeLineJoin = StrokeJoin.Bevel,
                        strokeLineMiter = 1f,
                        pathFillType = PathFillType.NonZero,
                    ) {
                        moveTo(21.99f, 4f)
                        curveToRelative(0f, -1.1f, -0.89f, -2f, -1.99f, -2f)
                        lineTo(4f, 2f)
                        curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
                        verticalLineToRelative(12f)
                        curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
                        horizontalLineToRelative(14f)
                        lineToRelative(4f, 4f)
                        lineToRelative(-0.01f, -18f)
                        close()
                        moveTo(20f, 4f)
                        verticalLineToRelative(13.17f)
                        lineTo(18.83f, 16f)
                        lineTo(4f, 16f)
                        lineTo(4f, 4f)
                        horizontalLineToRelative(16f)
                        close()
                        moveTo(6f, 12f)
                        horizontalLineToRelative(12f)
                        verticalLineToRelative(2f)
                        lineTo(6f, 14f)
                        close()
                        moveTo(6f, 9f)
                        horizontalLineToRelative(12f)
                        verticalLineToRelative(2f)
                        lineTo(6f, 11f)
                        close()
                        moveTo(6f, 6f)
                        horizontalLineToRelative(12f)
                        verticalLineToRelative(2f)
                        lineTo(6f, 8f)
                        close()
                    }
                }
                .build()
        return _comment!!
    }

private var _comment: ImageVector? = null
