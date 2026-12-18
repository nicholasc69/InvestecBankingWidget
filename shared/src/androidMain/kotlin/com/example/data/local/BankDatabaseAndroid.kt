package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Android implementation of [getDatabaseBuilder], resolving the local SQLite database file
 * `bank_tracker_db` under the application's private databases directory.
 *
 * @param context Must be a valid Android [Context]; its `applicationContext` is used.
 * @throws IllegalArgumentException if [context] is not an Android [Context].
 */
actual fun getDatabaseBuilder(context: Any?): RoomDatabase.Builder<BankDatabase> {
    val appContext = (context as? Context)?.applicationContext ?: throw IllegalArgumentException("Android Context required")
    val dbFile = appContext.getDatabasePath("bank_tracker_db")
    return Room.databaseBuilder(
        context = appContext,
        name = dbFile.absolutePath
    )
}
