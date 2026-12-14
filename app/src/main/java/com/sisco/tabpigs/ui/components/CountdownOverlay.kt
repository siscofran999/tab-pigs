package com.sisco.tabpigs.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sisco.tabpigs.R
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun CountdownOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var countdownValue by remember { mutableIntStateOf(3) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (countdownValue > 0) countdownValue.toString() else stringResource(R.string.tap_tap),
            color = Color.White,
            fontSize = 90.sp,
            fontWeight = FontWeight.Bold
        )
    }

    LaunchedEffect(Unit) {
        while (countdownValue > 0) {
            delay(1000.milliseconds)
            countdownValue -= 1
        }
        delay(500.milliseconds)
        onFinished()
    }
}
