package raut.mayur.data.db

import androidx.room.Room
import androidx.room.RoomDatabase
import raut.mayur.common.DB_NAME
import raut.mayur.data.io.appDataDirectory

actual fun getDatabaseBuilder(converters: Converters): RoomDatabase.Builder<MusicDatabase> {
    val dbFilePath = appDataDirectory() + "/$DB_NAME"
    return Room.databaseBuilder<MusicDatabase>(
        name = dbFilePath,
    ).addTypeConverter(converters)
}

actual fun getDatabasePath(): String {
    return appDataDirectory() + "/$DB_NAME"
}