package com.dogwalkmap.app.location

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.dogwalkmap.app.DogWalkApp
import com.dogwalkmap.app.MainActivity
import com.dogwalkmap.app.R
import com.dogwalkmap.app.data.Walk
import com.dogwalkmap.app.data.WalkPoint
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Foreground service that records GPS points for the active walk into Room.
 * It is only started while the app is on screen (user taps "Start walk"), which keeps
 * recording when the screen turns off without needing background-location permission.
 */
class WalkTrackingService : LifecycleService() {

    companion object {
        private const val CHANNEL_ID = "walk_tracking"
        private const val NOTIFICATION_ID = 42
        private const val ACTION_START = "start"
        private const val ACTION_STOP = "stop"
        /** Ignore fixes worse than this (meters) and moves shorter than MIN_STEP to reduce GPS jitter. */
        private const val MAX_ACCURACY_M = 35f
        private const val MIN_STEP_M = 3.0

        private val _activeWalkId = MutableStateFlow<Long?>(null)
        val activeWalkId: StateFlow<Long?> = _activeWalkId

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context, Intent(context, WalkTrackingService::class.java).setAction(ACTION_START)
            )
        }

        fun stop(context: Context) {
            context.startService(Intent(context, WalkTrackingService::class.java).setAction(ACTION_STOP))
        }
    }

    private val fused by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private val db by lazy { (application as DogWalkApp).container.database }

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val walkId = _activeWalkId.value ?: return
            lifecycleScope.launch {
                val dao = db.walkDao()
                for (loc in result.locations) {
                    if (loc.hasAccuracy() && loc.accuracy > MAX_ACCURACY_M) continue
                    val last = dao.lastPoint(walkId)
                    val step = last?.let {
                        GeoUtils.distanceMeters(it.latitude, it.longitude, loc.latitude, loc.longitude)
                    } ?: 0.0
                    if (last != null && step < MIN_STEP_M) continue
                    dao.insertPoint(WalkPoint(walkId = walkId, latitude = loc.latitude, longitude = loc.longitude, timestamp = loc.time))
                    dao.get(walkId)?.let { w -> dao.update(w.copy(distanceMeters = w.distanceMeters + step)) }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_STOP -> stopWalk()
            else -> startWalk()
        }
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission") // permission is checked in the UI before starting
    private fun startWalk() {
        createChannel()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), type)

        lifecycleScope.launch {
            val dao = db.walkDao()
            val walk = dao.findActive() ?: run {
                val id = dao.insert(Walk(name = "Walk " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date())))
                dao.get(id)!!
            }
            _activeWalkId.value = walk.id
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4_000L)
                .setMinUpdateDistanceMeters(MIN_STEP_M.toFloat())
                .build()
            fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
        }
    }

    private fun stopWalk() {
        fused.removeLocationUpdates(callback)
        val id = _activeWalkId.value
        lifecycleScope.launch {
            val dao = db.walkDao()
            val walk = id?.let { dao.get(it) } ?: dao.findActive()
            walk?.let { dao.update(it.copy(endedAt = System.currentTimeMillis())) }
            _activeWalkId.value = null
            ServiceCompat.stopForeground(this@WalkTrackingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        fused.removeLocationUpdates(callback)
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, getString(R.string.walk_channel_name), NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.walk_notification_title))
            .setContentText(getString(R.string.walk_notification_text))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
    }
}
