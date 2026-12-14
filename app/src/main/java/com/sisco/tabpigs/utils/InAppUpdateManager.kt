package com.sisco.tabpigs.utils

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

class InAppUpdateManager(
    activity: ComponentActivity,
    private val updateLauncher: ActivityResultLauncher<IntentSenderRequest>
) {
    private val appUpdateManager = AppUpdateManagerFactory.create(activity.applicationContext)

    var isUpdateReadyToInstall by mutableStateOf(false)
        private set

    private var hasCheckedInSession = false
    private var isDismissedInSession = false

    private val installStateListener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED && !isDismissedInSession) {
            isUpdateReadyToInstall = true
        }
    }

    init {
        appUpdateManager.registerListener(installStateListener)
    }

    fun checkForFlexibleUpdate() {
        if (hasCheckedInSession) return
        hasCheckedInSession = true

        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { appUpdateInfo ->
                if (appUpdateInfo.installStatus() == InstallStatus.DOWNLOADED) {
                    if (!isDismissedInSession) {
                        isUpdateReadyToInstall = true
                    }
                } else if (
                    appUpdateInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                    appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
                ) {
                    appUpdateManager.startUpdateFlowForResult(
                        appUpdateInfo,
                        updateLauncher,
                        AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
                    )
                }
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Skip in-app update check: ${e.message}")
            }
    }

    fun checkDownloadedOnResume() {
        if (isDismissedInSession) return

        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { appUpdateInfo ->
                if (appUpdateInfo.installStatus() == InstallStatus.DOWNLOADED) {
                    isUpdateReadyToInstall = true
                }
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Skip resume update check: ${e.message}")
            }
    }

    fun completeUpdate() {
        isUpdateReadyToInstall = false
        appUpdateManager.completeUpdate()
    }

    fun dismissUpdateBanner() {
        isDismissedInSession = true
        isUpdateReadyToInstall = false
    }

    fun release() {
        appUpdateManager.unregisterListener(installStateListener)
    }

    companion object {
        private const val TAG = "InAppUpdateManager"
    }
}
