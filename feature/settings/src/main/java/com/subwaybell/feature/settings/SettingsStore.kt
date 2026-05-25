package com.subwaybell.feature.settings

import com.subwaybell.core.data.repository.SettingsRepository
import com.subwaybell.core.domain.model.ReminderSettings
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

interface SettingsStore {
    val reminderSettings: Flow<ReminderSettings>

    suspend fun updateReminderSettings(settings: ReminderSettings)
}

class DefaultSettingsStore @Inject constructor(
    private val repository: SettingsRepository,
) : SettingsStore {
    override val reminderSettings: Flow<ReminderSettings> = repository.reminderSettings

    override suspend fun updateReminderSettings(settings: ReminderSettings) {
        repository.updateReminderSettings(settings)
    }
}
