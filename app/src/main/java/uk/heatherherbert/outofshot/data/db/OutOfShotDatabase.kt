package uk.heatherherbert.outofshot.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

/** Local SQLite database holding autosaved project drafts. */
@Database(
    entities = [DraftEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class OutOfShotDatabase : RoomDatabase() {
    /** Provides access to draft persistence operations. */
    abstract fun draftDao(): DraftDao
}
