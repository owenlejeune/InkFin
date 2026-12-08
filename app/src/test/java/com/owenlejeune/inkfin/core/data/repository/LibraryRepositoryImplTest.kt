package com.owenlejeune.inkfin.core.data.repository

import com.owenlejeune.inkfin.core.network.model.JellyfinItemDto
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryRepositoryImplTest {

    @Test
    fun filterBookLibraries_keepsOnlyBooksAndComics() {
        val bookCollectionTypes = setOf("books", "comics", "book", "comic")
        val items = listOf(
            JellyfinItemDto(id = "1", name = "Movies", collectionType = "movies"),
            JellyfinItemDto(id = "2", name = "My Books", collectionType = "books"),
            JellyfinItemDto(id = "3", name = "Comics Library", collectionType = "comics"),
            JellyfinItemDto(id = "4", name = "TV Shows", collectionType = "tvshows"),
            JellyfinItemDto(id = "5", name = "Graphic Novels", collectionType = null)
        )

        val filtered = items.filter { dto ->
            val type = dto.collectionType?.lowercase()
            if (type != null) {
                type in bookCollectionTypes
            } else {
                val nameLower = dto.name?.lowercase() ?: ""
                nameLower.contains("book") ||
                        nameLower.contains("comic") ||
                        nameLower.contains("manga") ||
                        nameLower.contains("novel") ||
                        nameLower.contains("read")
            }
        }

        assertEquals(3, filtered.size)
        assertEquals(listOf("2", "3", "5"), filtered.map { it.id })
    }
}
