package com.sisco.tabpigs.ui.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sisco.tabpigs.ui.components.BossArenaBoard
import com.sisco.tabpigs.ui.components.BossHitFloatingText
import com.sisco.tabpigs.ui.components.BossPhase
import com.sisco.tabpigs.ui.components.CountdownOverlay
import com.sisco.tabpigs.ui.components.GameStatusDialog
import com.sisco.tabpigs.ui.components.NormalArenaBoard
import com.sisco.tabpigs.ui.components.PlayHudHeader
import com.sisco.tabpigs.utils.ActiveMole
import com.sisco.tabpigs.utils.FloatingTextData
import com.sisco.tabpigs.utils.GameSaveRepository
import com.sisco.tabpigs.utils.Globals.INIT_LEVEL
import com.sisco.tabpigs.utils.Globals.MAX_LEVEL
import com.sisco.tabpigs.utils.InterstitialAdManager
import com.sisco.tabpigs.utils.ItemType
import com.sisco.tabpigs.utils.SoundManager
import com.sisco.tabpigs.utils.calculateTargetScore
import com.sisco.tabpigs.utils.findActivity
import com.sisco.tabpigs.utils.getBossDiveHitRange
import com.sisco.tabpigs.utils.getBossMaxHp
import com.sisco.tabpigs.utils.getBossTotalTimeMs
import com.sisco.tabpigs.utils.getBossTrapDurationMs
import com.sisco.tabpigs.utils.getLevelBalanceConfig
import com.sisco.tabpigs.utils.getLevelThemeAssets
import com.sisco.tabpigs.utils.getNormalTotalTimeMs
import com.sisco.tabpigs.utils.rememberInterstitialAd
import com.sisco.tabpigs.utils.rememberSoundManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun PlayScreen(
    onNavigateBack: () -> Unit,
    onNavigateToSagaMap: () -> Unit = onNavigateBack,
    selectedLevel: Int = INIT_LEVEL,
    previewLevel: Int? = null,
    onBossModeChanged: (Boolean) -> Unit = {},
) {
    val startLevel = (previewLevel ?: selectedLevel).coerceIn(1, MAX_LEVEL)

    var score by remember { mutableIntStateOf(0) }
    var level by remember { mutableIntStateOf(startLevel) }
    var targetScore by remember { mutableIntStateOf(calculateTargetScore(startLevel)) }

    val themeAssets = getLevelThemeAssets(level)
    val isBossLevel = (level % 10 == 0)
    val bossMaxHp = getBossMaxHp(level)
    val totalTime = if (isBossLevel) getBossTotalTimeMs(level) else getNormalTotalTimeMs(level)

    var isGameRunning by remember { mutableStateOf(previewLevel != null) }
    var activeMoles by remember { mutableStateOf<List<ActiveMole>>(emptyList()) }
    var lastInteractedHole by remember { mutableIntStateOf(-1) }
    var timeLeftProgress by remember { mutableFloatStateOf(0f) }

    // --- State Khusus Boss Level (Kelipatan 10: Lv 10, Lv 20, dst.) ---
    var bossHp by remember { mutableIntStateOf(getBossMaxHp(startLevel)) }
    var bossPhase by remember { mutableStateOf(BossPhase.ACTIVE) }
    var bossHoleIndex by remember { mutableIntStateOf(0) }
    var bombHoleIndex by remember { mutableIntStateOf(-1) }
    var bombClickable by remember { mutableStateOf(false) }
    var hitsUntilDive by remember { mutableIntStateOf(getBossDiveHitRange(startLevel).random()) }
    var bossHitTrigger by remember { mutableIntStateOf(0) }
    var totalBossHits by remember { mutableIntStateOf(0) }
    var bossFloatingTexts by remember { mutableStateOf<List<BossHitFloatingText>>(emptyList()) }

    var showDialog by remember { mutableStateOf(false) }
    var isGameOver by remember { mutableStateOf(false) }
    var isCountingDown by remember { mutableStateOf(previewLevel == null) }

    val soundManager: SoundManager = rememberSoundManager()
    val adManager = rememberInterstitialAd()

    val context = LocalContext.current
    val activity = context.findActivity()
    val saveGameRepo = remember { GameSaveRepository(context) }
    val coroutineScope = rememberCoroutineScope()

    var floatingTexts by remember { mutableStateOf<List<FloatingTextData>>(emptyList()) }
    var safeSpawnsBomb by remember { mutableIntStateOf(0) }
    var safeSpawnsGolden by remember { mutableIntStateOf(2) }

    fun resetBossState(targetLevel: Int) {
        bossHp = getBossMaxHp(targetLevel)
        bossPhase = BossPhase.ACTIVE
        bossHoleIndex = (0..3).random()
        bombHoleIndex = -1
        bombClickable = false
        hitsUntilDive = getBossDiveHitRange(targetLevel).random()
        totalBossHits = 0
        bossFloatingTexts = emptyList()
    }

    fun startNextLevel(nextLevel: Int) {
        level = nextLevel
        targetScore = calculateTargetScore(nextLevel)
        score = 0
        timeLeftProgress = 0f
        activeMoles = emptyList()
        floatingTexts = emptyList()
        safeSpawnsBomb = 0
        safeSpawnsGolden = 2
        lastInteractedHole = -1
        resetBossState(nextLevel)
        isCountingDown = true
    }

    fun showAdThen(action: () -> Unit) {
        if (activity != null) {
            adManager.showAd(activity) {
                activity.runOnUiThread { action() }
            }
        } else {
            action()
        }
    }

    // Simpan progres segera saat level berhasil dimenangkan (aman meski pemain menutup aplikasi saat iklan)
    LaunchedEffect(showDialog, isGameOver) {
        if (showDialog && !isGameOver && previewLevel == null) {
            saveGameRepo.unlockLevel(level + 1)
        }
    }

    // Beritahu BackgroundMusicManager saat masuk / keluar arena Boss
    DisposableEffect(isBossLevel, previewLevel) {
        if (previewLevel == null) {
            onBossModeChanged(isBossLevel)
        }
        onDispose {
            if (previewLevel == null) {
                onBossModeChanged(false)
            }
        }
    }

    // --- Timer Ronde ---
    LaunchedEffect(isGameRunning, level) {
        if (isGameRunning && previewLevel == null) {
            val interval = 100L
            var timeElapsed = 0L

            while (timeElapsed < totalTime) {
                delay(interval.milliseconds)
                timeElapsed += interval
                timeLeftProgress = timeElapsed.toFloat() / totalTime.toFloat()
            }

            isGameRunning = false
            activeMoles = emptyList()
            bombClickable = false
            isGameOver = if (isBossLevel) bossHp > 0 else score < targetScore
            showDialog = true
        }
    }

    // --- State Machine Boss (Menyelam -> Muncul 1 Pig Bomb Acak -> Pindah Lubang) ---
    LaunchedEffect(isGameRunning, isBossLevel, bossPhase, level) {
        if (isGameRunning && isBossLevel && previewLevel == null) {
            val trapDurationMs = getBossTrapDurationMs(level)
            when (bossPhase) {
                BossPhase.HIDING -> {
                    bombClickable = false
                    delay(220.milliseconds)
                    bombHoleIndex = (0..3).random()
                    bombClickable = true
                    bossPhase = BossPhase.BOMB_TRAP
                }

                BossPhase.BOMB_TRAP -> {
                    delay(trapDurationMs.milliseconds)
                    bombClickable = false
                    bombHoleIndex = -1
                    delay(120.milliseconds)
                    bossHoleIndex = (0..3).filter { it != bossHoleIndex }.random()
                    hitsUntilDive = getBossDiveHitRange(level).random()
                    bossPhase = BossPhase.ACTIVE
                }

                BossPhase.RESPAWNING -> {
                    delay(160.milliseconds)
                    bossHoleIndex = (0..3).filter { it != bossHoleIndex }.random()
                    hitsUntilDive = getBossDiveHitRange(level).random()
                    bossPhase = BossPhase.ACTIVE
                }

                BossPhase.ACTIVE -> Unit
            }
        }
    }

    // --- Spawn & Expiry Logic (Khusus Level Normal) ---
    LaunchedEffect(isGameRunning, level) {
        if (isGameRunning && !isBossLevel && previewLevel == null) {
            val config = getLevelBalanceConfig(level)
            var nextMoleId = 1L
            var lastSpawnTimeMs = 0L
            var lastExtraCheckTimeMs = System.currentTimeMillis()
            var goldenSpawnedInRound = 0

            while (isGameRunning) {
                val now = System.currentTimeMillis()

                // 1. Bersihkan mole yang sudah melewati batas waktu tampil
                val currentMoles = activeMoles.filter { it.expiresAtMs > now }
                if (currentMoles.size != activeMoles.size) {
                    activeMoles = currentMoles
                }

                // 2. Cek apakah perlu memunculkan mole baru
                val hasPlayablePig = currentMoles.any { it.type != ItemType.BOMB }
                val requiredExtraIntervalMs = if (currentMoles.size >= 2) {
                    maxOf(config.extraSpawnIntervalMs, 480L)
                } else {
                    config.extraSpawnIntervalMs
                }

                val shouldSpawn = if (!hasPlayablePig) {
                    currentMoles.size < config.maxConcurrentMoles && (now - lastSpawnTimeMs) >= 120L
                } else if (
                    currentMoles.size < config.maxConcurrentMoles &&
                    (now - lastSpawnTimeMs) >= 220L &&
                    (now - lastExtraCheckTimeMs) >= requiredExtraIntervalMs
                ) {
                    lastExtraCheckTimeMs = now
                    val chanceThreshold = if (currentMoles.size == 1) {
                        config.secondMoleChance
                    } else {
                        config.thirdMoleChance
                    }
                    (1..100).random() <= chanceThreshold
                } else {
                    false
                }

                if (shouldSpawn) {
                    val occupiedHoles = currentMoles.map { it.holeIndex }.toSet()
                    val candidateHoles = (0..8).filter { it !in occupiedHoles && it != lastInteractedHole }
                    val availableHoles = candidateHoles.ifEmpty { (0..8).filter { it !in occupiedHoles } }

                    if (availableHoles.isNotEmpty()) {
                        val nextHole = availableHoles.random()
                        val hasBomb = currentMoles.any { it.type == ItemType.BOMB }
                        val hasGolden = currentMoles.any { it.type == ItemType.GOLDEN }
                        val chance = (1..100).random()

                        // Anti-zonk: naikkan peluang Golden Pig jika sampai pertengahan ronde belum pernah muncul
                        val effectiveGoldenChance = when {
                            goldenSpawnedInRound == 0 && timeLeftProgress >= 0.75f -> 50
                            goldenSpawnedInRound == 0 && timeLeftProgress >= 0.50f -> 25
                            else -> config.goldenChance
                        }
                        // Mulai Lv 11+, Golden Pig tidak boleh muncul berurutan (minimal 2 spawn non-golden di antaranya)
                        val isGoldenCooldownReady = level < 11 || safeSpawnsGolden >= 2

                        val nextType = when {
                            level >= 3 &&
                                !hasGolden &&
                                isGoldenCooldownReady &&
                                chance <= effectiveGoldenChance -> ItemType.GOLDEN
                            level >= 3 &&
                                chance in (effectiveGoldenChance + 1)..(effectiveGoldenChance + config.bombChance) &&
                                !hasBomb &&
                                safeSpawnsBomb >= 2 -> ItemType.BOMB
                            else -> ItemType.NORMAL
                        }

                        if (nextType == ItemType.GOLDEN) {
                            goldenSpawnedInRound += 1
                            safeSpawnsGolden = 0
                        } else {
                            safeSpawnsGolden += 1
                        }

                        if (nextType == ItemType.BOMB) {
                            safeSpawnsBomb = 0
                        } else {
                            safeSpawnsBomb += 1
                        }

                        val durationMs = when (nextType) {
                            ItemType.GOLDEN -> config.goldenDurationMs
                            ItemType.BOMB -> config.bombDurationMs
                            ItemType.NORMAL -> config.normalDurationMs
                        }

                        activeMoles = currentMoles + ActiveMole(
                            id = nextMoleId++,
                            holeIndex = nextHole,
                            type = nextType,
                            expiresAtMs = now + durationMs
                        )
                        lastSpawnTimeMs = now
                    }
                }

                delay(60.milliseconds)
            }
        }
    }

    val remainingFraction = (1f - timeLeftProgress).coerceIn(0f, 1f)
    val timeLeftSeconds = ceil(remainingFraction * (totalTime / 1000f)).toInt()
    val formattedTime = formatRemainingTime(timeLeftSeconds)

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = themeAssets.backgroundRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.9f)
        )

        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.height(86.dp))

            PlayHudHeader(
                level = level,
                isBossLevel = isBossLevel,
                currentValue = if (isBossLevel) bossHp else score,
                maxValue = if (isBossLevel) bossMaxHp else targetScore,
                formattedTime = formattedTime,
                isTimeLow = timeLeftSeconds <= 5
            )

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (isBossLevel) {
                    BossArenaBoard(
                        isGameRunning = isGameRunning,
                        bossPhase = bossPhase,
                        bossHoleIndex = bossHoleIndex,
                        bombHoleIndex = bombHoleIndex,
                        bombClickable = bombClickable,
                        bossHitTrigger = bossHitTrigger,
                        floatingTexts = bossFloatingTexts,
                        bossDrawableRes = themeAssets.goldenPigRes,
                        bombDrawableRes = themeAssets.bombPigRes,
                        holeDrawableRes = themeAssets.holeRes,
                        onBossHit = {
                            if (isGameRunning && bossPhase == BossPhase.ACTIVE && bossHp > 0) {
                                bossHp = (bossHp - 1).coerceAtLeast(0)
                                totalBossHits += 1
                                bossHitTrigger += 1

                                bossFloatingTexts = bossFloatingTexts + BossHitFloatingText(
                                    holeIndex = bossHoleIndex,
                                    text = "-1",
                                    isHeal = false,
                                    offsetX = (-42..42).random(),
                                    offsetY = (-36..12).random()
                                )

                                if (bossHp <= 0) {
                                    soundManager.playClick(ItemType.GOLDEN)
                                    isGameRunning = false
                                    isGameOver = false
                                    showDialog = true
                                } else {
                                    soundManager.playClick(ItemType.NORMAL)
                                    hitsUntilDive -= 1
                                    if (hitsUntilDive <= 0) {
                                        bossPhase = BossPhase.HIDING
                                    }
                                }
                            }
                        },
                        onBombHit = {
                            if (isGameRunning && bossPhase == BossPhase.BOMB_TRAP && bombClickable) {
                                bombClickable = false
                                val hitHole = bombHoleIndex
                                bombHoleIndex = -1
                                bossHp = (bossHp + 5).coerceAtMost(bossMaxHp)
                                soundManager.playClick(ItemType.BOMB)

                                bossFloatingTexts = bossFloatingTexts + BossHitFloatingText(
                                    holeIndex = hitHole,
                                    text = "+5 HP",
                                    isHeal = true,
                                    offsetX = (-16..16).random(),
                                    offsetY = -20
                                )
                                bossPhase = BossPhase.RESPAWNING
                            }
                        },
                        onFloatingTextFinished = { finishedId ->
                            bossFloatingTexts = bossFloatingTexts.filterNot { it.id == finishedId }
                        },
                        modifier = Modifier.padding(bottom = 24.dp)
                    )
                } else {
                    NormalArenaBoard(
                        activeMoles = activeMoles,
                        isGameRunning = isGameRunning,
                        themeAssets = themeAssets,
                        floatingTexts = floatingTexts,
                        onMoleTap = { tappedMole ->
                            activeMoles = activeMoles.filterNot { it.id == tappedMole.id }
                            lastInteractedHole = tappedMole.holeIndex

                            when (tappedMole.type) {
                                ItemType.NORMAL -> {
                                    score += 1
                                    soundManager.playClick(ItemType.NORMAL)
                                }

                                ItemType.BOMB -> {
                                    score = (score - 1).coerceAtLeast(0)
                                    soundManager.playClick(ItemType.BOMB)
                                }

                                ItemType.GOLDEN -> {
                                    score += 3
                                    soundManager.playClick(ItemType.GOLDEN)
                                }
                            }

                            floatingTexts = floatingTexts + FloatingTextData(
                                type = tappedMole.type,
                                holeIndex = tappedMole.holeIndex
                            )
                        },
                        onFloatingTextFinished = { finishedId ->
                            floatingTexts = floatingTexts.filterNot { it.id == finishedId }
                        },
                        modifier = Modifier.padding(bottom = 32.dp)
                    )
                }
            }
        }
    }

    if (showDialog) {
        GameStatusDialog(
            score = if (isBossLevel) totalBossHits else score,
            isGameOver = isGameOver,
            isBossLevel = isBossLevel,
            bossHpLeft = bossHp,
            bossMaxHp = bossMaxHp,
            remainingTimeText = formattedTime,
            onMenuClick = if (isBossLevel && isGameOver) {
                {
                    showDialog = false
                    showAdThen { onNavigateBack() }
                }
            } else null,
            onActionClick = {
                showDialog = false
                if (isGameOver) {
                    // Game Over tetap selalu menampilkan iklan
                    if (isBossLevel) {
                        showAdThen {
                            timeLeftProgress = 0f
                            resetBossState(level)
                            isCountingDown = true
                        }
                    } else {
                        showAdThen { onNavigateBack() }
                    }
                } else {
                    val nextUnlockedLevel = level + 1
                    coroutineScope.launch {
                        saveGameRepo.unlockLevel(nextUnlockedLevel)
                    }

                    val proceedNext: () -> Unit = {
                        if (level >= MAX_LEVEL) {
                            onNavigateToSagaMap()
                        } else {
                            startNextLevel(nextUnlockedLevel)
                        }
                    }

                    // Next Level hanya tampilkan iklan setiap 2 kali naik level
                    if (InterstitialAdManager.shouldShowAdOnNextLevel()) {
                        showAdThen(proceedNext)
                    } else {
                        proceedNext()
                    }
                }
            }
        )
    }

    if (isCountingDown) {
        CountdownOverlay(
            onFinished = {
                isCountingDown = false
                isGameRunning = true
            }
        )
    }
}

private fun formatRemainingTime(timeLeftSeconds: Int): String {
    val minutes = (timeLeftSeconds / 60).toString().padStart(2, '0')
    val seconds = (timeLeftSeconds % 60).toString().padStart(2, '0')
    return "$minutes:$seconds"
}

@Preview(showSystemUi = true)
@Composable
fun PlayMenuScreenPreview() {
    PlayScreen(onNavigateBack = {})
}

@Preview(showSystemUi = true)
@Composable
fun PlayLv11ScreenPreview() {
    PlayScreen(onNavigateBack = {}, previewLevel = 11)
}

@Preview(showSystemUi = true)
@Composable
fun PlayBossScreenPreview() {
    PlayScreen(onNavigateBack = {}, previewLevel = 10)
}

@Preview(showSystemUi = true)
@Composable
fun PlayBoss20ScreenPreview() {
    PlayScreen(onNavigateBack = {}, previewLevel = 20)
}
