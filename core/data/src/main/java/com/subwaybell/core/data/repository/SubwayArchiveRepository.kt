package com.subwaybell.core.data.repository

import com.subwaybell.core.data.json.SubwayBellArchive
import kotlinx.coroutines.flow.first

class SubwayArchiveRepository(
    private val dataRepository: SubwayDataRepository,
    private val settingsRepository: SettingsRepository,
) {
    suspend fun importArchive(archive: SubwayBellArchive) {
        dataRepository.replaceWithArchive(archive)
        settingsRepository.updateReminderSettings(SubwayArchiveMapper.run { archive.settings.toDomain() })
    }

    suspend fun exportArchive(exportedAt: String): SubwayBellArchive =
        dataRepository.exportArchive(
            exportedAt = exportedAt,
            settings = settingsRepository.reminderSettings.first(),
        )
}
