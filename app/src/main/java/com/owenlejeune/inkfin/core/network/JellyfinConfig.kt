package com.owenlejeune.inkfin.core.network

data class JellyfinConfig(
    val serverUrl: String = "",
    val accessToken: String? = null,
    val userId: String? = null,
    val clientName: String = "InkFin",
    val deviceName: String = "Android Device",
    val deviceId: String = "inkfin-android-device",
    val appVersion: String = "1.0.0"
) {
    fun getFormattedServerUrl(): String {
        var url = serverUrl.trim()
        if (url.endsWith("/")) {
            url = url.dropLast(1)
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "http://$url"
        }
        return url
    }

    val authHeaderValue: String
        get() {
            val builder = StringBuilder("MediaBrowser ")
            builder.append("Client=\"").append(clientName).append("\", ")
            builder.append("Device=\"").append(deviceName).append("\", ")
            builder.append("DeviceId=\"").append(deviceId).append("\", ")
            builder.append("Version=\"").append(appVersion).append("\"")
            if (!accessToken.isNullOrEmpty()) {
                builder.append(", Token=\"").append(accessToken).append("\"")
            }
            return builder.toString()
        }
}
