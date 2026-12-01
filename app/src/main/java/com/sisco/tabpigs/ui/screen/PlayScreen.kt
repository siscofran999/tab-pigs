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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.sisco.tabpigs.utils.Globals.INIT_LEVEL
import com.sisco.tabpigs.utils.Globals.INIT_TARGET_POINT
import com.sisco.tabpigs.R
import com.sisco.tabpigs.ui.components.BossArenaBoard
import com.sisco.tabpigs.ui.components.BossHitFloatingText
import com.sisco.tabpigs.ui.components.BossPhase
import com.sisco.tabpigs.ui.components.FloatingBubbleText
import com.sisco.tabpigs.utils.findActivity
import com.sisco.tabpigs.ui.components.GameStatusDialog
import com.sisco.tabpigs.utils.FloatingTextData
import com.sisco.tabpigs.utils.GameSaveRepository
import com.sisco.tabpigs.utils.ItemType
import com.sisco.tabpigs.utils.SaveSlotData
import com.sisco.tabpigs.utils.SoundManager
import com.sisco.tabpigs.utils.rememberInterstitialAd
import com.sisco.tabpigs.utils.rememberSoundManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun PlayScreen(
    onNavigateBack: () -> Unit,
    saveSlotId: Int = 1,
    previewLevel: Int? = null,
    onBossModeChanged: (Boolean) -> Unit = {},
) {
    var score by remember { mutableIntStateOf(0) }
    var level by remember { mutableIntStateOf(previewLevel ?: INIT_LEVEL) }
    var targetScore by remember { mutableIntStateOf(calculateTargetScore(previewLevel ?: INIT_LEVEL)) }

    val isBossLevel = (level % 10 == 0)
    val bossMaxHp = getBossMaxHp(level)
    val totalTime = if (isBossLevel) 30000L else 25000L

    var isGameRunning by remember { mutableStateOf(previewLevel != null) }
    var activeMoles by remember { mutableStateOf<List<ActiveMole>>(emptyList()) }
    var lastInteractedHole by remember { mutableIntStateOf(-1) }
    var timeLeftProgress by remember { mutableFloatStateOf(0f) }

    // --- State Khusus Boss Level (Kelipatan 10) ---
    var bossHp by remember { mutableIntStateOf(getBossMaxHp(previewLevel ?: INIT_LEVEL)) }
    var bossPhase by remember { mutableStateOf(BossPhase.ACTIVE) }
    var bossHoleIndex by remember { mutableIntStateOf(0) }
    var bombHoleIndex by remember { mutableIntStateOf(-1) }
    var bombClickable by remember { mutableStateOf(false) }
    var hitsUntilDive by remember { mutableIntStateOf((8..10).random()) }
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

    val currentSlotData by saveGameRepo.getSlotById(saveSlotId).collectAsState(
        initial = SaveSlotData(id = saveSlotId, level = 1, isEmpty = true, targetScore = INIT_TARGET_POINT)
    )

    var floatingText by remember { mutableStateOf(listOf<FloatingTextData>()) }

    var safeSpawnsBomb by remember { mutableIntStateOf(0) }

    var isCountingDown by remember { mutableStateOf(previewLevel == null) }
    var countdownValue by remember { mutableIntStateOf(3) }

    fun resetBossState(targetLevel: Int) {
        bossHp = getBossMaxHp(targetLevel)
        bossPhase = BossPhase.ACTIVE
        bossHoleIndex = (0..3).random()
        bombHoleIndex = -1
        bombClickable = false
        hitsUntilDive = (8..10).random()
        totalBossHits = 0
        bossFloatingTexts = emptyList()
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

    LaunchedEffect(currentSlotData.level, previewLevel) {
        if (previewLevel == null) {
            level = currentSlotData.level
            targetScore = calculateTargetScore(currentSlotData.level)
            resetBossState(currentSlotData.level)
        }
    }

    // --- Timer ---
    LaunchedEffect(isGameRunning, isBossLevel) {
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
    LaunchedEffect(isGameRunning, isBossLevel, bossPhase) {
        if (isGameRunning && isBossLevel && previewLevel == null) {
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
                    // Pig Bomb tampil ~950ms; jika tidak diklik, Bomb menghilang & Boss pindah ke lubang lain
                    delay(950.milliseconds)
                    bombClickable = false
                    bombHoleIndex = -1
                    delay(120.milliseconds)
                    bossHoleIndex = (0..3).filter { it != bossHoleIndex }.random()
                    hitsUntilDive = (8..10).random()
                    bossPhase = BossPhase.ACTIVE
                }

                BossPhase.RESPAWNING -> {
                    // Setelah pemain terlanjur klik Bomb, Boss langsung pindah ke lubang baru
                    delay(160.milliseconds)
                    bossHoleIndex = (0..3).filter { it != bossHoleIndex }.random()
                    hitsUntilDive = (8..10).random()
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
                val shouldSpawn = if (!hasPlayablePig) {
                    // Jika papan kosong atau hanya ada bomb, langsung munculkan pig agar pemain tidak menunggu
                    currentMoles.size < config.maxConcurrentMoles && (now - lastSpawnTimeMs) >= 120L
                } else if (
                    currentMoles.size < config.maxConcurrentMoles &&
                    (now - lastSpawnTimeMs) >= 220L &&
                    (now - lastExtraCheckTimeMs) >= config.extraSpawnIntervalMs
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

                        val nextType = when {
                            level >= 3 && !hasGolden && chance <= effectiveGoldenChance -> ItemType.GOLDEN
                            level >= 3 &&
                                chance in (effectiveGoldenChance + 1)..(effectiveGoldenChance + config.bombChance) &&
                                !hasBomb &&
                                safeSpawnsBomb >= 2 -> ItemType.BOMB
                            else -> ItemType.NORMAL
                        }

                        if (nextType == ItemType.GOLDEN) {
                            goldenSpawnedInRound += 1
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
            painter = painterResource(id = R.drawable.bg_whack_mole_lv1_10),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize()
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
                                    painter = painterResource(id = R.drawable.ic_mole),
                                    contentDescription = null
                                )

                                if (isShowingPig || pigAlpha > 0.01f) {
                                    val (itemImage, itemPadding) = when (displayedItemType) {
                                        ItemType.BOMB -> R.drawable.ic_pig_bomb_lv1_10 to PaddingValues(bottom = 27.dp)
                                        ItemType.GOLDEN -> R.drawable.ic_golden_pig_lv_1_10 to PaddingValues(bottom = 27.dp, end = 4.dp)
                                        ItemType.NORMAL -> R.drawable.ic_pig_lv1_10 to PaddingValues(bottom = 23.dp, end = 2.dp)
                                    }
                                    Image(
                                        painter = painterResource(id = itemImage),
                                        contentDescription = "Pig",
                                        modifier = Modifier
                                            .graphicsLayer {
                                                translationY = pigTranslationY
                                                alpha = pigAlpha
                                            }
                                            .padding(itemPadding)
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
                    onNavigateBack()
                }
            } else null,
            onActionClick = {
                showDialog = false
                if (isGameOver) {
                    if (isBossLevel) {
                        // Rematch langsung Boss Level setelah iklan
                        val startRetry = {
                            timeLeftProgress = 0f
                            resetBossState(level)
                            countdownValue = 3
                            isCountingDown = true
                        }
                        if (activity != null) {
                            adManager.showAd(activity) {
                                activity.runOnUiThread {
                                    startRetry()
                                }
                            }
                        } else {
                            startRetry()
                        }
                    } else {
                        if (activity != null) {
                            adManager.showAd(activity) {
                                activity.runOnUiThread {
                                    onNavigateBack()
                                }
                            }
                        } else {
                            onNavigateBack()
                        }
                    }
                } else {
                    // next level
                    level += 1
                    targetScore = calculateTargetScore(level)
                    score = 0
                    timeLeftProgress = 0f
                    activeMoles = emptyList()
                    safeSpawnsBomb = 0
                    lastInteractedHole = -1

                    // Reset state Boss untuk persiapan level kelipatan 10 berikutnya
                    resetBossState(level)

                    countdownValue = 3       // Reset angka ke 3
                    isCountingDown = true

                    coroutineScope.launch {
                        saveGameRepo.updateSlot(SaveSlotData(id = saveSlotId, level = level, isEmpty = false, targetScore = targetScore))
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
 * Target skor ramah kasual (cocok dimainkan santai 1 tangan) dan skalabel hingga level 100.
 * Dikelompokkan per 10 level (tier) agar cocok dengan pergantian tema/aset di tiap chapter.
 * Lv 1-10: 15, 18, 21, 24, 27, 30, 33, 36, 39, 42
 */
private fun calculateTargetScore(level: Int): Int {
    val safeLevel = level.coerceAtLeast(1)
    val tier = (safeLevel - 1) / 10
    val stageInTier = (safeLevel - 1) % 10
    val tierBase = (15 + tier * 3).coerceAtMost(30)
    return (tierBase + stageInTier * 3).coerceAtMost(60)
}

private fun getLevelBalanceConfig(level: Int): LevelBalanceConfig {
    val safeLevel = level.coerceAtLeast(1)
    return LevelBalanceConfig(
        maxConcurrentMoles = when {
            safeLevel <= 3 -> 1
            safeLevel <= 10 -> 2
            else -> 3
        },
        // Makin tinggi level, makin cepat pengecekan & makin besar peluang multi-lubang muncul bersamaan
        extraSpawnIntervalMs = when {
            safeLevel <= 3 -> 1000L
            else -> (700L - (safeLevel - 4) * 60L).coerceAtLeast(300L)
        },
        // Lv 4: 20% (jarang), Lv 5: 32%, Lv 6: 44%, Lv 7: 56%, Lv 8: 68%, Lv 9: 80%, Lv 10+: 90%
        secondMoleChance = when {
            safeLevel <= 3 -> 0
            else -> (20 + (safeLevel - 4) * 12).coerceAtMost(70)
        },
        // Untuk Lv 11+ (lubang ke-3 juga diperkenalkan bertahap agar pemain tidak kaget)
        thirdMoleChance = when {
            safeLevel <= 10 -> 0
            else -> (20 + (safeLevel - 11) * 10).coerceAtMost(85)
        },
        normalDurationMs = (2200L - (safeLevel - 1) * 100L).coerceAtLeast(1100L),
        goldenDurationMs = (1450L - (safeLevel - 1) * 30L).coerceAtLeast(950L),
        bombDurationMs = 1050L,
        goldenChance = 8,
        bombChance = if (safeLevel <= 3) 10 else 12
    )
}

/**
 * Total HP Boss pada kelipatan level 10.
 * Lv 10 = 50 pukulan, Lv 20 = 60 pukulan, dst. (mentok 90 agar tetap nyaman dimainkan kasual).
 */
private fun getBossMaxHp(level: Int): Int {
    val bossTier = ((level - 1) / 10).coerceAtLeast(0)
    return (50 + bossTier * 10).coerceAtMost(90)
}

@Preview(showSystemUi = true)
@Composable
fun PlayMenuScreenPreview() {
    PlayScreen(onNavigateBack = {})
}

@Preview(showSystemUi = true)
@Composable
fun PlayBossScreenPreview() {
    PlayScreen(onNavigateBack = {}, previewLevel = 10)
}
