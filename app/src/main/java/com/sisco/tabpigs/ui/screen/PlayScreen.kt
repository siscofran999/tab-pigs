package com.sisco.tabpigs.ui.screen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sisco.tabpigs.R
import com.sisco.tabpigs.ui.components.BossArenaBoard
import com.sisco.tabpigs.ui.components.BossHitFloatingText
import com.sisco.tabpigs.ui.components.BossPhase
import com.sisco.tabpigs.ui.components.FloatingBubbleText
import com.sisco.tabpigs.ui.components.GameStatusDialog
import com.sisco.tabpigs.utils.FloatingTextData
import com.sisco.tabpigs.utils.GameSaveRepository
import com.sisco.tabpigs.utils.Globals.INIT_LEVEL
import com.sisco.tabpigs.utils.Globals.MAX_LEVEL
import com.sisco.tabpigs.utils.ItemType
import com.sisco.tabpigs.utils.SoundManager
import com.sisco.tabpigs.utils.findActivity
import com.sisco.tabpigs.utils.getLevelThemeAssets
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

    val soundManager: SoundManager = rememberSoundManager()
    val adManager = rememberInterstitialAd()

    val context = LocalContext.current
    val activity = context.findActivity()

    val saveGameRepo = remember { GameSaveRepository(context) }
    val coroutineScope = rememberCoroutineScope()

    var floatingText by remember { mutableStateOf(listOf<FloatingTextData>()) }

    var safeSpawnsBomb by remember { mutableIntStateOf(0) }
    var safeSpawnsGolden by remember { mutableIntStateOf(2) }

    var isCountingDown by remember { mutableStateOf(previewLevel == null) }
    var countdownValue by remember { mutableIntStateOf(3) }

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

    fun showAdThen(action: () -> Unit) {
        if (activity != null) {
            adManager.showAd(activity) {
                activity.runOnUiThread {
                    action()
                }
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

    // --- Timer ---
    LaunchedEffect(isGameRunning, level) {
        if (isGameRunning && previewLevel == null) {
            val interval = 100L
            var timeElapsed = 0L

            while (timeElapsed < totalTime) {
                delay(interval.milliseconds)
                timeElapsed += interval
                timeLeftProgress = timeElapsed.toFloat() / totalTime.toFloat()
            }

            // timeout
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
            val trapDurationMs = if (level >= 20) 850L else 950L
            when (bossPhase) {
                BossPhase.HIDING -> {
                    // Jeda singkat agar sisa ketukan pemain tidak langsung tidak sengaja mengenai Bomb
                    bombClickable = false
                    delay(220.milliseconds)
                    // Pig Bomb muncul murni acak di salah satu dari 4 lubang (0..3)
                    bombHoleIndex = (0..3).random()
                    bombClickable = true
                    bossPhase = BossPhase.BOMB_TRAP
                }

                BossPhase.BOMB_TRAP -> {
                    // Jika Pig Bomb tidak diklik sampai durasi selesai, Bomb menghilang & Boss pindah ke lubang lain
                    delay(trapDurationMs.milliseconds)
                    bombClickable = false
                    bombHoleIndex = -1
                    delay(120.milliseconds)
                    bossHoleIndex = (0..3).filter { it != bossHoleIndex }.random()
                    hitsUntilDive = getBossDiveHitRange(level).random()
                    bossPhase = BossPhase.ACTIVE
                }

                BossPhase.RESPAWNING -> {
                    // Setelah pemain terlanjur klik Bomb, Boss langsung pindah ke lubang baru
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
                    // Untuk lubang ke-3 di Lv 17+, beri jeda sedikit lebih santai agar pemain mudah menyesuaikan
                    maxOf(config.extraSpawnIntervalMs, 480L)
                } else {
                    config.extraSpawnIntervalMs
                }

                val shouldSpawn = if (!hasPlayablePig) {
                    // Jika papan kosong atau hanya ada bomb, langsung munculkan pig agar pemain tidak menunggu
                    currentMoles.size < config.maxConcurrentMoles && (now - lastSpawnTimeMs) >= 120L
                } else if (
                    currentMoles.size < config.maxConcurrentMoles &&
                    (now - lastSpawnTimeMs) >= 220L &&
                    (now - lastExtraCheckTimeMs) >= requiredExtraIntervalMs
                ) {
                    // Roll probabilitas bertahap untuk memunculkan lubang ke-2 / ke-3 bersamaan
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

                        // Anti-zonk: jika sudah pertengahan ronde dan belum pernah muncul Golden Pig, naikkan peluang otomatis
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

    // Konversi timeLeftProgress (0f..1f elapsed) ke sisa detik & teks waktu
    val remainingFraction = (1f - timeLeftProgress).coerceIn(0f, 1f)
    val timeLeftSeconds = ceil(remainingFraction * (totalTime / 1000f)).toInt()
    val minutes = (timeLeftSeconds / 60).toString().padStart(2, '0')
    val seconds = (timeLeftSeconds % 60).toString().padStart(2, '0')
    val formattedTime = "$minutes:$seconds"

    Box(modifier = Modifier.fillMaxSize()) {

        Image(
            painter = painterResource(id = themeAssets.backgroundRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize().alpha(0.9f)
        )

        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.height(86.dp)) // Jarak pengganti Appbar

            // Baris Status: Skor, Level, Timer
            val brownBorder = colorResource(id = R.color.color_4a2306)

            // Hitung progress & persen otomatis (Level Normal vs Boss HP)
            val rawProgress = if (isBossLevel) {
                (bossHp.toFloat() / bossMaxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
            } else {
                (score.toFloat() / targetScore.coerceAtLeast(1)).coerceIn(0f, 1f)
            }
            val animatedBarProgress by animateFloatAsState(
                targetValue = rawProgress,
                animationSpec = tween(durationMillis = 120),
                label = "HudBarProgress"
            )
            val progressPercent = (rawProgress * 100).toInt()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .background(
                        color = Color(0xD9FFF8E7),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .border(
                        width = 2.5.dp,
                        color = brownBorder,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // LEVEL
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = if (isBossLevel) "BOSS LV" else "LEVEL",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isBossLevel) Color(0xFFD32F2F) else brownBorder.copy(alpha = 0.7f)
                        )
                        Text(
                            text = level.toString().padStart(2, '0'),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = brownBorder
                        )
                    }

                    // SCORE / BOSS HP
                    Column(
                        modifier = Modifier.weight(1.2f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isBossLevel) "BOSS HP" else "SCORE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isBossLevel) Color(0xFFD32F2F) else brownBorder.copy(alpha = 0.7f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.star),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = (if (isBossLevel) bossHp else score).toString().padStart(2, '0'),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isBossLevel) Color(0xFFD32F2F) else Color(0xFF2E7D32)
                            )
                            Text(
                                text = " / ${if (isBossLevel) bossMaxHp else targetScore}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = brownBorder.copy(alpha = 0.8f),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }

                    // TIME
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "TIME",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = brownBorder.copy(alpha = 0.7f)
                        )
                        Text(
                            text = formattedTime,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (timeLeftSeconds <= 5) colorResource(id = R.color.red) else brownBorder
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Progress Bar (Target Skor atau Pig Boss HP)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFD7C8B2))
                        .border(1.5.dp, brownBorder, CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedBarProgress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(if (isBossLevel) Color(0xFFE53935) else Color(0xFF4CAF50))
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Label Progress & Persentase
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBossLevel) "PIG BOSS HP" else "LEVEL PROGRESS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isBossLevel) Color(0xFFB71C1C) else brownBorder.copy(alpha = 0.75f)
                    )
                    Text(
                        text = "$progressPercent%",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isBossLevel) Color(0xFFD32F2F) else Color(0xFF2E7D32)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize(),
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
                                    // Early Win: Boss kalah!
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
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3), // 3 Kolom
                        modifier = Modifier.padding(bottom = 32.dp),
                    ) {
                        items(9) { index ->
                            val activeMole = activeMoles.firstOrNull { it.holeIndex == index }
                            val isShowingPig = activeMole != null && isGameRunning
                            var displayedItemType by remember { mutableStateOf(ItemType.NORMAL) }
                            if (activeMole != null) {
                                displayedItemType = activeMole.type
                            }

                            // 1. Setup Animasi Naik Turun (Translation Y)
                            val pigTranslationY by animateFloatAsState(
                                targetValue = if (isShowingPig) 0f else 120f,
                                animationSpec = tween(durationMillis = 120),
                                label = "PigYAnimation"
                            )

                            // 2. Setup Animasi Transparansi (Alpha)
                            val pigAlpha by animateFloatAsState(
                                targetValue = if (isShowingPig) 1f else 0f,
                                animationSpec = tween(durationMillis = 120),
                                label = "PigAlphaAnimation"
                            )

                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .padding(8.dp)
                                    .clickable(
                                        enabled = isShowingPig,
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() }) {

                                        val tappedMole = activeMoles.firstOrNull { it.holeIndex == index }
                                        if (tappedMole != null && isGameRunning) {
                                            // Hapus mole dari lubang agar tidak bisa double-tap
                                            activeMoles = activeMoles.filterNot { it.id == tappedMole.id }
                                            lastInteractedHole = index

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

                                            val newText = FloatingTextData(type = tappedMole.type, holeIndex = index)
                                            floatingText = floatingText + newText
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = themeAssets.holeRes),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )

                                if (isShowingPig || pigAlpha > 0.01f) {
                                    val itemImage = when (displayedItemType) {
                                        ItemType.BOMB -> themeAssets.bombPigRes
                                        ItemType.GOLDEN -> themeAssets.goldenPigRes
                                        ItemType.NORMAL -> themeAssets.normalPigRes
                                    }
                                    Image(
                                        painter = painterResource(id = itemImage),
                                        contentDescription = "Pig",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                translationY = pigTranslationY
                                                alpha = pigAlpha
                                            }
                                    )
                                }

                                val textsForThisHole = floatingText.filter { it.holeIndex == index }
                                textsForThisHole.forEach { floatingItem ->
                                    FloatingBubbleText(
                                        itemType = floatingItem.type,
                                        onAnimationFinished = {
                                            floatingText = floatingText.filter { it.id != floatingItem.id }
                                        }
                                    )
                                }
                            }
                        }
                    }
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
                    showAdThen {
                        onNavigateBack()
                    }
                }
            } else null,
            onActionClick = {
                showDialog = false
                if (isGameOver) {
                    if (isBossLevel) {
                        // Rematch langsung Boss Level setelah iklan
                        showAdThen {
                            timeLeftProgress = 0f
                            resetBossState(level)
                            countdownValue = 3
                            isCountingDown = true
                        }
                    } else {
                        showAdThen {
                            onNavigateBack()
                        }
                    }
                } else {
                    val nextUnlockedLevel = level + 1
                    coroutineScope.launch {
                        saveGameRepo.unlockLevel(nextUnlockedLevel)
                    }

                    // Tampilkan iklan terlebih dahulu sebelum lanjut ke level berikutnya / ke Saga Map
                    showAdThen {
                        if (level >= MAX_LEVEL) {
                            // Sudah menamatkan level maksimal saat ini -> langsung ke Saga Map
                            onNavigateToSagaMap()
                        } else {
                            // Lanjut ke level berikutnya
                            level = nextUnlockedLevel
                            targetScore = calculateTargetScore(level)
                            score = 0
                            timeLeftProgress = 0f
                            activeMoles = emptyList()
                            safeSpawnsBomb = 0
                            safeSpawnsGolden = 2
                            lastInteractedHole = -1

                            resetBossState(level)

                            countdownValue = 3       // Reset angka ke 3
                            isCountingDown = true
                        }
                    }
                }
            }
        )
    }

    if (isCountingDown) {
        Box(
            modifier = Modifier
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

        LaunchedEffect(isCountingDown) {
            if (isCountingDown) {
                while (countdownValue > 0) {
                    delay(1000L) // Jeda 1 detik
                    countdownValue -= 1
                }
                delay(500L) // Tahan sebentar tulisan "MULAI!" di layar
                isCountingDown = false // Hilangkan layar abu-abu
                isGameRunning = true   // BARU MULAI GAME-NYA DI SINI!
            }
        }
    }
}

private data class ActiveMole(
    val id: Long,
    val holeIndex: Int,
    val type: ItemType,
    val expiresAtMs: Long
)

private data class LevelBalanceConfig(
    val maxConcurrentMoles: Int,
    val extraSpawnIntervalMs: Long,
    val secondMoleChance: Int,
    val thirdMoleChance: Int,
    val normalDurationMs: Long,
    val goldenDurationMs: Long,
    val bombDurationMs: Long,
    val goldenChance: Int,
    val bombChance: Int
)

/**
 * Target skor memakai pola gelombang per 10 level agar ada jeda adaptasi setelah mengalahkan Boss:
 * - Lv 1–9  : 21, 24, 27, 30, 33, 36, 39, 42, 45
 * - Lv 11–19: 36, 39, 42, 45, 48, 51, 54, 57, 60 (mulai setara Lv 6)
 */
private fun calculateTargetScore(level: Int): Int {
    val safeLevel = level.coerceAtLeast(1)
    val tier = (safeLevel - 1) / 10
    val stageInTier = (safeLevel - 1) % 10
    val tierBase = 21 + tier * 15
    return tierBase + stageInTier * 3
}

/**
 * Durasi bermain level normal: Lv 1–9 = 25 detik, Lv 11–19 = 28 detik.
 */
private fun getNormalTotalTimeMs(level: Int): Long {
    return if (level <= 10) 25000L else 28000L
}

private fun getLevelBalanceConfig(level: Int): LevelBalanceConfig {
    val safeLevel = level.coerceAtLeast(1)
    // Chapter 2 (Lv 11+) memulai ritme kecepatan & multi-spawn dari setara Lv 6 (mundur 5 tahap per chapter)
    val tier = (safeLevel - 1) / 10
    val effectiveLevel = (safeLevel - tier * 5).coerceAtLeast(1)

    return LevelBalanceConfig(
        maxConcurrentMoles = when {
            safeLevel <= 3 -> 1
            safeLevel <= 16 -> 2
            else -> 3
        },
        // Jeda cek multi-spawn mengikuti effectiveLevel (Lv 11 = setara Lv 6 yaitu 580ms -> turun ke 300ms)
        extraSpawnIntervalMs = when {
            effectiveLevel <= 3 -> 1000L
            else -> (700L - (effectiveLevel - 4) * 60L).coerceAtLeast(300L)
        },
        // Lv 11 mulai di 44% (setara Lv 6), lalu naik ke maksimal 70%
        secondMoleChance = when {
            effectiveLevel <= 3 -> 0
            else -> (20 + (effectiveLevel - 4) * 12).coerceAtMost(70)
        },
        // Lubang ke-3 baru terbuka di Lv 17–19 secara perlahan (15% -> 25% -> 35%)
        thirdMoleChance = when {
            safeLevel <= 16 -> 0
            safeLevel == 17 -> 15
            safeLevel == 18 -> 25
            safeLevel == 19 -> 35
            else -> (35 + (safeLevel - 20) * 10).coerceAtMost(70)
        },
        // Durasi tampil babi biasa di Lv 11 = 1700ms (sama seperti Lv 6), turun bertahap ke 1100ms
        normalDurationMs = (2200L - (effectiveLevel - 1) * 100L).coerceAtLeast(1100L),
        goldenDurationMs = (1450L - (effectiveLevel - 1) * 30L).coerceAtLeast(950L),
        bombDurationMs = 1050L,
        goldenChance = 8,
        bombChance = if (safeLevel <= 3) 10 else 12
    )
}

/**
 * Total HP Boss pada kelipatan level 10.
 * Lv 10 = 50 pukulan, Lv 20 = 65 pukulan, dst. (mentok 95 agar tetap nyaman dimainkan kasual).
 */
private fun getBossMaxHp(level: Int): Int {
    val bossTier = ((level - 1) / 10).coerceAtLeast(0)
    return (50 + bossTier * 15).coerceAtMost(95)
}

/**
 * Waktu bertarung Boss (Lv 10 = 30 detik, Lv 20 = 36 detik, mentok 48 detik).
 */
private fun getBossTotalTimeMs(level: Int): Long {
    val bossTier = ((level - 1) / 10).coerceAtLeast(0)
    return (30000L + bossTier * 6000L).coerceAtMost(48000L)
}

/**
 * Jumlah pukulan sebelum Boss menyelam & memunculkan jebakan Pig Bomb.
 * Lv 10 = 8..10 pukulan, Lv 20+ = 7..9 pukulan.
 */
private fun getBossDiveHitRange(level: Int): IntRange {
    return if (level >= 20) 7..9 else 8..10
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
