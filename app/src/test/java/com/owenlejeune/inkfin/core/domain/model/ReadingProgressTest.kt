package com.owenlejeune.inkfin.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingProgressTest {

    @Test
    fun pageToTicks_usesStandardJellyfinTenThousandTicksPerPage() {
        assertEquals(0L, ReadingProgress.pageToTicks(0))
        assertEquals(10_000L, ReadingProgress.pageToTicks(1))
        assertEquals(150_000L, ReadingProgress.pageToTicks(15))
    }

    @Test
    fun ticksToPage_decodesStandardJellyfinWebTicks() {
        assertEquals(0, ReadingProgress.ticksToPage(0L, totalPages = 50))
        assertEquals(15, ReadingProgress.ticksToPage(150_000L, totalPages = 50))
    }

    @Test
    fun ticksToPage_decodesJellyBookThousandTicksConvention() {
        // JellyBook writes `pagenum * 1000`
        assertEquals(5, ReadingProgress.ticksToPage(5_000L, totalPages = 50))
        assertEquals(14, ReadingProgress.ticksToPage(14_000L, totalPages = 50))
    }

    @Test
    fun ticksToPage_decodesLegacyTenMillionTicksWhenPageCountKnown() {
        // Legacy InkFin wrote `currentPage * 10_000_000L`
        assertEquals(12, ReadingProgress.ticksToPage(120_000_000L, totalPages = 40))
    }
}
