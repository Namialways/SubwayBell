package com.subwaybell.feature.session

import com.subwaybell.core.alerts.AlertPlayer
import com.subwaybell.core.domain.session.RouteSegment
import com.subwaybell.core.domain.session.RouteSessionEffect
import com.subwaybell.core.domain.session.RouteSessionEngine
import com.subwaybell.core.domain.session.RouteSessionEvent
import com.subwaybell.core.domain.session.RouteSessionState
import com.subwaybell.core.domain.session.SessionPhase
import com.subwaybell.core.domain.session.TransferLocationSample
import com.subwaybell.core.domain.model.ReminderSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Singleton
class RouteSessionController @Inject constructor(
    private val alertPlayer: AlertPlayer,
) {
    private val engine = RouteSessionEngine()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutableState = MutableStateFlow(RouteSessionState.idle())
    private var tickerJob: Job? = null

    val state: StateFlow<RouteSessionState> = mutableState.asStateFlow()

    fun start(routeId: String, startedAtEpochMillis: Long = System.currentTimeMillis()) {
        dispatch(RouteSessionEvent.StartRoute(routeId, startedAtEpochMillis))
        startTicker()
    }

    fun loadRouteData(
        settings: ReminderSettings,
        segments: List<RouteSegment>,
        calendarProfileId: String,
    ) {
        dispatch(
            RouteSessionEvent.DataLoaded(
                settings = settings,
                segments = segments,
                calendarProfileId = calendarProfileId,
            ),
        )
    }

    fun onStationProgress(stationId: String, observedAtEpochMillis: Long? = null) {
        dispatch(
            RouteSessionEvent.StationProgress(
                stationId = stationId,
                observedAtEpochMillis = observedAtEpochMillis,
            ),
        )
    }

    fun onTransferLocationSample(sample: TransferLocationSample) {
        dispatch(RouteSessionEvent.TransferLocationSampled(sample))
        if (mutableState.value.phase == SessionPhase.TransferConfirmed) {
            dispatch(RouteSessionEvent.NextSegmentStarted)
        }
    }

    fun onLocationUnavailable() {
        dispatch(RouteSessionEvent.LocationUnavailable)
    }

    fun onDestinationReached() {
        dispatch(RouteSessionEvent.DestinationReached)
    }

    fun reportFatalDataError(message: String) {
        dispatch(RouteSessionEvent.FatalDataError(message))
    }

    fun pause() {
        dispatch(RouteSessionEvent.Pause)
    }

    fun resume() {
        dispatch(RouteSessionEvent.Resume)
    }

    fun stop() {
        tickerJob?.cancel()
        tickerJob = null
        alertPlayer.stop()
        mutableState.value = RouteSessionState.idle()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                delay(TickIntervalMillis)
                dispatch(RouteSessionEvent.TimeTick(System.currentTimeMillis()))
            }
        }
    }

    @Synchronized
    private fun dispatch(event: RouteSessionEvent) {
        val transition = engine.reduce(mutableState.value, event)
        mutableState.value = transition.newState
        applyEffects(transition.effects)
    }

    private fun applyEffects(effects: List<RouteSessionEffect>) {
        effects.forEach { effect ->
            when (effect) {
                is RouteSessionEffect.PlayTransferAlert -> alertPlayer.playTransferAlert(effect.mode)
                is RouteSessionEffect.PlayDestinationAlert -> alertPlayer.playDestinationAlert(effect.mode)
                RouteSessionEffect.EnableTransferLocationCorrection -> dispatch(RouteSessionEvent.ArriveTransferWindow)
                RouteSessionEffect.EnableDestinationLocationCorrection -> Unit
                RouteSessionEffect.UseTimetableFallback -> Unit
            }
        }
    }

    private companion object {
        const val TickIntervalMillis = 15_000L
    }
}
