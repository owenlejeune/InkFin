package com.owenlejeune.inkfin.core.network

import com.owenlejeune.inkfin.core.network.model.JellyfinAuthRequest
import com.owenlejeune.inkfin.core.network.model.JellyfinAuthResponse
import com.owenlejeune.inkfin.core.network.model.JellyfinItemDto
import com.owenlejeune.inkfin.core.network.model.JellyfinItemsResponse
import com.owenlejeune.inkfin.core.network.model.JellyfinProgressRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.DEFAULT
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.accept
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class JellyfinApiService(
    val httpClient: HttpClient = createDefaultHttpClient()
) {
    companion object {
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
                install(Logging) {
                    logger = Logger.DEFAULT
                    level = LogLevel.HEADERS
                }
            }
        }
    }

    suspend fun authenticate(
        config: JellyfinConfig,
        username: String,
        password: String
    ): JellyfinAuthResponse {
        val baseUrl = config.getFormattedServerUrl()
        val response = httpClient.post("$baseUrl/Users/AuthenticateByName") {
            header("X-Emby-Authorization", config.authHeaderValue)
            header("Authorization", config.authHeaderValue)
            accept(ContentType.Application.Json)
            contentType(ContentType.Application.Json)
            setBody(JellyfinAuthRequest(username = username, pw = password))
        }
        if (response.status.isSuccess()) {
            return response.body()
        } else {
            val errorText = response.bodyAsText()
            val message = errorText.ifBlank { "HTTP ${response.status.value}: ${response.status.description}" }
            throw IllegalStateException(message)
        }
    }

    suspend fun getUserLibraries(
        config: JellyfinConfig
    ): JellyfinItemsResponse {
        val baseUrl = config.getFormattedServerUrl()
        val userId = config.userId ?: throw IllegalArgumentException("User ID must not be null")
        val response = httpClient.get("$baseUrl/Users/$userId/Views") {
            header("X-Emby-Authorization", config.authHeaderValue)
            header("Authorization", config.authHeaderValue)
            accept(ContentType.Application.Json)
        }
        if (response.status.isSuccess()) {
            return response.body()
        } else {
            val errorText = response.bodyAsText()
            val message = errorText.ifBlank { "HTTP ${response.status.value}: ${response.status.description}" }
            throw IllegalStateException(message)
        }
    }

    suspend fun getLibraryItems(
        config: JellyfinConfig,
        parentId: String? = null,
        includeItemTypes: String? = "Book",
        searchTerm: String? = null,
        sortBy: String? = "SortName"
    ): JellyfinItemsResponse {
        val baseUrl = config.getFormattedServerUrl()
        val userId = config.userId ?: throw IllegalArgumentException("User ID must not be null")
        val response = httpClient.get("$baseUrl/Users/$userId/Items") {
            header("X-Emby-Authorization", config.authHeaderValue)
            header("Authorization", config.authHeaderValue)
            accept(ContentType.Application.Json)
            parameter("Recursive", "true")
            if (!parentId.isNullOrEmpty()) parameter("ParentId", parentId)
            if (!includeItemTypes.isNullOrEmpty()) parameter("IncludeItemTypes", includeItemTypes)
            if (!searchTerm.isNullOrEmpty()) parameter("SearchTerm", searchTerm)
            if (!sortBy.isNullOrEmpty()) parameter("SortBy", sortBy)
            parameter("Fields", "Overview,PrimaryImageAspectRatio,PageCount,ChapterCount,UserData,Authors,Genres,Chapters")
        }
        if (response.status.isSuccess()) {
            return response.body()
        } else {
            val errorText = response.bodyAsText()
            val message = errorText.ifBlank { "HTTP ${response.status.value}: ${response.status.description}" }
            throw IllegalStateException(message)
        }
    }

    suspend fun getItemDetails(
        config: JellyfinConfig,
        itemId: String
    ): JellyfinItemDto {
        val baseUrl = config.getFormattedServerUrl()
        val userId = config.userId ?: throw IllegalArgumentException("User ID must not be null")
        val response = httpClient.get("$baseUrl/Users/$userId/Items/$itemId") {
            header("X-Emby-Authorization", config.authHeaderValue)
            header("Authorization", config.authHeaderValue)
            accept(ContentType.Application.Json)
        }
        if (response.status.isSuccess()) {
            return response.body()
        } else {
            val errorText = response.bodyAsText()
            val message = errorText.ifBlank { "HTTP ${response.status.value}: ${response.status.description}" }
            throw IllegalStateException(message)
        }
    }

    suspend fun reportProgress(
        config: JellyfinConfig,
        itemId: String,
        positionTicks: Long,
        isPaused: Boolean = false
    ) {
        val baseUrl = config.getFormattedServerUrl()
        val userId = config.userId ?: throw IllegalArgumentException("User ID must not be null")
        val response = httpClient.post("$baseUrl/Users/$userId/PlayingItems/$itemId/Progress") {
            header("X-Emby-Authorization", config.authHeaderValue)
            header("Authorization", config.authHeaderValue)
            accept(ContentType.Application.Json)
            contentType(ContentType.Application.Json)
            setBody(JellyfinProgressRequest(itemId = itemId, positionTicks = positionTicks, isPaused = isPaused))
        }
        if (!response.status.isSuccess()) {
            val errorText = response.bodyAsText()
            val message = errorText.ifBlank { "HTTP ${response.status.value}: ${response.status.description}" }
            throw IllegalStateException(message)
        }
    }

    fun getImageUrl(config: JellyfinConfig, itemId: String, imageType: String = "Primary", tag: String? = null): String {
        val baseUrl = config.getFormattedServerUrl()
        var url = "$baseUrl/Items/$itemId/Images/$imageType"
        if (!tag.isNullOrEmpty()) {
            url += "?tag=$tag"
        }
        return url
    }

    fun getPageImageUrl(config: JellyfinConfig, itemId: String, pageIndex: Int): String {
        val baseUrl = config.getFormattedServerUrl()
        val token = config.accessToken ?: ""
        return "$baseUrl/Items/$itemId/Images/Primary?pageIndex=$pageIndex&api_key=$token"
    }
}
