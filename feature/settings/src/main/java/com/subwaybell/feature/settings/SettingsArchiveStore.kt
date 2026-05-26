package com.subwaybell.feature.settings

import com.subwaybell.core.data.json.SubwayBellArchive
import com.subwaybell.core.data.repository.SubwayArchiveRepository
import javax.inject.Inject

interface SettingsArchiveStore {
    suspend fun exportArchive(exportedAt: String): SubwayBellArchive

    suspend fun importArchive(archive: SubwayBellArchive)
}

class DefaultSettingsArchiveStore @Inject constructor(
    private val repository: SubwayArchiveRepository,
) : SettingsArchiveStore {
    override suspend fun exportArchive(exportedAt: String): SubwayBellArchive =
        repository.exportArchive(exportedAt)

    override suspend fun importArchive(archive: SubwayBellArchive) {
        repository.importArchive(archive)
    }
}
