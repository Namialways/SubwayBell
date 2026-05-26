package com.subwaybell.core.data.repository

import com.subwaybell.core.data.json.SubwayBellArchive
import com.subwaybell.core.data.json.SubwayBellJsonCodec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SubwayArchiveRepository(
    private val dataRepository: SubwayDataRepository,
    private val settingsRepository: SettingsRepository,
    private val codec: SubwayBellJsonCodec = SubwayBellJsonCodec(),
) {
    private val importMutex = Mutex()

    suspend fun importArchive(archive: SubwayBellArchive) = importMutex.withLock {
        val errors = dataRepository.validateArchive(archive)
        require(errors.isEmpty()) {
            errors.joinToString(separator = "\n", prefix = "Invalid subway archive:\n")
        }

        settingsRepository.markPendingArchiveImport(codec.encode(archive))
        applyArchive(archive)
        settingsRepository.clearPendingArchiveImport()
    }

    suspend fun recoverPendingImportIfNeeded(): Boolean = importMutex.withLock {
        recoverPendingImportIfNeededLocked()
    }

    suspend fun exportArchive(exportedAt: String): SubwayBellArchive = importMutex.withLock {
        recoverPendingImportIfNeededLocked()
        dataRepository.exportArchive(
            exportedAt = exportedAt,
            settings = settingsRepository.reminderSettings.first(),
        )
    }

    private suspend fun recoverPendingImportIfNeededLocked(): Boolean {
        val pendingJson = settingsRepository.pendingArchiveImportJson.first() ?: return false
        applyArchive(codec.decode(pendingJson))
        settingsRepository.clearPendingArchiveImport()
        return true
    }

    private suspend fun applyArchive(archive: SubwayBellArchive) {
        dataRepository.replaceWithArchive(archive)
        settingsRepository.updateReminderSettings(SubwayArchiveMapper.run { archive.settings.toDomain() })
    }
}
