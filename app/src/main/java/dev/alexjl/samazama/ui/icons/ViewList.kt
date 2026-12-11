package dev.alexjl.samazama.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

public val view_list: ImageVector
    get() {
        if (_view_list != null) {
            return _view_list!!
        }
        _view_list =
            ImageVector.Builder(
                name = "view_list",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            )
                .apply {
                    path(fill = SolidColor(Color.Black)) {
                        for (y in listOf(8f, 12f, 16f)) {
                            moveTo(7f, y - 1f)
                            horizontalLineTo(21f)
                            verticalLineToRelative(2f)
                            horizontalLineTo(7f)
                            close()
                            moveTo(3f, y)
                            arcToRelative(1f, 1f, 0f, isMoreThanHalf = true, isPositiveArc = true, dx1 = 2f, dy1 = 0f)
                            arcToRelative(1f, 1f, 0f, isMoreThanHalf = true, isPositiveArc = true, dx1 = -2f, dy1 = 0f)
                            close()
                        }
                    }
                }
                .build()
        return _view_list!!
    }

private var _view_list: ImageVector? = null
