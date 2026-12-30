package uk.heatherherbert.outofshot.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import uk.heatherherbert.outofshot.data.db.DraftDao
import uk.heatherherbert.outofshot.data.db.OutOfShotDatabase

/** Hilt dependency injection module for database and coroutine dispatchers. */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    /** Provides the singleton Room database holding project drafts. */
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): OutOfShotDatabase =
        Room.databaseBuilder(
            context,
            OutOfShotDatabase::class.java,
            "out_of_shot.db",
        ).build()

    /** Provides the draft DAO from [database]. */
    @Provides
    fun provideDraftDao(database: OutOfShotDatabase): DraftDao = database.draftDao()

    /** Provides the IO coroutine dispatcher for storage and MediaStore work. */
    @Provides
    @Singleton
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
}
