package com.owenlejeune.inkfin.core.domain.usecase

import com.owenlejeune.inkfin.core.domain.model.Library
import com.owenlejeune.inkfin.core.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow

class GetLibrariesUseCase(
    private val libraryRepository: LibraryRepository
) {
    operator fun invoke(): Flow<Result<List<Library>>> {
        return libraryRepository.getLibraries()
    }
}
