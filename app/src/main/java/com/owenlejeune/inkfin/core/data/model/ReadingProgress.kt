package com.owenlejeune.inkfin.core.data.model

data class ReadingProgress(
    val bookId: String,
    val currentPage: Int,
    val totalPages: Int,
    val positionTicks: Long,
    val isCompleted: Boolean = false
) {
    companion object {
        const val TICKS_PER_PAGE = 10_000L
        const val JELLYBOOK_TICKS_PER_PAGE = 1_000L
        const val LEGACY_TICKS_PER_PAGE = 10_000_000L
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
