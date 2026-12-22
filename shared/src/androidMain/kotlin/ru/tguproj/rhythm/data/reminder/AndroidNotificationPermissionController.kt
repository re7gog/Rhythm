package ru.tguproj.rhythm.data.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.tguproj.rhythm.domain.model.NotificationPermissionStatus
import ru.tguproj.rhythm.domain.reminder.NotificationPermissionController

interface AndroidPermissionHost {
    fun shouldShowNotificationRationale(): Boolean
    fun launchNotificationPermissionRequest()
}

class AndroidNotificationPermissionController(
    context: Context,
) : NotificationPermissionController {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val requestMutex = Mutex()

    @Volatile
    private var host: AndroidPermissionHost? = null

    @Volatile
    private var pendingRequest: CompletableDeferred<Boolean>? = null

    fun attachHost(permissionHost: AndroidPermissionHost) {
        host = permissionHost
    }

    fun detachHost(permissionHost: AndroidPermissionHost, isChangingConfigurations: Boolean) {
        if (host === permissionHost) {
            host = null
        }
        if (!isChangingConfigurations) {
            pendingRequest?.complete(false)
            pendingRequest = null
        }
    }

    fun onPermissionResult(isGranted: Boolean) {
        val deferred = pendingRequest
        pendingRequest = null
        deferred?.complete(isGranted)
    }

    override suspend fun getPermissionStatus(): NotificationPermissionStatus =
        queryCurrentStatus()

    override suspend fun requestPermission(): NotificationPermissionStatus = requestMutex.withLock {
        val current = queryCurrentStatus()
        if (current == NotificationPermissionStatus.GRANTED) {
            return@withLock NotificationPermissionStatus.GRANTED
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return@withLock current
        }

        val currentHost = host ?: return@withLock current
        val deferred = CompletableDeferred<Boolean>()
        pendingRequest = deferred
        mainHandler.post {
            try {
                currentHost.launchNotificationPermissionRequest()
            } catch (_: Throwable) {
                onPermissionResult(false)
            }
        }

        val granted = deferred.await()
        if (granted) {
            val manager = appContext.getSystemService(NotificationManager::class.java)
            if (manager?.areNotificationsEnabled() == true) {
                NotificationPermissionStatus.GRANTED
            } else {
                NotificationPermissionStatus.DENIED_PERMANENTLY
            }
        } else {
            val shouldShowRationale = host?.shouldShowNotificationRationale() == true
            if (shouldShowRationale) {
                NotificationPermissionStatus.DENIED
            } else {
                NotificationPermissionStatus.DENIED_PERMANENTLY
            }
        }
    }

    override fun openNotificationSettings() {
        val primaryIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, appContext.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            appDetailsIntent()
        }
        startSettingsSafely(primaryIntent)
    }

    override fun canScheduleExactAlarms(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    override fun openExactAlarmSettings() {
        val primaryIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.fromParts("package", appContext.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            appDetailsIntent()
        }
        startSettingsSafely(primaryIntent)
    }

    private fun queryCurrentStatus(): NotificationPermissionStatus {
        val manager = appContext.getSystemService(NotificationManager::class.java)
        val notificationsEnabled = manager?.areNotificationsEnabled() ?: true

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return if (notificationsEnabled) {
                NotificationPermissionStatus.GRANTED
            } else {
                NotificationPermissionStatus.DENIED_PERMANENTLY
            }
        }

        val isGranted = appContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (isGranted) {
            return if (notificationsEnabled) {
                NotificationPermissionStatus.GRANTED
            } else {
                NotificationPermissionStatus.DENIED_PERMANENTLY
            }
        }

        return if (host?.shouldShowNotificationRationale() == true) {
            NotificationPermissionStatus.DENIED
        } else {
            NotificationPermissionStatus.NOT_DETERMINED
        }
    }

    private fun appDetailsIntent(): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", appContext.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    private fun startSettingsSafely(primaryIntent: Intent) {
        try {
            appContext.startActivity(primaryIntent)
        } catch (_: ActivityNotFoundException) {
            try {
                appContext.startActivity(appDetailsIntent())
            } catch (_: Throwable) {
                // Ignore if no settings activity can resolve the fallback intent
            }
        } catch (_: SecurityException) {
            try {
                appContext.startActivity(appDetailsIntent())
            } catch (_: Throwable) {
                // Ignore if settings activity cannot be opened
            }
        }
    }
}
