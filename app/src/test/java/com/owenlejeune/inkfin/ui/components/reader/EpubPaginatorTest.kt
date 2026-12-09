package com.owenlejeune.inkfin.ui.components.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class EpubPaginatorTest {

    private fun samplePages(): List<EpubPage> = listOf(
        EpubPage(0, chapterIndex = 0, chapterTitle = "Ch 1", bodyText = "a", isFirstPageOfChapter = true, startCharOffset = 0),
        EpubPage(1, chapterIndex = 0, chapterTitle = "Ch 1", bodyText = "b", isFirstPageOfChapter = false, startCharOffset = 500),
        EpubPage(2, chapterIndex = 0, chapterTitle = "Ch 1", bodyText = "c", isFirstPageOfChapter = false, startCharOffset = 1000),
        EpubPage(3, chapterIndex = 1, chapterTitle = "Ch 2", bodyText = "d", isFirstPageOfChapter = true, startCharOffset = 0),
        EpubPage(4, chapterIndex = 1, chapterTitle = "Ch 2", bodyText = "e", isFirstPageOfChapter = false, startCharOffset = 450)
    )

    @Test
    fun findPageForPosition_matchesExactOrPrecedingOffsetWithinChapter() {
        val pages = samplePages()

        assertEquals(0, EpubPaginator.findPageForPosition(pages, chapterIndex = 0, charOffset = 0))
        assertEquals(1, EpubPaginator.findPageForPosition(pages, chapterIndex = 0, charOffset = 750))
        assertEquals(2, EpubPaginator.findPageForPosition(pages, chapterIndex = 0, charOffset = 1000))
        assertEquals(4, EpubPaginator.findPageForPosition(pages, chapterIndex = 1, charOffset = 600))
    }

    @Test
    fun findPageForPosition_handlesEmptyList() {
        assertEquals(0, EpubPaginator.findPageForPosition(emptyList(), chapterIndex = 2, charOffset = 100))
    }
}
