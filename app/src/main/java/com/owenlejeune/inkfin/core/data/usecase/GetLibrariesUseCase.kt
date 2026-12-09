package com.owenlejeune.inkfin.core.data.usecase

import com.owenlejeune.inkfin.core.data.model.Library
import com.owenlejeune.inkfin.core.data.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow

class GetLibrariesUseCase(
    private val libraryRepository: LibraryRepository
) {
    operator fun invoke(): Flow<Result<List<Library>>> {
        return libraryRepository.getLibraries()
    }
}
