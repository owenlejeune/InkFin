package com.owenlejeune.inkfin.ui.reader

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import com.owenlejeune.inkfin.core.domain.model.EpubChapter

data class EpubPage(
    val pageIndex: Int,
    val chapterIndex: Int,
    val chapterTitle: String,
    val bodyText: String,
    val isFirstPageOfChapter: Boolean,
    val startCharOffset: Int
)

object EpubPaginator {

    /**
     * Breaks [chapters] into [EpubPage]s that each fit within [maxWidthPx] x [maxHeightPx]
     * without requiring vertical scrolling.
     */
    fun paginate(
        chapters: List<EpubChapter>,
        maxWidthPx: Int,
        maxHeightPx: Int,
        titleStyle: TextStyle,
        bodyStyle: TextStyle,
        titleSpacingPx: Int,
        textMeasurer: TextMeasurer
    ): List<EpubPage> {
        if (chapters.isEmpty() || maxWidthPx <= 0 || maxHeightPx <= 0) {
            return emptyList()
        }

        val pages = mutableListOf<EpubPage>()
        val widthConstraints = Constraints(maxWidth = maxWidthPx)

        for (chapter in chapters) {
            val titleHeightPx = if (chapter.title.isNotBlank()) {
                val titleLayout = textMeasurer.measure(
                    text = AnnotatedString(chapter.title),
                    style = titleStyle,
                    constraints = widthConstraints
                )
                titleLayout.size.height + titleSpacingPx
            } else {
                0
            }

            val firstPageBodyMaxHeightPx = (maxHeightPx - titleHeightPx).coerceAtLeast(0)

            if (chapter.body.isBlank()) {
                pages += EpubPage(
                    pageIndex = pages.size,
                    chapterIndex = chapter.index,
                    chapterTitle = chapter.title,
                    bodyText = "",
                    isFirstPageOfChapter = true,
                    startCharOffset = 0
                )
                continue
            }

            val bodyLayout = textMeasurer.measure(
                text = AnnotatedString(chapter.body),
                style = bodyStyle,
                constraints = widthConstraints
            )

            var lineIndex = 0
            var isFirst = true

            while (lineIndex < bodyLayout.lineCount) {
                val availHeight = if (isFirst) firstPageBodyMaxHeightPx else maxHeightPx
                val pageStartY = bodyLayout.getLineTop(lineIndex)

                var endLine = lineIndex - 1
                for (candidate in lineIndex until bodyLayout.lineCount) {
                    if (bodyLayout.getLineBottom(candidate) - pageStartY <= availHeight) {
                        endLine = candidate
                    } else {
                        break
                    }
                }

                if (endLine < lineIndex) {
                    if (isFirst && chapter.title.isNotBlank()) {
                        // Title consumes the whole first page; place body starting on next page.
                        pages += EpubPage(
                            pageIndex = pages.size,
                            chapterIndex = chapter.index,
                            chapterTitle = chapter.title,
                            bodyText = "",
                            isFirstPageOfChapter = true,
                            startCharOffset = 0
                        )
                        isFirst = false
                        continue
                    } else {
                        // Always advance at least one line so pagination terminates on tiny viewports.
                        endLine = lineIndex
                    }
                }

                val startChar = bodyLayout.getLineStart(lineIndex)
                val endChar = bodyLayout.getLineEnd(endLine, visibleEnd = false)
                val rawSlice = chapter.body.substring(startChar, endChar)
                val pageText = if (isFirst) {
                    rawSlice.trimEnd()
                } else {
                    rawSlice.trimStart('\n', '\r').trimEnd()
                }

                if (isFirst || pageText.isNotEmpty()) {
                    pages += EpubPage(
                        pageIndex = pages.size,
                        chapterIndex = chapter.index,
                        chapterTitle = chapter.title,
                        bodyText = pageText,
                        isFirstPageOfChapter = isFirst,
                        startCharOffset = startChar
                    )
                }

                lineIndex = endLine + 1
                isFirst = false
            }
        }

        return pages
    }

    /**
     * Finds the page index in [pages] that best matches ([chapterIndex], [charOffset]),
     * preserving reading position across layout changes (e.g. folding/unfolding or rotation).
     */
    fun findPageForPosition(
        pages: List<EpubPage>,
        chapterIndex: Int,
        charOffset: Int
    ): Int {
        if (pages.isEmpty()) return 0
        val chapterPages = pages.filter { it.chapterIndex == chapterIndex }
        if (chapterPages.isEmpty()) {
            return pages.lastOrNull { it.chapterIndex < chapterIndex }?.pageIndex ?: 0
        }
        return chapterPages.lastOrNull { it.startCharOffset <= charOffset }?.pageIndex
            ?: chapterPages.first().pageIndex
    }
}
