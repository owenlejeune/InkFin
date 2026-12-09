package com.owenlejeune.inkfin.ui.reader

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.owenlejeune.inkfin.core.domain.model.EpubChapter
import kotlin.math.roundToInt

@Composable
fun EpubReaderLayout(
    chapters: List<EpubChapter>,
    currentPageIndex: Int,
    initialFraction: Double,
    isDualPageMode: Boolean,
    hingeGapDp: Dp = 16.dp,
    onPaginationUpdated: (totalPages: Int, targetPageIndex: Int) -> Unit,
    onTapLeft: () -> Unit,
    onTapRight: () -> Unit,
    onTapCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val titleStyle = MaterialTheme.typography.headlineSmall
    val bodyStyle = MaterialTheme.typography.bodyLarge

    val horizontalPaddingDp = if (isDualPageMode) 20.dp else 24.dp
    val verticalPaddingDp = 28.dp
    val titleSpacingDp = 16.dp
    val effectiveGapDp = if (isDualPageMode) maxOf(hingeGapDp, 16.dp) else 0.dp

    var totalDrag by remember { mutableFloatStateOf(0f) }
    var lastReadingPosition by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(isDualPageMode) {
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        totalDrag += dragAmount
                    },
                    onDragEnd = {
                        if (totalDrag > 50f) {
                            onTapLeft()
                        } else if (totalDrag < -50f) {
                            onTapRight()
                        }
                    }
                )
            }
            .pointerInput(isDualPageMode) {
                detectTapGestures { offset ->
                    val width = size.width
                    if (width <= 0) return@detectTapGestures
                    val xPercent = offset.x / width.toFloat()
                    when {
                        xPercent < 0.3f -> onTapLeft()
                        xPercent > 0.7f -> onTapRight()
                        else -> onTapCenter()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val totalWidthPx = constraints.maxWidth
        val totalHeightPx = constraints.maxHeight

        val pageWidthPx = with(density) {
            val hPadPx = (horizontalPaddingDp * 2).roundToPx()
            val gapPx = effectiveGapDp.roundToPx()
            if (isDualPageMode) {
                ((totalWidthPx - gapPx) / 2 - hPadPx).coerceAtLeast(1)
            } else {
                val maxSingleWidthPx = 720.dp.roundToPx()
                (minOf(totalWidthPx, maxSingleWidthPx) - hPadPx).coerceAtLeast(1)
            }
        }

        val pageHeightPx = with(density) {
            val vPadPx = (verticalPaddingDp * 2).roundToPx()
            // Subtract a small safety margin so line descent/rounding never clips.
            (totalHeightPx - vPadPx - 4).coerceAtLeast(1)
        }

        val titleSpacingPx = with(density) { titleSpacingDp.roundToPx() }

        val pages = remember(chapters, pageWidthPx, pageHeightPx, titleStyle, bodyStyle, titleSpacingPx) {
            EpubPaginator.paginate(
                chapters = chapters,
                maxWidthPx = pageWidthPx,
                maxHeightPx = pageHeightPx,
                titleStyle = titleStyle,
                bodyStyle = bodyStyle,
                titleSpacingPx = titleSpacingPx,
                textMeasurer = textMeasurer
            )
        }

        LaunchedEffect(pages) {
            if (pages.isNotEmpty()) {
                val savedPos = lastReadingPosition
                val resolvedIndex = when {
                    savedPos != null -> EpubPaginator.findPageForPosition(
                        pages = pages,
                        chapterIndex = savedPos.first,
                        charOffset = savedPos.second
                    )
                    initialFraction > 0.0 -> (initialFraction * pages.size)
                        .roundToInt()
                        .coerceIn(0, pages.size - 1)
                    else -> 0
                }
                onPaginationUpdated(pages.size, resolvedIndex)
            }
        }

        LaunchedEffect(currentPageIndex, pages) {
            pages.getOrNull(currentPageIndex)?.let { page ->
                lastReadingPosition = page.chapterIndex to page.startCharOffset
            }
        }

        if (isDualPageMode) {
            val leftPage = pages.getOrNull(currentPageIndex)
            val rightPage = pages.getOrNull(currentPageIndex + 1)

            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = horizontalPaddingDp, vertical = verticalPaddingDp),
                    contentAlignment = Alignment.TopStart
                ) {
                    EpubPageContent(
                        page = leftPage,
                        titleSpacingDp = titleSpacingDp
                    )
                }

                Spacer(modifier = Modifier.width(effectiveGapDp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = horizontalPaddingDp, vertical = verticalPaddingDp),
                    contentAlignment = Alignment.TopStart
                ) {
                    EpubPageContent(
                        page = rightPage,
                        titleSpacingDp = titleSpacingDp
                    )
                }
            }
        } else {
            val page = pages.getOrNull(currentPageIndex)
            Box(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .padding(horizontal = horizontalPaddingDp, vertical = verticalPaddingDp),
                contentAlignment = Alignment.TopStart
            ) {
                EpubPageContent(
                    page = page,
                    titleSpacingDp = titleSpacingDp
                )
            }
        }
    }
}

@Composable
private fun EpubPageContent(
    page: EpubPage?,
    titleSpacingDp: Dp
) {
    if (page == null) return

    Column(modifier = Modifier.fillMaxSize()) {
        if (page.isFirstPageOfChapter && page.chapterTitle.isNotBlank()) {
            Text(
                text = page.chapterTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(titleSpacingDp))
        }
        if (page.bodyText.isNotEmpty()) {
            Text(
                text = page.bodyText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                overflow = TextOverflow.Clip
            )
        }
    }
}
