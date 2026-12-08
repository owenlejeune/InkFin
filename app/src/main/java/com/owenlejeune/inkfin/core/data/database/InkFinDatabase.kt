package com.owenlejeune.inkfin.core.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.owenlejeune.inkfin.core.network.model.JellyfinItemDto

@Database(entities = [JellyfinItemDto::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class InkFinDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao

    companion object {
        @Volatile
        private var INSTANCE: InkFinDatabase? = null

        fun getInstance(context: Context): InkFinDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    InkFinDatabase::class.java,
                    "inkfin.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
