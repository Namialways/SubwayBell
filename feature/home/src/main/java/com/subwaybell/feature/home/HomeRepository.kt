package com.subwaybell.feature.home

import com.subwaybell.core.data.repository.SettingsRepository
import com.subwaybell.core.data.repository.RoutePresetDraft
import com.subwaybell.core.data.repository.SaveRoutePresetResult
import com.subwaybell.core.data.repository.SubwayDataRepository
import com.subwaybell.core.domain.model.RoutePreset
import com.subwaybell.core.domain.model.Station
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

interface HomeRepository {
    val lastUsedRouteId: Flow<String?>

    suspend fun getRoutePresets(): List<RoutePreset>

    suspend fun getRoutePreset(routeId: String): RoutePreset?

    suspend fun getStations(): List<Station>

    suspend fun searchStations(query: String, limit: Int = 30): List<Station>

    suspend fun saveRoutePreset(draft: RoutePresetDraft): SaveRoutePresetResult

    suspend fun deleteRoutePreset(routeId: String)

    suspend fun updateLastUsedRouteId(routeId: String?)
}

class DefaultHomeRepository @Inject constructor(
    private val dataRepository: SubwayDataRepository,
    private val settingsRepository: SettingsRepository,
) : HomeRepository {
    override val lastUsedRouteId: Flow<String?> = settingsRepository.lastUsedRouteId

    override suspend fun getRoutePresets(): List<RoutePreset> =
        dataRepository.getRoutePresets()

    override suspend fun getRoutePreset(routeId: String): RoutePreset? =
        dataRepository.getRoutePreset(routeId)

    override suspend fun getStations(): List<Station> =
        dataRepository.getStations()

    override suspend fun searchStations(query: String, limit: Int): List<Station> =
        dataRepository.searchStations(query, limit)

    override suspend fun saveRoutePreset(draft: RoutePresetDraft): SaveRoutePresetResult =
        dataRepository.saveRoutePreset(draft)

    override suspend fun deleteRoutePreset(routeId: String) {
        dataRepository.deleteRoutePreset(routeId)
    }

    override suspend fun updateLastUsedRouteId(routeId: String?) {
        settingsRepository.updateLastUsedRouteId(routeId)
    }
}
