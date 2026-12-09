package com.owenlejeune.inkfin.core.network

import android.util.Log
import com.owenlejeune.inkfin.core.network.model.JellyfinAuthRequest
import com.owenlejeune.inkfin.core.network.model.JellyfinAuthResponse
import com.owenlejeune.inkfin.core.network.model.JellyfinItemDto
import com.owenlejeune.inkfin.core.network.model.JellyfinItemsResponse
import com.owenlejeune.inkfin.core.network.model.JellyfinPlaybackStartRequest
import com.owenlejeune.inkfin.core.network.model.JellyfinPlaybackStopRequest
import com.owenlejeune.inkfin.core.network.model.JellyfinProgressRequest
import com.owenlejeune.inkfin.core.network.model.JellyfinUpdateUserDataRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.DEFAULT
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.accept
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.prepareGet
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.readAvailable
import java.io.File
import kotlinx.serialization.json.Json

data class DownloadedFileInfo(
    val file: File,
    val suggestedFileName: String? = null,
    val contentType: String? = null
)

class JellyfinApiService(
    val httpClient: HttpClient = createDefaultHttpClient()
) {
    companion object {
        const val ITEM_FIELDS =
            "Overview,PrimaryImageAspectRatio,SortName,Path,MediaSources,MediaSourceCount," +
                "PageCount,ChapterCount,ChildCount,UserData,Authors,Genres,Chapters,Tags,ParentId,Etag"

        const val ENABLED_IMAGE_TYPES = "Primary,Backdrop,Thumb"

        internal fun parseFileNameFromContentDisposition(headerValue: String?): String? {
            if (headerValue.isNullOrBlank()) return null
            val utf8Match = Regex("""filename\*=UTF-8''([^;\r\n]+)""", RegexOption.IGNORE_CASE)
                .find(headerValue)
                ?.groupValues
                ?.getOrNull(1)
            if (!utf8Match.isNullOrBlank()) {
                return runCatching { java.net.URLDecoder.decode(utf8Match.trim().trim('"'), "UTF-8") }
                    .getOrDefault(utf8Match.trim().trim('"'))
            }
            val plainMatch = Regex("""filename="?([^";\r\n]+)"?""", RegexOption.IGNORE_CASE)
                .find(headerValue)
                ?.groupValues
                ?.getOrNull(1)
            return plainMatch?.trim()
        }

        fun createDefaultHttpClient(): HttpClient {
            return HttpClient(Android) {
                install(ContentNegotiation) {
                    json(Json {
                        ignoreUnknownKeys = true
                        isLenient = true
                        encodeDefaults = true
                        prettyPrint = false
                    })
                }
                install(HttpTimeout) {
                    connectTimeoutMillis = 15_000
                    socketTimeoutMillis = 60_000
                    requestTimeoutMillis = 300_000
                }
                install(Logging) {
                    logger = Logger.DEFAULT
                    level = LogLevel.HEADERS
                }
            }
        }
    }

    private fun HttpRequestBuilder.applyJellyfinAuth(config: JellyfinConfig) {
        header("X-Emby-Authorization", config.authHeaderValue)
        header(HttpHeaders.Authorization, config.authHeaderValue)
    }

    suspend fun authenticate(
        config: JellyfinConfig,
        username: String,
        password: String
    ): JellyfinAuthResponse {
        val baseUrl = config.getFormattedServerUrl()
        Log.d("InkFinDebug", "authenticate: URL=$baseUrl, username=$username")
        val response = httpClient.post("$baseUrl/Users/AuthenticateByName") {
            applyJellyfinAuth(config)
            accept(ContentType.Application.Json)
            contentType(ContentType.Application.Json)
            setBody(JellyfinAuthRequest(username = username, pw = password))
        }
        if (response.status.isSuccess()) {
            val auth: JellyfinAuthResponse = response.body()
            Log.d("InkFinDebug", "authenticate success: user=${auth.user?.name}, id=${auth.user?.id}")
            return auth
        } else {
            throw buildHttpException("authenticate", response)
        }
    }

    /**
     * Matches JellyBook's `UserViewApi.getUserViews(userId, includeHidden = true)` (`GET /UserViews`),
     * with automatic fallback to legacy `/Users/{userId}/Views` if needed.
     */
    suspend fun getUserLibraries(
        config: JellyfinConfig,
        includeHidden: Boolean = true
    ): JellyfinItemsResponse {
        val baseUrl = config.getFormattedServerUrl()
        val userId = config.userId ?: throw IllegalArgumentException("User ID must not be null")
        Log.d("InkFinDebug", "getUserLibraries: URL=$baseUrl/UserViews?userId=$userId")

        var response = httpClient.get("$baseUrl/UserViews") {
            applyJellyfinAuth(config)
            accept(ContentType.Application.Json)
            parameter("userId", userId)
            parameter("includeHidden", includeHidden.toString())
        }
        if (response.status == HttpStatusCode.NotFound) {
            response = httpClient.get("$baseUrl/Users/$userId/Views") {
                applyJellyfinAuth(config)
                accept(ContentType.Application.Json)
                parameter("includeHidden", includeHidden.toString())
            }
        }

        if (response.status.isSuccess()) {
            val body: JellyfinItemsResponse = response.body()
            Log.d(
                "InkFinDebug",
                "getUserLibraries success: fetched ${body.items.size} views: " +
                    "${body.items.map { "${it.name} (id=${it.id}, type=${it.type}, collectionType=${it.collectionType})" }}"
            )
            return body
        } else {
            throw buildHttpException("getUserLibraries", response)
        }
    }

    /**
     * Matches JellyBook's `LibraryApi.getItems` (`GET /Items` scoped by `userId` and `ParentId`),
     * including `Path,MediaSources,ParentId,Tags,SortName` fields and `ImageTypeLimit=1`.
     */
    suspend fun getLibraryItems(
        config: JellyfinConfig,
        parentId: String? = null,
        includeItemTypes: String? = null,
        mediaTypes: String? = null,
        searchTerm: String? = null,
        sortBy: String? = "IsFolder,SortName",
        sortOrder: String? = "Ascending",
        startIndex: Int = 0,
        limit: Int? = null,
        recursive: Boolean = true
    ): JellyfinItemsResponse {
        val baseUrl = config.getFormattedServerUrl()
        val userId = config.userId ?: throw IllegalArgumentException("User ID must not be null")
        Log.d(
            "InkFinDebug",
            "getLibraryItems: parentId=$parentId, includeItemTypes=$includeItemTypes, " +
                "mediaTypes=$mediaTypes, search=$searchTerm, recursive=$recursive"
        )

        fun HttpRequestBuilder.applyItemParams(includeUserIdQuery: Boolean) {
            applyJellyfinAuth(config)
            accept(ContentType.Application.Json)
            if (includeUserIdQuery) parameter("userId", userId)
            parameter("StartIndex", startIndex.toString())
            parameter("Recursive", recursive.toString())
            parameter("ImageTypeLimit", "1")
            parameter("EnableImageTypes", ENABLED_IMAGE_TYPES)
            if (!parentId.isNullOrEmpty()) parameter("ParentId", parentId)
            if (!includeItemTypes.isNullOrEmpty()) parameter("IncludeItemTypes", includeItemTypes)
            if (!mediaTypes.isNullOrEmpty()) parameter("MediaTypes", mediaTypes)
            if (!searchTerm.isNullOrEmpty()) parameter("SearchTerm", searchTerm)
            if (!sortBy.isNullOrEmpty()) parameter("SortBy", sortBy)
            if (!sortOrder.isNullOrEmpty()) parameter("SortOrder", sortOrder)
            if (limit != null) parameter("Limit", limit.toString())
            parameter("Fields", ITEM_FIELDS)
        }

        var response = httpClient.get("$baseUrl/Items") {
            applyItemParams(includeUserIdQuery = true)
        }
        if (response.status == HttpStatusCode.NotFound) {
            response = httpClient.get("$baseUrl/Users/$userId/Items") {
                applyItemParams(includeUserIdQuery = false)
            }
        }

        if (response.status.isSuccess()) {
            val body: JellyfinItemsResponse = response.body()
            Log.d(
                "InkFinDebug",
                "getLibraryItems success: fetched ${body.items.size} items. Sample: " +
                    "${body.items.take(5).map { "name=${it.name}, type=${it.type}, container=${it.resolvedContainer}, path=${it.resolvedPath}" }}"
            )
            return body
        } else {
            throw buildHttpException("getLibraryItems", response)
        }
    }

    suspend fun getAuthors(
        config: JellyfinConfig,
        parentId: String? = null,
        limit: Int = 200
    ): JellyfinItemsResponse {
        val baseUrl = config.getFormattedServerUrl()
        val userId = config.userId ?: throw IllegalArgumentException("User ID must not be null")
        Log.d("InkFinDebug", "getAuthors: URL=$baseUrl/Persons, parentId=$parentId")

        val response = httpClient.get("$baseUrl/Persons") {
            applyJellyfinAuth(config)
            accept(ContentType.Application.Json)
            parameter("userId", userId)
            if (!parentId.isNullOrEmpty()) parameter("parentId", parentId)
            parameter("personTypes", "Author")
            parameter("fields", "PrimaryImageAspectRatio")
            parameter("enableImageTypes", "Primary,Backdrop")
            parameter("limit", limit.toString())
        }
        if (response.status.isSuccess()) {
            val body: JellyfinItemsResponse = response.body()
            Log.d("InkFinDebug", "getAuthors success: fetched ${body.items.size} authors")
            return body
        } else {
            throw buildHttpException("getAuthors", response)
        }
    }

    /**
     * Fetches in-progress / resumable books from Jellyfin (`GET /UserItems/Resume` with `MediaTypes=Book`,
     * falling back to legacy `GET /Users/{userId}/Items/Resume`).
     */
    suspend fun getResumeItems(
        config: JellyfinConfig,
        parentId: String? = null,
        limit: Int = 20
    ): JellyfinItemsResponse {
        val baseUrl = config.getFormattedServerUrl()
        val userId = config.userId ?: throw IllegalArgumentException("User ID must not be null")
        Log.d("InkFinDebug", "getResumeItems: parentId=$parentId, limit=$limit")

        fun HttpRequestBuilder.applyResumeParams(includeUserIdQuery: Boolean) {
            applyJellyfinAuth(config)
            accept(ContentType.Application.Json)
            if (includeUserIdQuery) parameter("userId", userId)
            parameter("mediaTypes", "Book")
            parameter("enableTotalRecordCount", "false")
            parameter("limit", limit.toString())
            parameter("imageTypeLimit", "1")
            parameter("enableImageTypes", ENABLED_IMAGE_TYPES)
            parameter("fields", ITEM_FIELDS)
            if (!parentId.isNullOrEmpty()) parameter("parentId", parentId)
        }

        var response = httpClient.get("$baseUrl/UserItems/Resume") {
            applyResumeParams(includeUserIdQuery = true)
        }
        if (response.status == HttpStatusCode.NotFound) {
            response = httpClient.get("$baseUrl/Users/$userId/Items/Resume") {
                applyResumeParams(includeUserIdQuery = false)
            }
        }

        if (response.status.isSuccess()) {
            val body: JellyfinItemsResponse = response.body()
            Log.d(
                "InkFinDebug",
                "getResumeItems success: fetched ${body.items.size} resumable books: " +
                    "${body.items.map { "${it.name} (id=${it.id}, type=${it.type}, ticks=${it.userData?.playbackPositionTicks}, pct=${it.userData?.playedPercentage})" }}"
            )
            return body
        } else {
            throw buildHttpException("getResumeItems", response)
        }
    }

    suspend fun getItemDetails(
        config: JellyfinConfig,
        itemId: String
    ): JellyfinItemDto {
        val baseUrl = config.getFormattedServerUrl()
        val userId = config.userId ?: throw IllegalArgumentException("User ID must not be null")
        Log.d("InkFinDebug", "getItemDetails: itemId=$itemId")

        var response = httpClient.get("$baseUrl/Items/$itemId") {
            applyJellyfinAuth(config)
            accept(ContentType.Application.Json)
            parameter("userId", userId)
            parameter("Fields", ITEM_FIELDS)
        }
        if (response.status == HttpStatusCode.NotFound) {
            response = httpClient.get("$baseUrl/Users/$userId/Items/$itemId") {
                applyJellyfinAuth(config)
                accept(ContentType.Application.Json)
                parameter("Fields", ITEM_FIELDS)
            }
        }

        if (response.status.isSuccess()) {
            val dto: JellyfinItemDto = response.body()
            Log.d(
                "InkFinDebug",
                "getItemDetails success: name=${dto.name}, container=${dto.resolvedContainer}, " +
                    "path=${dto.resolvedPath}, pageCount=${dto.pageCount}, ticks=${dto.userData?.playbackPositionTicks}"
            )
            return dto
        } else {
            throw buildHttpException("getItemDetails", response)
        }
    }

    /**
     * Starts an active reading session (`POST /Sessions/Playing`).
     */
    suspend fun reportPlaybackStart(
        config: JellyfinConfig,
        itemId: String,
        positionTicks: Long = 0L
    ) {
        val baseUrl = config.getFormattedServerUrl()
        val response = httpClient.post("$baseUrl/Sessions/Playing") {
            applyJellyfinAuth(config)
            accept(ContentType.Application.Json)
            contentType(ContentType.Application.Json)
            setBody(
                JellyfinPlaybackStartRequest(
                    itemId = itemId,
                    mediaSourceId = itemId,
                    positionTicks = positionTicks
                )
            )
        }
        if (!response.status.isSuccess()) {
            throw buildHttpException("reportPlaybackStart", response)
        }
    }

    /**
     * Reports active reading progress (`POST /Sessions/Playing/Progress`),
     * matching JellyBook's `SessionApi.reportPlaybackProgress`.
     */
    suspend fun reportProgress(
        config: JellyfinConfig,
        itemId: String,
        positionTicks: Long,
        isPaused: Boolean = false
    ) {
        val baseUrl = config.getFormattedServerUrl()
        val response = httpClient.post("$baseUrl/Sessions/Playing/Progress") {
            applyJellyfinAuth(config)
            accept(ContentType.Application.Json)
            contentType(ContentType.Application.Json)
            setBody(
                JellyfinProgressRequest(
                    itemId = itemId,
                    mediaSourceId = itemId,
                    positionTicks = positionTicks,
                    isPaused = isPaused
                )
            )
        }
        if (!response.status.isSuccess()) {
            throw buildHttpException("reportProgress", response)
        }
    }

    /**
     * Finalizes a reading session (`POST /Sessions/Playing/Stopped`) so Jellyfin commits the resume point.
     */
    suspend fun reportPlaybackStopped(
        config: JellyfinConfig,
        itemId: String,
        positionTicks: Long
    ) {
        val baseUrl = config.getFormattedServerUrl()
        val response = httpClient.post("$baseUrl/Sessions/Playing/Stopped") {
            applyJellyfinAuth(config)
            accept(ContentType.Application.Json)
            contentType(ContentType.Application.Json)
            setBody(
                JellyfinPlaybackStopRequest(
                    itemId = itemId,
                    mediaSourceId = itemId,
                    positionTicks = positionTicks
                )
            )
        }
        if (!response.status.isSuccess()) {
            throw buildHttpException("reportPlaybackStopped", response)
        }
    }

    /**
     * Directly persists reading progress into Jellyfin's UserData table (`POST /UserItems/{itemId}/UserData`)
     * without triggering video `MinResumeDurationSeconds` resets from `OnPlaybackStopped`,
     * and omits `IsFavorite` so favorite status is preserved.
     */
    suspend fun updateItemUserData(
        config: JellyfinConfig,
        itemId: String,
        positionTicks: Long,
        playedPercentage: Double,
        played: Boolean
    ) {
        val baseUrl = config.getFormattedServerUrl()
        val userId = config.userId ?: throw IllegalArgumentException("User ID must not be null")
        val payload = JellyfinUpdateUserDataRequest(
            playbackPositionTicks = positionTicks,
            playedPercentage = playedPercentage,
            played = played
        )

        var response = httpClient.post("$baseUrl/UserItems/$itemId/UserData") {
            applyJellyfinAuth(config)
            accept(ContentType.Application.Json)
            contentType(ContentType.Application.Json)
            parameter("userId", userId)
            setBody(payload)
        }
        if (response.status == HttpStatusCode.NotFound) {
            response = httpClient.post("$baseUrl/Users/$userId/Items/$itemId/UserData") {
                applyJellyfinAuth(config)
                accept(ContentType.Application.Json)
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
        }
        if (!response.status.isSuccess()) {
            throw buildHttpException("updateItemUserData", response)
        }
    }

    /**
     * Updates favorite state (`POST` / `DELETE /UserFavoriteItems/{itemId}` with legacy fallback),
     * matching JellyBook's `UserDataApi.markFavoriteItem` / `unmarkFavoriteItem`.
     */
    suspend fun setFavorite(
        config: JellyfinConfig,
        itemId: String,
        isFavorite: Boolean
    ) {
        val baseUrl = config.getFormattedServerUrl()
        val userId = config.userId ?: throw IllegalArgumentException("User ID must not be null")
        val response = if (isFavorite) {
            val modern = httpClient.post("$baseUrl/UserFavoriteItems/$itemId") {
                applyJellyfinAuth(config)
                accept(ContentType.Application.Json)
                parameter("userId", userId)
            }
            if (modern.status == HttpStatusCode.NotFound) {
                httpClient.post("$baseUrl/Users/$userId/FavoriteItems/$itemId") {
                    applyJellyfinAuth(config)
                    accept(ContentType.Application.Json)
                }
            } else modern
        } else {
            val modern = httpClient.delete("$baseUrl/UserFavoriteItems/$itemId") {
                applyJellyfinAuth(config)
                accept(ContentType.Application.Json)
                parameter("userId", userId)
            }
            if (modern.status == HttpStatusCode.NotFound) {
                httpClient.delete("$baseUrl/Users/$userId/FavoriteItems/$itemId") {
                    applyJellyfinAuth(config)
                    accept(ContentType.Application.Json)
                }
            } else modern
        }
        if (!response.status.isSuccess()) {
            throw buildHttpException("setFavorite", response)
        }
    }

    /**
     * Streams the raw book/comic file from Jellyfin (`GET /Items/{itemId}/Download`),
     * matching JellyBook's `LibraryApi.getDownload(itemId, headers)` and `jellyfin-web`'s `getDownloadUrl`.
     */
    suspend fun downloadBookFile(
        config: JellyfinConfig,
        itemId: String,
        destinationFile: File,
        onProgress: ((Float) -> Unit)? = null
    ): DownloadedFileInfo {
        val baseUrl = config.getFormattedServerUrl()
        destinationFile.parentFile?.mkdirs()
        val tempFile = File(destinationFile.parentFile, "${destinationFile.name}.part")
        Log.d("InkFinDebug", "downloadBookFile: GET $baseUrl/Items/$itemId/Download -> ${destinationFile.absolutePath}")

        return httpClient.prepareGet("$baseUrl/Items/$itemId/Download") {
            applyJellyfinAuth(config)
            if (!config.accessToken.isNullOrEmpty()) {
                parameter("api_key", config.accessToken)
            }
        }.execute { response ->
            if (!response.status.isSuccess()) {
                tempFile.delete()
                throw buildHttpException("downloadBookFile", response)
            }

            val totalBytes = response.contentLength() ?: -1L
            val contentDisposition = response.headers[HttpHeaders.ContentDisposition]
            val suggestedName = parseFileNameFromContentDisposition(contentDisposition)
            val contentTypeHeader = response.headers[HttpHeaders.ContentType]

            val channel = response.bodyAsChannel()
            val buffer = ByteArray(64 * 1024)
            var downloadedBytes = 0L

            try {
                tempFile.outputStream().buffered().use { output ->
                    while (!channel.isClosedForRead) {
                        val bytesRead = channel.readAvailable(buffer, 0, buffer.size)
                        if (bytesRead < 0) break
                        if (bytesRead == 0) continue
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead
                        if (totalBytes > 0L) {
                            onProgress?.invoke(
                                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            )
                        }
                    }
                    output.flush()
                }
            } catch (t: Throwable) {
                tempFile.delete()
                throw t
            }

            if (destinationFile.exists()) {
                destinationFile.delete()
            }
            if (!tempFile.renameTo(destinationFile)) {
                tempFile.copyTo(destinationFile, overwrite = true)
                tempFile.delete()
            }
            onProgress?.invoke(1f)
            Log.d(
                "InkFinDebug",
                "downloadBookFile complete: $downloadedBytes bytes written to ${destinationFile.absolutePath} " +
                    "(suggestedName=$suggestedName, contentType=$contentTypeHeader)"
            )
            DownloadedFileInfo(
                file = destinationFile,
                suggestedFileName = suggestedName,
                contentType = contentTypeHeader
            )
        }
    }

    fun getDownloadUrl(config: JellyfinConfig, itemId: String): String {
        val baseUrl = config.getFormattedServerUrl()
        val token = config.accessToken ?: ""
        return "$baseUrl/Items/$itemId/Download?api_key=$token"
    }

    fun getImageUrl(
        config: JellyfinConfig,
        itemId: String,
        imageType: String = "Primary",
        tag: String? = null,
        quality: Int = 90
    ): String {
        val baseUrl = config.getFormattedServerUrl()
        val params = mutableListOf("quality=$quality")
        if (!tag.isNullOrEmpty()) {
            params += "tag=$tag"
        }
        if (!config.accessToken.isNullOrEmpty()) {
            params += "api_key=${config.accessToken}"
        }
        return "$baseUrl/Items/$itemId/Images/$imageType?${params.joinToString("&")}"
    }

    private suspend fun buildHttpException(operation: String, response: HttpResponse): IllegalStateException {
        val errorText = runCatching { response.bodyAsText() }.getOrDefault("")
        val message = errorText.ifBlank { "HTTP ${response.status.value}: ${response.status.description}" }
        Log.e("InkFinDebug", "$operation error: $message")
        return IllegalStateException(message)
    }
}
