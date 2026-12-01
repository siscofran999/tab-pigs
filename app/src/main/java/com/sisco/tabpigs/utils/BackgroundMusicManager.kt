package com.sisco.tabpigs.utils

import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sisco.tabpigs.R

@Composable
fun BackgroundMusicManager(
    isGameRunning: Boolean,
    isMuted: Boolean,
    isBossBattle: Boolean = false
) {
    if (LocalInspectionMode.current) return

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentIsGameRunning by rememberUpdatedState(isGameRunning)
    val currentIsMuted by rememberUpdatedState(isMuted)
    val currentIsBossBattle by rememberUpdatedState(isBossBattle)

    val normalPlayer = remember {
        MediaPlayer.create(context, R.raw.sonican_bright_sun)?.apply {
            isLooping = true
        }
    }

    val bossPlayer = remember {
        MediaPlayer.create(context, R.raw.boss_battle_music)?.apply {
            isLooping = true
        }
    }

    fun syncPlayback(gameRunning: Boolean, bossBattle: Boolean, muted: Boolean) {
        if (muted) {
            if (normalPlayer?.isPlaying == true) normalPlayer.pause()
            if (bossPlayer?.isPlaying == true) bossPlayer.pause()
            return
        }

        if (bossBattle) {
            // Matikan sementara BGM normal saat masuk arena Boss
            if (normalPlayer?.isPlaying == true) {
                normalPlayer.pause()
            }
            bossPlayer?.let { player ->
                player.setVolume(0.25f, 0.25f)
                if (!player.isPlaying) {
                    player.start()
                }
            }
        } else {
            // Matikan musik Boss dan nyalakan kembali BGM normal setelah keluar arena Boss
            if (bossPlayer?.isPlaying == true) {
                bossPlayer.pause()
            }
            normalPlayer?.let { player ->
                val volume = if (gameRunning) 0.1f else 0.3f
                player.setVolume(volume, volume)
                if (!player.isPlaying) {
                    player.start()
                }
            }
        }
    }

    // Mulai ulang musik Boss dari awal setiap kali baru masuk arena Boss
    LaunchedEffect(isBossBattle) {
        if (isBossBattle) {
            bossPlayer?.seekTo(0)
        }
    }

    LaunchedEffect(isGameRunning, isBossBattle, isMuted) {
        syncPlayback(
            gameRunning = isGameRunning,
            bossBattle = isBossBattle,
            muted = isMuted
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    syncPlayback(
                        gameRunning = currentIsGameRunning,
                        bossBattle = currentIsBossBattle,
                        muted = currentIsMuted
                    )
                }

                Lifecycle.Event.ON_PAUSE -> {
                    if (normalPlayer?.isPlaying == true) normalPlayer.pause()
                    if (bossPlayer?.isPlaying == true) bossPlayer.pause()
                }

                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            normalPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
            bossPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
    }
}
