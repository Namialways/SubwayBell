package com.subwaybell.feature.settings

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SettingsModule {
    @Binds
    @Singleton
    abstract fun bindSettingsStore(store: DefaultSettingsStore): SettingsStore

    @Binds
    @Singleton
    abstract fun bindSettingsArchiveStore(store: DefaultSettingsArchiveStore): SettingsArchiveStore
}
