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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
) {
    var activeItemType by remember { mutableStateOf(ItemType.NORMAL) }
    var score by remember { mutableIntStateOf(0) }
    var level by remember { mutableIntStateOf(INIT_LEVEL) }
    var targetScore by remember { mutableIntStateOf(INIT_TARGET_POINT) }
    val totalTime by remember { mutableLongStateOf(25000L) }

    var isGameRunning by remember { mutableStateOf(false) }
    var activeMoleIndex by remember { mutableIntStateOf(-1) }
    var timeLeftProgress by remember { mutableFloatStateOf(0f) }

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

    var isCountingDown by remember { mutableStateOf(true) }
    var countdownValue by remember { mutableIntStateOf(3) }

    LaunchedEffect(currentSlotData.level) {
        level = currentSlotData.level
        targetScore = currentSlotData.targetScore
    }

    // --- Timer ---
    LaunchedEffect(isGameRunning) {
        if (isGameRunning) {
            val interval = 100L
            var timeElapsed = 0L

            while (timeElapsed < totalTime) {
                delay(interval.milliseconds)
                timeElapsed += interval
                timeLeftProgress = timeElapsed.toFloat() / totalTime.toFloat()
            }

            // timeout
            isGameRunning = false
            isGameOver = score < targetScore
            showDialog = true
        }
    }

    // --- Random Logic ---
    LaunchedEffect(isGameRunning, score) {
        if (isGameRunning) {
            while (true) {
                val nextIndex = (0..8).filter { it != activeMoleIndex }.random()
                activeMoleIndex = nextIndex

                val chance = (1..100).random()
                activeItemType = when {
                    level >= 4 && chance <= 10 -> ItemType.GOLDEN
                    level >= 3 && chance in 11..20 && safeSpawnsBomb >= 2 -> ItemType.BOMB
                    else -> ItemType.NORMAL
                }

                if (activeItemType == ItemType.BOMB) {
                    safeSpawnsBomb = 0
                } else {
                    safeSpawnsBomb += 1
                }

                val delaySpeed = when(activeItemType) {
                    ItemType.GOLDEN -> 1000L
                    ItemType.BOMB -> 800L
                    else -> (3000L - (level * 300L)).coerceAtLeast(1000L)
                }
                delay(delaySpeed.milliseconds)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {

        val bgGradientLv = Brush.verticalGradient(
            colors = listOf(
                colorResource(id = R.color.color_a05a2c),
                colorResource(id = R.color.color_783e19)
            )
        )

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

            // 1. Hitung progress & persen otomatis dari score dan targetScore
            val levelProgress = (score.toFloat() / targetScore.coerceAtLeast(1)).coerceIn(0f, 1f)
            val progressPercent = (levelProgress * 100).toInt()

            // 2. Konversi timeLeftProgress (0f..1f elapsed) ke sisa detik (25..0)
            val remainingFraction = (1f - timeLeftProgress).coerceIn(0f, 1f)
            val timeLeftSeconds = ceil(remainingFraction * (totalTime / 1000f)).toInt()

            val minutes = (timeLeftSeconds / 60).toString().padStart(2, '0')
            val seconds = (timeLeftSeconds % 60).toString().padStart(2, '0')
            val formattedTime = "$minutes:$seconds"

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
                            text = "LEVEL",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = brownBorder.copy(alpha = 0.7f)
                        )
                        Text(
                            text = level.toString().padStart(2, '0'),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = brownBorder
                        )
                    }

                    // SCORE
                    Column(
                        modifier = Modifier.weight(1.2f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "SCORE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = brownBorder.copy(alpha = 0.7f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.star),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = score.toString().padStart(2, '0'),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF2E7D32)
                            )
                            Text(
                                text = " / $targetScore",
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

                // Progress Bar Target Skor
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
                            .fillMaxWidth(levelProgress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(Color(0xFF4CAF50))
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Label LEVEL PROGRESS & Persentase
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LEVEL PROGRESS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = brownBorder.copy(alpha = 0.75f)
                    )
                    Text(
                        text = "$progressPercent%",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF2E7D32)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3), // 3 Kolom
                    modifier = Modifier.padding(bottom = 32.dp),
                ) {
                    items(9) { index ->
                        val isShowingPig = (index == activeMoleIndex) && isGameRunning

                        // 1. Setup Animasi Naik Turun (Translation Y)
                        val pigTranslationY by animateFloatAsState(
                            targetValue = if (isShowingPig) 0f else 150f,
                            animationSpec = tween(durationMillis = 200), // setDuration(200)
                            label = "PigYAnimation"
                        )

                        // 2. Setup Animasi Transparansi (Alpha)
                        val pigAlpha by animateFloatAsState(
                            targetValue = if (isShowingPig) 1f else 0f,
                            animationSpec = tween(durationMillis = 200),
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

                                    if (isShowingPig && isGameRunning) {
                                        when (activeItemType) {
                                            ItemType.NORMAL -> {
                                                score += 1
                                                soundManager.playClick(ItemType.NORMAL)
                                            }

                                            ItemType.BOMB -> {
                                                score = (score - 1).coerceAtLeast(0)
                                                soundManager.playClick(ItemType.BOMB)
                                            }

                                            ItemType.GOLDEN -> {
                                                score += 4
                                                soundManager.playClick(ItemType.GOLDEN)
                                            }
                                        }
                                    }
                                    val newText = FloatingTextData(type = activeItemType, holeIndex = index)
                                    floatingText = floatingText + newText
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_mole),
                                contentDescription = null
                            )

                            if (isShowingPig) {
                                val (itemImage, itemPadding) = when (activeItemType) {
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

    if (showDialog) {
        GameStatusDialog(
            score = score,
            isGameOver = isGameOver,
            onActionClick = {
                showDialog = false
                if (isGameOver) {
                    if (activity != null) {
                        adManager.showAd(activity) {
                            activity.runOnUiThread {
                                onNavigateBack()
                            }
                        }
                    }else {
                        onNavigateBack()
                    }
                } else {
                    // next level
                    level += 1
                    targetScore += level + 2
                    score = 0
                    timeLeftProgress = 0f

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

@Preview(showSystemUi = true)
@Composable
fun PlayMenuScreenPreview() {
    PlayScreen(onNavigateBack = {})
}