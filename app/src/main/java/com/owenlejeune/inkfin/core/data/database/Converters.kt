package com.owenlejeune.inkfin.core.data.database

import androidx.room.TypeConverter
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class Converters {
    @TypeConverter
    fun fromStringList(value: List<String>?): String {
        return value?.let { Json.encodeToString(it) } ?: ""
    }

    @TypeConverter
    fun toStringList(value: String?): List<String> {
        return if (value.isNullOrEmpty()) emptyList() else runCatching { Json.decodeFromString<List<String>>(value) }.getOrDefault(emptyList())
    }

    @TypeConverter
    fun fromStringMap(value: Map<String, String>?): String {
        return value?.let { Json.encodeToString(it) } ?: ""
    }

    @TypeConverter
    fun toStringMap(value: String?): Map<String, String> {
        return if (value.isNullOrEmpty()) emptyMap() else runCatching { Json.decodeFromString<Map<String, String>>(value) }.getOrDefault(emptyMap())
    }
}
