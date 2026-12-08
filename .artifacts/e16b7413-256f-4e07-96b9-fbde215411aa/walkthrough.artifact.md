# InkFin Implementation Walkthrough

**InkFin** is a clean-architecture Android book and comic reading application utilizing a **Jellyfin** backend server. Every model, entity, DTO, and UseCase is placed in its own individual file.

---

## What Was Implemented

### 1. Build & Dependencies (`gradle/libs.versions.toml` & `app/build.gradle.kts`)
- **Ktor Client 3.x**: `ktor-client-core`, `ktor-client-android`, `ktor-client-content-negotiation`, `ktor-serialization-kotlinx-json`, `ktor-client-logging`, `ktor-client-auth`.
- **Serialization & Local Storage**: `kotlinx-serialization-json`, Room (`androidx.room`), DataStore Preferences (`androidx.datastore`).
- **Coil**: `io.coil-kt:coil-compose` for image caching and asynchronous page & cover rendering.
- **Adaptive Layouts**: `androidx.window` and `androidx.compose.material3.adaptive`.

### 2. Network Layer (`core/network`)
- [JellyfinConfig.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/network/JellyfinConfig.kt): Formats server URLs and builds the required Jellyfin `X-Emby-Authorization` header.
- **Network DTOs** (each in its own file):
  - [JellyfinAuthRequest.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/network/model/JellyfinAuthRequest.kt)
  - [JellyfinAuthResponse.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/network/model/JellyfinAuthResponse.kt)
  - [JellyfinUserDto.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/network/model/JellyfinUserDto.kt)
  - [JellyfinItemsResponse.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/network/model/JellyfinItemsResponse.kt)
  - [JellyfinItemDto.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/network/model/JellyfinItemDto.kt)
  - [JellyfinUserDataDto.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/network/model/JellyfinUserDataDto.kt)
  - [JellyfinChapterDto.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/network/model/JellyfinChapterDto.kt)
  - [JellyfinProgressRequest.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/network/model/JellyfinProgressRequest.kt)
- [JellyfinApiService.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/network/JellyfinApiService.kt): Authenticates against Jellyfin (`/Users/AuthenticateByName`), fetches libraries, extracts book items, generates page stream URLs, and sends reading progress updates (`/Users/{userId}/PlayingItems/{itemId}/Progress`).

### 3. Domain & Data Layer (`core/domain` & `core/data`)
- **Domain Models** (each in its own file):
  - [Book.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/domain/model/Book.kt)
  - [ComicPage.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/domain/model/ComicPage.kt)
  - [Library.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/domain/model/Library.kt)
  - [ReadingProgress.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/domain/model/ReadingProgress.kt)
  - [ServerConfig.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/domain/model/ServerConfig.kt)
- **Local Storage**:
  - [InkFinDatabase.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/data/database/InkFinDatabase.kt), [BookDao.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/data/database/BookDao.kt), [BookEntity.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/data/database/BookEntity.kt)
  - [UserPreferencesRepository.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/data/datastore/UserPreferencesRepository.kt)
- **Repositories & Use Cases** (each in its own file):
  - [AuthRepositoryImpl.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/data/repository/AuthRepositoryImpl.kt), [LibraryRepositoryImpl.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/data/repository/LibraryRepositoryImpl.kt), [BookReaderRepositoryImpl.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/data/repository/BookReaderRepositoryImpl.kt)
  - [AuthenticateUseCase.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/domain/usecase/AuthenticateUseCase.kt), [GetLibrariesUseCase.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/domain/usecase/GetLibrariesUseCase.kt), [GetBooksUseCase.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/domain/usecase/GetBooksUseCase.kt), [LoadComicPagesUseCase.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/domain/usecase/LoadComicPagesUseCase.kt), [SyncReadingProgressUseCase.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/core/domain/usecase/SyncReadingProgressUseCase.kt)

### 4. UI Layer (`ui`)
- **Theme**: [Color.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/ui/theme/Color.kt), [Theme.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/ui/theme/Theme.kt) — Material 3 Expressive theme with semantic surface containers.
- **Login Screen**: [LoginScreen.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/ui/auth/LoginScreen.kt), [LoginViewModel.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/ui/auth/LoginViewModel.kt).
- **Library Screen**: [LibraryScreen.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/ui/library/LibraryScreen.kt), [LibraryViewModel.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/ui/library/LibraryViewModel.kt) — Adaptive grid layout (`GridCells.Adaptive(150.dp)`), search, library filter chips, and reading progress indicators.
- **Book Details Screen**: [BookDetailScreen.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/ui/detail/BookDetailScreen.kt), [BookDetailViewModel.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/ui/detail/BookDetailViewModel.kt).
- **Adaptive Two-Page Reader**:
  - [TwoPageReaderLayout.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/ui/reader/TwoPageReaderLayout.kt): Single page view on compact phones vs. side-by-side dual-page spread on tablets and unfolded foldables. Support for Manga (Right-to-Left) reading direction.
  - [ReaderScreen.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/ui/reader/ReaderScreen.kt), [ReaderViewModel.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/ui/reader/ReaderViewModel.kt): Scrubber slider, page indicator, animated overlay controls.
- **Navigation**: [InkFinNavHost.kt](file:///Users/owen.lejeune/AndroidStudioProjects/InkFin/app/src/main/java/com/owenlejeune/inkfin/ui/navigation/InkFinNavHost.kt).

---

## Verification Results

1. **Gradle Build**: `app:assembleDebug` completed successfully.
2. **Unit Tests**: `test` task passed with 3 tests (`JellyfinConfigTest` and `ExampleUnitTest`).
