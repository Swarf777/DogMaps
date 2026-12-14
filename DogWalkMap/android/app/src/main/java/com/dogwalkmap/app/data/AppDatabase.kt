package com.dogwalkmap.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter fun categoryToString(c: ContactCategory): String = c.name
    @TypeConverter fun stringToCategory(s: String): ContactCategory =
        runCatching { ContactCategory.valueOf(s) }.getOrDefault(ContactCategory.OTHER)
}

@Database(
    entities = [Walk::class, WalkPoint::class, PlaceNote::class, DogContact::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun walkDao(): WalkDao
    abstract fun placeNoteDao(): PlaceNoteDao
    abstract fun dogContactDao(): DogContactDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "dogwalkmap.db").build()
    }
}
