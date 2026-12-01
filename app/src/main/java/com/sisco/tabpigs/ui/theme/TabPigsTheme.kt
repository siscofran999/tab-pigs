package com.sisco.tabpigs.ui.theme

import android.app.Activity
import android.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.sisco.tabpigs.R


@Composable
fun TabPigsTheme(
    content: @Composable () -> Unit
) {

    val gameWhite = colorResource(id = R.color.white)
    val gameBlack = colorResource(id = R.color.black)

    val gameColorScheme = lightColorScheme(
        background = gameWhite,
        surface = gameWhite,
        onPrimary = gameWhite,
        onSecondary = gameBlack,
        onBackground = gameBlack,
        onSurface = gameBlack
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
//            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = true
            WindowCompat.setDecorFitsSystemWindows(window, false)

            // 2. Sembunyikan status bar (jam/baterai) & navigation bar bawah
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    MaterialTheme(
        colorScheme = gameColorScheme,
        typography = Typography,
        content = content
    )
}