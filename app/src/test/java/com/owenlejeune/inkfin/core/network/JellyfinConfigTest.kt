package com.owenlejeune.inkfin.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JellyfinConfigTest {

    @Test
    fun formattedServerUrl_addsHttpPrefixAndRemovesTrailingSlash() {
        val config = JellyfinConfig(serverUrl = "192.168.1.50:8096/")
        assertEquals("http://192.168.1.50:8096", config.getFormattedServerUrl())
    }

    @Test
    fun authHeaderValue_containsClientAndTokenWhenPresent() {
        val config = JellyfinConfig(
            serverUrl = "http://localhost:8096",
            accessToken = "test_token_123",
            clientName = "InkFin"
        )
        val authHeader = config.authHeaderValue
        assertTrue(authHeader.contains("Client=\"InkFin\""))
        assertTrue(authHeader.contains("Token=\"test_token_123\""))
    }
}
