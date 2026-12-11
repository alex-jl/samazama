package dev.alexjl.samazama.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

public val grid_view: ImageVector
    get() {
        if (_grid_view != null) {
            return _grid_view!!
        }
        _grid_view =
            ImageVector.Builder(
                name = "grid_view",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            )
                .apply {
                    path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                        for (x in listOf(3f, 13f)) {
                            for (y in listOf(3f, 13f)) {
                                square(x, y, 8f)
                                square(x + 2f, y + 2f, 4f)
                            }
                        }
                    }
                }
                .build()
        return _grid_view!!
    }

private fun PathBuilder.square(x: Float, y: Float, size: Float) {
    moveTo(x, y)
    horizontalLineToRelative(size)
    verticalLineToRelative(size)
    horizontalLineToRelative(-size)
    close()
}

private var _grid_view: ImageVector? = null
