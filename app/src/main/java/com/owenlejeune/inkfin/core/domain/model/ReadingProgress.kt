package com.owenlejeune.inkfin.core.domain.model

data class ReadingProgress(
    val bookId: String,
    val currentPage: Int,
    val totalPages: Int,
    val positionTicks: Long,
    val isCompleted: Boolean = false
) {
    companion object {
        /** Official Jellyfin Web comicsPlayer / pdfPlayer convention (10,000 ticks per page). */
        const val TICKS_PER_PAGE = 10_000L

        /** JellyBook client convention (`pagenum * 1000`). */
        const val JELLYBOOK_TICKS_PER_PAGE = 1_000L

        /** Legacy 1-second-per-page tick encoding. */
        const val LEGACY_TICKS_PER_PAGE = 10_000_000L

        /** Official Jellyfin Web bookPlayer (EPUB) virtual duration in ticks. */
        const val EPUB_DURATION_TICKS = 10_000_000L

        fun pageToTicks(pageIndex: Int): Long {
            return pageIndex.coerceAtLeast(0).toLong() * TICKS_PER_PAGE
        }

        fun percentageToEpubTicks(fraction: Double): Long {
            return (fraction.coerceIn(0.0, 1.0) * EPUB_DURATION_TICKS).toLong()
        }

        fun ticksToPage(positionTicks: Long, totalPages: Int = 0): Int {
            if (positionTicks <= 0L) return 0

            if (positionTicks in JELLYBOOK_TICKS_PER_PAGE until TICKS_PER_PAGE) {
                val jbPage = (positionTicks / JELLYBOOK_TICKS_PER_PAGE).toInt()
                return if (totalPages > 0) jbPage.coerceIn(0, totalPages - 1) else jbPage
            }

            if (positionTicks % TICKS_PER_PAGE != 0L && positionTicks % JELLYBOOK_TICKS_PER_PAGE == 0L) {
                val jbPage = (positionTicks / JELLYBOOK_TICKS_PER_PAGE).toInt()
                if (totalPages <= 0 || jbPage < totalPages) {
                    return jbPage.coerceAtLeast(0)
                }
            }

            val standardPage = (positionTicks / TICKS_PER_PAGE).toInt()
            if (totalPages > 0 && standardPage >= totalPages) {
                val legacyPage = (positionTicks / LEGACY_TICKS_PER_PAGE).toInt()
                if (legacyPage in 1 until totalPages) {
                    return legacyPage
                }
                return (totalPages - 1).coerceAtLeast(0)
            }

            return if (totalPages > 0) {
                standardPage.coerceIn(0, totalPages - 1)
            } else {
                standardPage.coerceAtLeast(0)
            }
        }
    }
}
