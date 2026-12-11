package dev.alexjl.samazama.ui

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import android.icu.text.CompactDecimalFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.alexjl.samazama.R
import dev.alexjl.samazama.api.ProgressUnit
import dev.alexjl.samazama.ui.theme.SerifFontFamily
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookShelf
import dev.alexjl.samazama.data.sampleBooks
import dev.alexjl.samazama.ui.icons.bookmarks
import dev.alexjl.samazama.ui.icons.chevron_right
import java.util.Locale

private val EdgePadding = 16.dp
private val CoverWidth = 64.dp
private val CoverHeight = 96.dp
private val CoverTextGap = 16.dp
private val RankBadgeMinWidth = 20.dp
private val RankBadgeHeight = 18.dp
private val RankBadgeOverhang = 5.dp
private val RankBadgeShape = RoundedCornerShape(6.dp)

/** Suffixes such as the " (新潮文庫 お 37-66)" of "幽冥の岸　十二国記 (新潮文庫 お 37-66)". */
internal val IMPRINT_SUFFIX = Regex("\\s*\\([^()]*\\)\\s*$")

@Composable
fun BookListEntry(
    book: Book,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    displayIndex: Int? = null,
    status: ReadingStatus? = null
) {
    Column(
        modifier = modifier.clickable(
            onClickLabel = stringResource(R.string.view_book),
            onClick = onClick
        )
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = EdgePadding, vertical = 8.dp)
                .height(IntrinsicSize.Min)
        ) {
            Box(modifier = Modifier.size(width = CoverWidth, height = CoverHeight)) {
                AsyncImage(
                    model = book.imageUrl,
                    contentDescription = "Cover image for " + book.title,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Crop
                )
                ShelfBadge(
                    shelf = status?.takeUnless { it.loading }?.shelf,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                )
                if (displayIndex != null) {
                    RankBadge(
                        rank = displayIndex,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = -RankBadgeOverhang, y = -RankBadgeOverhang)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = CoverTextGap)
            ) {
                val suffixStart = IMPRINT_SUFFIX.find(book.title)?.range?.first
                Text(
                    text = if (suffixStart != null) book.title.substring(0, suffixStart) else book.title,
                    fontFamily = SerifFontFamily,
                    style = MaterialTheme.typography.titleMedium,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 2
                )
                if (suffixStart != null) {
                    Text(
                        text = book.title.substring(suffixStart).trim(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = book.author,
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.bodyMedium,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1
                    )
                    if (book.registrationCount != null) {
                        RegistrationCount(count = book.registrationCount)
                    }
                }
            }
            Icon(
                imageVector = chevron_right,
                contentDescription = null,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .align(Alignment.CenterVertically),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RankBadge(rank: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = RankBadgeMinWidth, minHeight = RankBadgeHeight)
            .background(MaterialTheme.colorScheme.inverseSurface, RankBadgeShape)
            .border(1.dp, MaterialTheme.colorScheme.surface, RankBadgeShape)
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        val labelSmall = MaterialTheme.typography.labelSmall
        Text(
            text = rank.toString(),
            color = MaterialTheme.colorScheme.inverseOnSurface,
            fontFamily = SerifFontFamily,
            fontWeight = FontWeight.Bold,
            style = labelSmall.copy(
                fontFeatureSettings = "tnum",
                lineHeight = labelSmall.fontSize,
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both
                )
            ),
            softWrap = false,
            maxLines = 1
        )
    }
}

@Composable
private fun RegistrationCount(count: Int, modifier: Modifier = Modifier) {
    val description = pluralStringResource(R.plurals.registration_count, count, count)
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.bodySmall
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "·",
            modifier = Modifier.padding(horizontal = 6.dp),
            color = color,
            style = style
        )
        Icon(
            imageVector = bookmarks,
            contentDescription = null,
            modifier = Modifier
                .padding(end = 2.dp)
                .size(14.dp),
            tint = color
        )
        Text(
            text = CompactDecimalFormat.getInstance(Locale.getDefault(), CompactDecimalFormat.CompactStyle.SHORT)
                .format(count),
            color = color,
            style = style,
            maxLines = 1
        )
    }
}

@Composable
internal fun InfoChip(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(16.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 320)
@Preview(
    showBackground = true,
    widthDp = 320,
    uiMode = UI_MODE_NIGHT_YES,
    name = "BookListEntryPreviewDark"
)
@Composable
private fun BookListEntryPreview() {
    BookPreviewTheme {
        BookListEntry(sampleBooks.first(), onClick = {})
    }
}

@Preview(showBackground = true, widthDp = 320)
@Preview(
    showBackground = true,
    widthDp = 320,
    uiMode = UI_MODE_NIGHT_YES,
    name = "NumberedBookListEntryPreviewDark"
)
@Composable
private fun NumberedBookListEntryPreview() {
    BookPreviewTheme {
        BookListEntry(
            sampleBooks.first(),
            onClick = {},
            displayIndex = 1,
            status = ReadingStatus(ReadingProgress(ProgressUnit.PAGES, 130, 320), BookShelf.READING)
        )
    }
}
