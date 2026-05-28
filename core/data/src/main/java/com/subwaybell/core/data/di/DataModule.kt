package com.subwaybell.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.subwaybell.core.data.db.SubwayBellDao
import com.subwaybell.core.data.db.SubwayBellDatabase
import com.subwaybell.core.data.repository.AssetDefaultArchiveReader
import com.subwaybell.core.data.repository.DefaultArchiveImportGateway
import com.subwaybell.core.data.repository.DefaultArchiveInstaller
import com.subwaybell.core.data.repository.DefaultArchiveReader
import com.subwaybell.core.data.repository.RepositoryDefaultArchiveImportGateway
import com.subwaybell.core.data.repository.RoomDirectionOverrideRepository
import com.subwaybell.core.data.repository.SubwayArchiveRepository
import com.subwaybell.core.data.repository.SettingsRepository
import com.subwaybell.core.data.repository.SubwayDataRepository
import com.subwaybell.core.domain.session.DirectionOverrideRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    fun provideSubwayBellDatabase(
        @ApplicationContext context: Context,
    ): SubwayBellDatabase =
        Room.databaseBuilder(
            context,
            SubwayBellDatabase::class.java,
            "subway_bell.db",
        )
            .addMigrations(SubwayBellDatabase.MIGRATION_1_2, SubwayBellDatabase.MIGRATION_2_3)
            .build()

    @Provides
    fun provideSubwayBellDao(database: SubwayBellDatabase): SubwayBellDao =
        database.subwayBellDao()

    @Provides
    @Singleton
    fun provideSettingsDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            produceFile = { context.preferencesDataStoreFile("subway_bell_settings") },
        )

    @Provides
    @Singleton
    fun provideSettingsRepository(dataStore: DataStore<Preferences>): SettingsRepository =
        SettingsRepository(dataStore)

    @Provides
    @Singleton
    fun provideSubwayDataRepository(database: SubwayBellDatabase): SubwayDataRepository =
        SubwayDataRepository(database)

    @Provides
    @Singleton
    fun provideSubwayArchiveRepository(
        dataRepository: SubwayDataRepository,
        settingsRepository: SettingsRepository,
    ): SubwayArchiveRepository =
        SubwayArchiveRepository(dataRepository, settingsRepository)

    @Provides
    @Singleton
    fun provideDefaultArchiveReader(
        @ApplicationContext context: Context,
    ): DefaultArchiveReader =
        AssetDefaultArchiveReader(context)

    @Provides
    @Singleton
    fun provideDefaultArchiveImportGateway(
        dataRepository: SubwayDataRepository,
        archiveRepository: SubwayArchiveRepository,
    ): DefaultArchiveImportGateway =
        RepositoryDefaultArchiveImportGateway(dataRepository, archiveRepository)

    @Provides
    @Singleton
    fun provideDefaultArchiveInstaller(
        reader: DefaultArchiveReader,
        importGateway: DefaultArchiveImportGateway,
        settingsRepository: SettingsRepository,
    ): DefaultArchiveInstaller =
        DefaultArchiveInstaller(reader, importGateway, settingsRepository)

    @Provides
    @Singleton
    fun provideDirectionOverrideRepository(dao: SubwayBellDao): DirectionOverrideRepository =
        RoomDirectionOverrideRepository(dao)
}
