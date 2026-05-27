package com.subwaybell.feature.session

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class SessionModule {
    @Binds
    abstract fun bindSessionServiceStarter(
        starter: AndroidSessionServiceStarter,
    ): SessionServiceStarter

    @Binds
    abstract fun bindSessionPermissionReader(
        permissionManager: SessionPermissionManager,
    ): SessionPermissionReader
}
