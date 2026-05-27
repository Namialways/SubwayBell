package com.subwaybell.feature.editor

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class EditorModule {
    @Binds
    abstract fun bindLineEditorRepository(
        repository: DefaultLineEditorRepository,
    ): LineEditorRepository

    @Binds
    abstract fun bindTimetableEditorRepository(
        repository: DefaultTimetableEditorRepository,
    ): TimetableEditorRepository
}
