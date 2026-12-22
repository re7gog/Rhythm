package ru.tguproj.rhythm

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.arkivanov.decompose.retainedComponent
import ru.tguproj.rhythm.data.reminder.AndroidNotificationPermissionController
import ru.tguproj.rhythm.data.reminder.AndroidPermissionHost
import ru.tguproj.rhythm.data.reminder.AndroidReminderContract
import ru.tguproj.rhythm.di.AppGraph

class MainActivity : ComponentActivity(), AndroidPermissionHost {

    private lateinit var appGraph: AppGraph

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        androidPermissionController()?.onPermissionResult(isGranted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        appGraph = (application as RhythmApplication).appGraph
        androidPermissionController()?.attachHost(this)
        handleIncomingIntent(intent)

        val rootComponent = retainedComponent { componentContext ->
            appGraph.rootComponentFactory.create(componentContext)
        }

        setContent {
            App(rootComponent = rootComponent)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        appGraph.appForegroundSignals.notifyAppResumed()
    }

    override fun onDestroy() {
        androidPermissionController()?.detachHost(
            permissionHost = this,
            isChangingConfigurations = isChangingConfigurations,
        )
        super.onDestroy()
    }

    override fun shouldShowNotificationRationale(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            false
        }

    override fun launchNotificationPermissionRequest() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            androidPermissionController()?.onPermissionResult(true)
        }
    }

    private fun androidPermissionController(): AndroidNotificationPermissionController? =
        appGraph.notificationPermissionController as? AndroidNotificationPermissionController

    private fun handleIncomingIntent(incomingIntent: Intent?) {
        val taskId = AndroidReminderContract.extractValidatedOpenTaskId(incomingIntent) ?: return
        incomingIntent?.removeExtra(AndroidReminderContract.EXTRA_OPEN_TASK_ID)
        appGraph.pendingTaskNavigator.requestOpenTask(taskId)
    }
}
