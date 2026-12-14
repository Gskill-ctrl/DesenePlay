package com.deseneplay.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import com.deseneplay.data.local.DesenePlayDatabase
import com.deseneplay.data.local.dao.EpisodeDao
import com.deseneplay.data.local.dao.ProgramDao
import com.deseneplay.data.local.dao.ProfileDao
import com.deseneplay.data.local.dao.FavoriteDao
import com.deseneplay.data.local.dao.ShowDao
import com.deseneplay.data.local.dao.WatchHistoryDao
import com.deseneplay.data.local.prefs.DataStorePrefs
import com.deseneplay.data.local.prefs.SessionPrefs
import com.deseneplay.data.remote.HtmlBootstrapFetcher
import com.deseneplay.data.remote.MediaUrlSource
import com.deseneplay.data.remote.RemoteDataSource
import com.deseneplay.data.repository.CatalogRepository
import com.deseneplay.data.repository.ProfileRepository
import com.deseneplay.data.repository.CollectionsRepository
import com.deseneplay.data.repository.EpisodeRepository
import com.deseneplay.data.repository.ProgramRepository
import com.deseneplay.data.repository.FavoritesRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): DesenePlayDatabase =
        DesenePlayDatabase.getDatabase(context)

    @Provides
    @Singleton
    fun provideShowDao(db: DesenePlayDatabase): ShowDao = db.showDao()

    @Provides
    @Singleton
    fun provideEpisodeDao(db: DesenePlayDatabase): EpisodeDao = db.episodeDao()

    @Provides
    @Singleton
    fun provideWatchHistoryDao(db: DesenePlayDatabase): WatchHistoryDao = db.watchHistoryDao()

    @Provides
    @Singleton
    fun provideFavoriteDao(db: DesenePlayDatabase): FavoriteDao = db.favoriteDao()

    @Provides
    @Singleton
    fun provideProfileDao(db: DesenePlayDatabase): ProfileDao = db.profileDao()

    @Provides
    @Singleton
    fun provideProgramDao(db: DesenePlayDatabase): ProgramDao = db.programDao()

    @Provides
    @Singleton
    fun provideDataStorePrefs(
        @ApplicationContext context: Context,
    ): DataStorePrefs = DataStorePrefs(context)

    @Provides
    @Singleton
    fun provideProgramRepository(
        remoteDataSource: RemoteDataSource,
        programDao: ProgramDao,
    ): ProgramRepository = ProgramRepository(remoteDataSource, programDao)

    @Provides
    @Singleton
    fun provideSessionPrefs(prefs: DataStorePrefs): SessionPrefs = prefs

    @Provides
    @Singleton
    fun provideProfileRepository(
        profileDao: ProfileDao,
        sessionPrefs: SessionPrefs,
    ) = ProfileRepository(profileDao, sessionPrefs)

    @Provides
    @Singleton
    fun provideRemoteDataSource(
        fetcher: HtmlBootstrapFetcher,
    ): RemoteDataSource = fetcher

    @Provides
    @Singleton
    fun provideCatalogRepository(
        remoteDataSource: RemoteDataSource,
        showDao: ShowDao,
        episodeDao: EpisodeDao,
        dataStorePrefs: DataStorePrefs,
    ) = CatalogRepository(remoteDataSource, showDao, episodeDao, dataStorePrefs)

    @Provides
    @Singleton
    fun provideEpisodeRepository(
        mediaUrlSource: MediaUrlSource,
        showDao: ShowDao,
        episodeDao: EpisodeDao,
        watchHistoryDao: WatchHistoryDao,
        dataStorePrefs: DataStorePrefs,
    ) = EpisodeRepository(mediaUrlSource, showDao, episodeDao, watchHistoryDao, dataStorePrefs)

    @Provides
    @Singleton
    fun provideFavoritesRepository(
        favoriteDao: FavoriteDao,
        showDao: ShowDao,
    ) = FavoritesRepository(favoriteDao, showDao)

    @Provides
    @Singleton
    fun provideCollectionsRepository(
        showDao: ShowDao,
    ) = CollectionsRepository(showDao)
}