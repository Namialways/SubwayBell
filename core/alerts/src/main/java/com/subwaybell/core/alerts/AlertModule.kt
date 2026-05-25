package com.subwaybell.core.alerts

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AlertModule {
    @Binds
    @Singleton
    abstract fun bindAlertPlayer(player: AndroidAlertPlayer): AlertPlayer
}
