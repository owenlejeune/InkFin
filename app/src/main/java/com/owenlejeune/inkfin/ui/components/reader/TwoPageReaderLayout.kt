package com.owenlejeune.inkfin.ui.components.reader

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.owenlejeune.inkfin.R
import com.owenlejeune.inkfin.core.data.model.ComicPage

@Composable
fun TwoPageReaderLayout(
    pages: List<ComicPage>,
    currentPageIndex: Int,
    isDualPageMode: Boolean,
    isRightToLeft: Boolean,
    hingeGapDp: Dp = 8.dp,
    onTapLeft: () -> Unit,
    onTapRight: () -> Unit,
    onTapCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    var totalDrag by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(isRightToLeft, isDualPageMode) {
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        totalDrag += dragAmount
                    },
                    onDragEnd = {
                        if (totalDrag > 50f) {
                            if (isRightToLeft) onTapRight() else onTapLeft()
                        } else if (totalDrag < -50f) {
                            if (isRightToLeft) onTapLeft() else onTapRight()
                        }
                    }
                )
            }
            .pointerInput(isRightToLeft, isDualPageMode) {
                detectTapGestures { offset ->
                    val width = size.width
                    val xPercent = offset.x / width.toFloat()
                    when {
                        xPercent < 0.3f -> {
                            if (isRightToLeft) onTapRight() else onTapLeft()
                        }
                        xPercent > 0.7f -> {
                            if (isRightToLeft) onTapLeft() else onTapRight()
                        }
                        else -> onTapCenter()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (isDualPageMode) {
            DualPageSpread(
                pages = pages,
                currentIndex = currentPageIndex,
                isRightToLeft = isRightToLeft,
                hingeGapDp = hingeGapDp
            )
        } else {
            SinglePageView(
                page = pages.getOrNull(currentPageIndex)
            )
        }
    }
}

@Composable
fun SinglePageView(
    page: ComicPage?
) {
    if (page != null) {
        SubcomposeAsyncImage(
            model = page.imageUrl,
            contentDescription = stringResource(R.string.accessibility_page_number, page.pageIndex + 1),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
            loading = {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}

@Composable
fun DualPageSpread(
    pages: List<ComicPage>,
    currentIndex: Int,
    isRightToLeft: Boolean,
    hingeGapDp: Dp = 8.dp
) {
    val leftIndex = if (isRightToLeft) currentIndex + 1 else currentIndex
    val rightIndex = if (isRightToLeft) currentIndex else currentIndex + 1

    val leftPage = pages.getOrNull(leftIndex)
    val rightPage = pages.getOrNull(rightIndex)

    Row(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            if (leftPage != null) {
                SubcomposeAsyncImage(
                    model = leftPage.imageUrl,
                    contentDescription = stringResource(R.string.accessibility_page_number, leftPage.pageIndex + 1),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                    loading = {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                )
            }
        }

        Spacer(modifier = Modifier.width(maxOf(hingeGapDp, 8.dp)))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            if (rightPage != null) {
                SubcomposeAsyncImage(
                    model = rightPage.imageUrl,
                    contentDescription = stringResource(R.string.accessibility_page_number, rightPage.pageIndex + 1),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                    loading = {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                )
            }
        }
    }
}
