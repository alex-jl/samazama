package dev.alexjl.samazama.ui

import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun TextSkeleton(
    style: TextStyle,
    width: Dp,
    alpha: () -> Float,
    modifier: Modifier = Modifier,
    minLines: Int = 1
) {
    val color = MaterialTheme.colorScheme.surfaceVariant
    Text(
        text = " ",
        modifier = modifier
            .width(width)
            .graphicsLayer { this.alpha = alpha() }
            .drawBehind {
                val lineHeight = size.height / minLines
                drawRoundRect(
                    color = color,
                    topLeft = Offset(0f, lineHeight / 5),
                    size = Size(size.width, lineHeight * 3 / 5),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )
            },
        color = Color.Transparent,
        style = style,
        minLines = minLines
    )
}
