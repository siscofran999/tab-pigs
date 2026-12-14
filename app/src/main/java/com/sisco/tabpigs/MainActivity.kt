package com.sisco.tabpigs

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.sisco.tabpigs.navigation.GameNavigation
import com.sisco.tabpigs.ui.theme.TabPigsTheme
import com.sisco.tabpigs.utils.InAppUpdateManager

class MainActivity : ComponentActivity() {

    private lateinit var inAppUpdateManager: InAppUpdateManager

    private val updateResultLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { /* Jika pengguna membatalkan dialog update, aplikasi tetap berjalan normal */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        inAppUpdateManager = InAppUpdateManager(this, updateResultLauncher)
        inAppUpdateManager.checkForFlexibleUpdate()

        setContent {
            TabPigsTheme {
                GameNavigation(
                    isUpdateDownloaded = inAppUpdateManager.isUpdateReadyToInstall,
                    onRestartToUpdate = { inAppUpdateManager.completeUpdate() },
                    onDismissUpdateSnackbar = { inAppUpdateManager.dismissUpdateBanner() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        inAppUpdateManager.checkDownloadedOnResume()
    }

    override fun onDestroy() {
        inAppUpdateManager.release()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            WindowCompat.getInsetsController(window, window.decorView)
                .hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}
