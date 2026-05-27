package com.subwaybell.feature.session

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

interface SessionServiceStarter {
    fun start(routeId: String)

    fun stop()
}

class AndroidSessionServiceStarter @Inject constructor(
    @ApplicationContext private val context: Context,
) : SessionServiceStarter {
    override fun start(routeId: String) {
        RouteSessionService.start(context, routeId)
    }

    override fun stop() {
        RouteSessionService.stop(context)
    }
}
