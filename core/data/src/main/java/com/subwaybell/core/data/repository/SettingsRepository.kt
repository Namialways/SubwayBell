package com.subwaybell.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.CalendarMode
import com.subwaybell.core.domain.model.ReminderSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
) {
    val reminderSettings: Flow<ReminderSettings> = dataStore.data.map { preferences ->
        ReminderSettings(
            advanceStationCount = preferences[Keys.AdvanceStationCount]
                ?: ReminderSettings.default().advanceStationCount,
            transferAlertMode = preferences[Keys.TransferAlertMode]?.toAlertMode()
                ?: ReminderSettings.default().transferAlertMode,
            destinationAlertMode = preferences[Keys.DestinationAlertMode]?.toAlertMode()
                ?: ReminderSettings.default().destinationAlertMode,
            enableTransferLocationCorrection = preferences[Keys.EnableTransferLocationCorrection]
                ?: ReminderSettings.default().enableTransferLocationCorrection,
            enableDestinationLocationCorrection = preferences[Keys.EnableDestinationLocationCorrection]
                ?: ReminderSettings.default().enableDestinationLocationCorrection,
            calendarMode = preferences[Keys.CalendarMode]?.toCalendarMode()
                ?: ReminderSettings.default().calendarMode,
            locationTickSeconds = preferences[Keys.LocationTickSeconds]
                ?: ReminderSettings.default().locationTickSeconds,
        )
    }

    val lastUsedRouteId: Flow<String?> = dataStore.data.map { it[Keys.LastUsedRouteId] }

    val manualCalendarOverride: Flow<CalendarMode?> = dataStore.data.map {
        it[Keys.ManualCalendarOverride]?.toCalendarMode()
    }

    val pendingArchiveImportJson: Flow<String?> = dataStore.data.map { it[Keys.PendingArchiveImportJson] }

    val installedDefaultArchiveHash: Flow<String?> = dataStore.data.map { it[Keys.InstalledDefaultArchiveHash] }

    suspend fun updateReminderSettings(settings: ReminderSettings) {
        dataStore.edit { preferences ->
            preferences[Keys.AdvanceStationCount] = settings.advanceStationCount
            preferences[Keys.TransferAlertMode] = settings.transferAlertMode.name
            preferences[Keys.DestinationAlertMode] = settings.destinationAlertMode.name
            preferences[Keys.EnableTransferLocationCorrection] = settings.enableTransferLocationCorrection
            preferences[Keys.EnableDestinationLocationCorrection] = settings.enableDestinationLocationCorrection
            preferences[Keys.CalendarMode] = settings.calendarMode.name
            preferences[Keys.LocationTickSeconds] = settings.locationTickSeconds
        }
    }

    suspend fun updateLastUsedRouteId(routeId: String?) {
        dataStore.edit { preferences ->
            if (routeId == null) {
                preferences.remove(Keys.LastUsedRouteId)
            } else {
                preferences[Keys.LastUsedRouteId] = routeId
            }
        }
    }

    suspend fun updateManualCalendarOverride(calendarMode: CalendarMode?) {
        dataStore.edit { preferences ->
            if (calendarMode == null) {
                preferences.remove(Keys.ManualCalendarOverride)
            } else {
                preferences[Keys.ManualCalendarOverride] = calendarMode.name
            }
        }
    }

    suspend fun markPendingArchiveImport(rawJson: String) {
        dataStore.edit { preferences ->
            preferences[Keys.PendingArchiveImportJson] = rawJson
        }
    }

    suspend fun clearPendingArchiveImport() {
        dataStore.edit { preferences ->
            preferences.remove(Keys.PendingArchiveImportJson)
        }
    }

    suspend fun markDefaultArchiveInstalled(contentHash: String) {
        dataStore.edit { preferences ->
            preferences[Keys.InstalledDefaultArchiveHash] = contentHash
        }
    }

    suspend fun clearDefaultArchiveInstalled() {
        dataStore.edit { preferences ->
            preferences.remove(Keys.InstalledDefaultArchiveHash)
        }
    }

    private fun String.toAlertMode(): AlertMode =
        runCatching { AlertMode.valueOf(this) }.getOrDefault(AlertMode.Vibrate)

    private fun String.toCalendarMode(): CalendarMode =
        runCatching { CalendarMode.valueOf(this) }.getOrDefault(CalendarMode.Auto)

    private object Keys {
        val AdvanceStationCount = intPreferencesKey("advance_station_count")
        val TransferAlertMode = stringPreferencesKey("transfer_alert_mode")
        val DestinationAlertMode = stringPreferencesKey("destination_alert_mode")
        val EnableTransferLocationCorrection = booleanPreferencesKey("enable_transfer_location_correction")
        val EnableDestinationLocationCorrection = booleanPreferencesKey("enable_destination_location_correction")
        val CalendarMode = stringPreferencesKey("calendar_mode")
        val LocationTickSeconds = intPreferencesKey("location_tick_seconds")
        val LastUsedRouteId = stringPreferencesKey("last_used_route_id")
        val ManualCalendarOverride = stringPreferencesKey("manual_calendar_override")
        val PendingArchiveImportJson = stringPreferencesKey("pending_archive_import_json")
        val InstalledDefaultArchiveHash = stringPreferencesKey("installed_default_archive_hash")
    }
}
