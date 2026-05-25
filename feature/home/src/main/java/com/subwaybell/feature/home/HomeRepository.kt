package com.subwaybell.feature.home

import com.subwaybell.core.data.repository.SettingsRepository
import com.subwaybell.core.data.repository.SubwayDataRepository
import com.subwaybell.core.domain.model.RoutePreset
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

interface HomeRepository {
    val lastUsedRouteId: Flow<String?>

    suspend fun getRoutePresets(): List<RoutePreset>

    suspend fun updateLastUsedRouteId(routeId: String?)
}

class DefaultHomeRepository @Inject constructor(
    private val dataRepository: SubwayDataRepository,
    private val settingsRepository: SettingsRepository,
) : HomeRepository {
    override val lastUsedRouteId: Flow<String?> = settingsRepository.lastUsedRouteId

    override suspend fun getRoutePresets(): List<RoutePreset> =
        dataRepository.getRoutePresets()

    override suspend fun updateLastUsedRouteId(routeId: String?) {
        settingsRepository.updateLastUsedRouteId(routeId)
    }
}
