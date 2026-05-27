package com.subwaybell.feature.session

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.subwaybell.core.domain.session.SessionPhase
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@AndroidEntryPoint
class RouteSessionService : Service() {
    @Inject lateinit var controller: RouteSessionController
    @Inject lateinit var permissionManager: SessionPermissionManager
    @Inject lateinit var planRepository: DefaultSessionPlanRepository
    @Inject lateinit var locationCoordinator: SessionLocationCorrectionCoordinator
    @Inject lateinit var progressFormatter: SessionProgressFormatter

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var stationLocations: Map<String, SessionStationLocation> = emptyMap()
    @Volatile private var foregroundStarted: Boolean = false
    private var locationCoordinatorJob: Job? = null
    private var notificationJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        notificationJob = serviceScope.launch {
            controller.state.collect { state ->
                if (foregroundStarted && state.phase != SessionPhase.Idle) {
                    val summary = progressFormatter.format(state)
                    updateNotification(summary.title, summary.text)
                }
            }
        }
        locationCoordinatorJob = locationCoordinator.start(
            scope = serviceScope,
            states = controller.state,
            stationLocations = { stationLocations },
            onStationProgress = { observation ->
                controller.onStationProgress(observation.stationId, observation.observedAtEpochMillis)
            },
            onTransferSample = controller::onTransferLocationSample,
            onDestinationReached = controller::onDestinationReached,
            onLocationUnavailable = controller::onLocationUnavailable,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_STOP -> {
                stopSession()
                START_NOT_STICKY
            }
            else -> {
                stopSelf(startId)
                START_NOT_STICKY
            }
        }
    }

    override fun onDestroy() {
        locationCoordinatorJob?.cancel()
        locationCoordinatorJob = null
        notificationJob?.cancel()
        notificationJob = null
        serviceScope.cancel()
        controller.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun handleStart(intent: Intent): Int {
        val routeId = intent.getStringExtra(EXTRA_ROUTE_ID)
        if (routeId.isNullOrBlank() || !permissionManager.currentStatus().canStartWhileVisible) {
            stopSelf()
            return START_NOT_STICKY
        }

        controller.start(routeId)
        startForegroundCompat(buildNotification("Preparing route", "Commute reminder is running"))
        serviceScope.launch {
            runCatching {
                planRepository.buildRouteSessionData(routeId)
            }.onSuccess { data ->
                stationLocations = data.stationLocations
                val plan = data.plan
                controller.loadRouteData(
                    settings = plan.settings,
                    segments = plan.segments,
                    calendarProfileId = plan.calendarProfileId,
                )
            }.onFailure { error ->
                val message = error.message ?: "Unable to load route data"
                controller.reportFatalDataError(message)
                startForegroundCompat(buildNotification("Route data error", message))
            }
        }
        return START_STICKY
    }

    private fun stopSession() {
        controller.stop()
        stopForegroundCompat()
        stopSelf()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        foregroundStarted = true
    }

    private fun stopForegroundCompat() {
        foregroundStarted = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun updateNotification(title: String, text: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(title, text))
    }

    private fun buildNotification(title: String, text: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(launchPendingIntent())
            .addAction(
                android.R.drawable.ic_media_pause,
                "Stop",
                servicePendingIntent(ACTION_STOP, null),
            )
            .build()

    private fun launchPendingIntent(): PendingIntent? {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        return PendingIntent.getActivity(
            this,
            REQUEST_OPEN_APP,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun servicePendingIntent(action: String, routeId: String?): PendingIntent {
        val intent = Intent(this, RouteSessionService::class.java).apply {
            this.action = action
            if (routeId != null) putExtra(EXTRA_ROUTE_ID, routeId)
        }
        return PendingIntent.getService(
            this,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Commute reminder",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shows the active subway reminder session"
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        private const val ACTION_START = "com.subwaybell.feature.session.START"
        private const val ACTION_STOP = "com.subwaybell.feature.session.STOP"
        private const val EXTRA_ROUTE_ID = "route_id"
        private const val CHANNEL_ID = "commute_session"
        private const val NOTIFICATION_ID = 1001
        private const val REQUEST_OPEN_APP = 2001

        fun start(context: Context, routeId: String) {
            val intent = Intent(context, RouteSessionService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ROUTE_ID, routeId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, RouteSessionService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
