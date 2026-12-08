package com.sisco.tabpigs.ui.screen

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sisco.tabpigs.R
import com.sisco.tabpigs.ui.components.OutlinedText
import com.sisco.tabpigs.utils.GameSaveRepository
import com.sisco.tabpigs.utils.Globals
import com.sisco.tabpigs.utils.getLevelThemeAssets
import kotlin.math.roundToInt

// Rasio default potongan peta (1080 x 2160) sebagai fallback jika intrinsicSize belum tersedia
private const val DEFAULT_MAP_TILE_ASPECT_RATIO = 1080f / 2160f

/**
 * Koordinat relatif tiap titik lubang mole di dalam 1 potongan peta:
 * - x: 0.0f (paling kiri) .. 0.5f (tengah) .. 1.0f (paling kanan)
 * - y: 0.0f (paling atas) .. 0.5f (tengah) .. 1.0f (paling bawah)
 */
private data class LevelNodePosition(
    val level: Int,
    val x: Float,
    val y: Float
)

private data class SagaPageConfig(
    @DrawableRes val backgroundRes: Int,
    val nodes: List<LevelNodePosition>,
    @DrawableRes val topTransitionRes: Int? = null
)

// =====================================================================
// ATUR POSISI MOLE DI SINI (x = kiri->kanan, y = atas->bawah)
// =====================================================================

// Potongan 1 (Atas): bg_level_map_1_5.webp -> Level 1 (paling atas) turun ke Level 5
private val PAGE_1_5_POSITIONS = listOf(
    LevelNodePosition(level = 1, x = 0.52f, y = 0.28f),
    LevelNodePosition(level = 2, x = 0.44f, y = 0.44f),
    LevelNodePosition(level = 3, x = 0.52f, y = 0.60f),
    LevelNodePosition(level = 4, x = 0.48f, y = 0.76f),
    LevelNodePosition(level = 5, x = 0.56f, y = 0.94f),
)

// Potongan 2: bg_level_map_6_10.webp -> Level 6 turun ke Level 10 (Boss)
private val PAGE_6_10_POSITIONS = listOf(
    LevelNodePosition(level = 6, x = 0.50f, y = 0.12f),
    LevelNodePosition(level = 7, x = 0.50f, y = 0.28f),
    LevelNodePosition(level = 8, x = 0.30f, y = 0.46f),
    LevelNodePosition(level = 9, x = 0.64f, y = 0.62f),
    LevelNodePosition(level = 10, x = 0.50f, y = 0.80f),
)

// Potongan 3: bg_level_map_11_15.webp -> Level 11 turun ke Level 15
private val PAGE_11_15_POSITIONS = listOf(
    LevelNodePosition(level = 11, x = 0.42f, y = 0.18f),
    LevelNodePosition(level = 12, x = 0.52f, y = 0.30f),
    LevelNodePosition(level = 13, x = 0.42f, y = 0.46f),
    LevelNodePosition(level = 14, x = 0.58f, y = 0.62f),
    LevelNodePosition(level = 15, x = 0.48f, y = 0.82f),
)

// Potongan 4 (Bawah): bg_level_map_16_20.webp -> Level 16 turun ke Level 20 (Boss)
private val PAGE_16_20_POSITIONS = listOf(
    LevelNodePosition(level = 16, x = 0.52f, y = 0.12f),
    LevelNodePosition(level = 17, x = 0.50f, y = 0.30f),
    LevelNodePosition(level = 18, x = 0.40f, y = 0.46f),
    LevelNodePosition(level = 19, x = 0.54f, y = 0.60f),
    LevelNodePosition(level = 20, x = 0.50f, y = 0.80f),
)

private val SAGA_PAGES = listOf(
    SagaPageConfig(
        backgroundRes = R.drawable.bg_level_map_1_5,
        nodes = PAGE_1_5_POSITIONS
    ),
    SagaPageConfig(
        backgroundRes = R.drawable.bg_level_map_6_10,
        nodes = PAGE_6_10_POSITIONS
    ),
    SagaPageConfig(
        backgroundRes = R.drawable.bg_level_map_11_15,
        nodes = PAGE_11_15_POSITIONS,
        topTransitionRes = R.drawable.ic_grass_transition_1
    ),
    SagaPageConfig(
        backgroundRes = R.drawable.bg_level_map_16_20,
        nodes = PAGE_16_20_POSITIONS
    )
)

@Composable
fun SagaMapScreen(
    onNavigateBack: () -> Unit,
    onLevelClick: (Int) -> Unit,
    previewUnlockedLevel: Int? = null
) {
    val context = LocalContext.current
    val saveGameRepo = remember { GameSaveRepository(context) }

    val savedHighestLevel by if (previewUnlockedLevel != null) {
        remember(previewUnlockedLevel) { mutableStateOf(previewUnlockedLevel) }
    } else {
        saveGameRepo.highestUnlockedLevel.collectAsState(initial = 1)
    }

    val highestUnlockedLevel = savedHighestLevel
    val currentPigLevel = highestUnlockedLevel.coerceIn(1, Globals.MAX_LEVEL)

    val scrollState = rememberScrollState()

    // Pastikan saat layar pertama kali dibuka selalu mulai dari paling atas (Level 1 - 5)
    LaunchedEffect(Unit) {
        scrollState.scrollTo(0)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF3E6B27))
    ) {
        // Konten Peta Mengular (Scrollable tanpa center-crop):
        // Tiap potongan memakai lebar penuh + aspectRatio asli gambar agar sambungan menyatu mulus.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            SAGA_PAGES.forEach { page ->
                SagaMapPage(
                    backgroundRes = page.backgroundRes,
                    nodes = page.nodes,
                    topTransitionRes = page.topTransitionRes,
                    highestUnlockedLevel = highestUnlockedLevel,
                    currentPigLevel = currentPigLevel,
                    onLevelClick = onLevelClick,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Header Atas Mengambang (Back + Judul Peta + Progres Level)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 42.dp, start = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(color = colorResource(id = R.color.color_a96628))
                    .border(
                        width = 3.5.dp,
                        color = colorResource(id = R.color.color_482307),
                        shape = CircleShape
                    )
                    .clickable { onNavigateBack() },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_back),
                    contentDescription = "Back",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                OutlinedText(
                    text = stringResource(id = R.string.saga_map_title),
                    fillColor = colorResource(id = R.color.color_ffd54f),
                    outlineColor = colorResource(id = R.color.color_63320c),
                    fontSize = 24.sp,
                    outlineWidth = 12f
                )
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .background(
                            color = Color(0xCC4A2306),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .border(
                            width = 1.5.dp,
                            color = colorResource(id = R.color.color_ffd54f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "LV $currentPigLevel / ${Globals.MAX_LEVEL}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // Penyeimbang kanan agar judul tepat di tengah
            Spacer(modifier = Modifier.size(42.dp))
        }

        // Tombol Cepat "MAIN LV. X" di bawah untuk kenyamanan bermain 1 tangan
        val isCurrentBoss = currentPigLevel % 10 == 0
        val currentThemeAssets = getLevelThemeAssets(currentPigLevel)
        val buttonGradient = Brush.verticalGradient(
            colors = if (isCurrentBoss) {
                listOf(Color(0xFFEF5350), Color(0xFFC62828))
            } else {
                listOf(Color(0xFF4ADE80), Color(0xFF16A34A))
            }
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(brush = buttonGradient)
                .border(
                    width = 3.dp,
                    color = colorResource(id = R.color.color_482307),
                    shape = RoundedCornerShape(24.dp)
                )
                .clickable { onLevelClick(currentPigLevel) }
                .padding(horizontal = 28.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(
                        id = if (isCurrentBoss) currentThemeAssets.goldenPigRes else currentThemeAssets.normalPigRes
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = if (isCurrentBoss) {
                        stringResource(id = R.string.play_boss_level, currentPigLevel)
                    } else {
                        stringResource(id = R.string.play_level, currentPigLevel)
                    },
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun SagaMapPage(
    @DrawableRes backgroundRes: Int,
    nodes: List<LevelNodePosition>,
    highestUnlockedLevel: Int,
    currentPigLevel: Int,
    onLevelClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes topTransitionRes: Int? = null
) {
    val density = LocalDensity.current
    val backgroundPainter = painterResource(id = backgroundRes)
    val tileAspectRatio = remember(backgroundPainter) {
        val intrinsic = backgroundPainter.intrinsicSize
        if (intrinsic.isSpecified && intrinsic.width > 0f && intrinsic.height > 0f) {
            intrinsic.width / intrinsic.height
        } else {
            DEFAULT_MAP_TILE_ASPECT_RATIO
        }
    }

    BoxWithConstraints(
        modifier = modifier.aspectRatio(tileAspectRatio)
    ) {
        val pageWidthPx = with(density) { maxWidth.toPx() }
        val pageHeightPx = with(density) { maxHeight.toPx() }

        // Container sudah memakai aspectRatio asli gambar -> FillBounds mencegah celah 1px antar potongan tanpa distorsi
        Image(
            painter = backgroundPainter,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize()
        )

        // Gambar transisi antar chapter tepat di perbatasan atas potongan peta (menutup garis potong antar biome)
        topTransitionRes?.let { transitionRes ->
            val transitionPainter = painterResource(id = transitionRes)
            val transitionAspectRatio = remember(transitionPainter) {
                val intrinsic = transitionPainter.intrinsicSize
                if (intrinsic.isSpecified && intrinsic.width > 0f && intrinsic.height > 0f) {
                    intrinsic.width / intrinsic.height
                } else {
                    8f
                }
            }
            val transitionHeightPx = pageWidthPx / transitionAspectRatio

            Image(
                painter = transitionPainter,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(transitionAspectRatio)
                    .align(Alignment.TopCenter)
                    .offset {
                        IntOffset(
                            x = 0,
                            y = -(transitionHeightPx * 0.62f).roundToInt()
                        )
                    }
            )
        }

        nodes.forEach { node ->
            val level = node.level
            val isBoss = (level % 10 == 0)
            // Ukuran node proporsional terhadap lebar peta agar tidak saling bertabrakan di berbagai ukuran layar
            val nodeSizeDp = if (isBoss) maxWidth * 0.25f else maxWidth * 0.21f
            val nodeSizePx = with(density) { nodeSizeDp.toPx() }

            SagaLevelNode(
                level = level,
                isUnlocked = level <= highestUnlockedLevel,
                isCompleted = level < highestUnlockedLevel,
                isCurrent = level == currentPigLevel,
                isBoss = isBoss,
                onClick = { onLevelClick(level) },
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (pageWidthPx * node.x - nodeSizePx / 2f).roundToInt(),
                            y = (pageHeightPx * node.y - nodeSizePx / 2f).roundToInt()
                        )
                    }
                    .size(nodeSizeDp)
            )
        }
    }
}

@Composable
private fun SagaLevelNode(
    level: Int,
    isUnlocked: Boolean,
    isCompleted: Boolean,
    isCurrent: Boolean,
    isBoss: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeAssets = getLevelThemeAssets(level)

    // Animasi mantul lembut khusus untuk posisi Pig pemain saat ini
    val infiniteTransition = rememberInfiniteTransition(label = "PigIdleBounce")
    val bounceOffsetY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PigBounceY"
    )

    val moleAlpha = if (isUnlocked) 1f else 0.55f
    val brownBorder = colorResource(id = R.color.color_482307)

    val badgeBackground = when {
        isBoss && isUnlocked -> Color(0xFFD32F2F)
        isCurrent -> Color(0xFFF59E0B)
        isCompleted -> Color(0xFF2E7D32)
        else -> Color(0xFF5D4037)
    }

    BoxWithConstraints(
        modifier = modifier.clickable(
            enabled = isUnlocked,
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
            onClick = onClick
        ),
        contentAlignment = Alignment.Center
    ) {
        val pigSize = maxWidth * 0.64f
        val starSize = maxWidth * 0.24f

        // Gundukan tanah sesuai chapter level (Lv 1-10 vs Lv 11-20)
        Image(
            painter = painterResource(id = themeAssets.holeRes),
            contentDescription = "Level $level",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize(if (isBoss) 0.94f else 0.88f)
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
                .alpha(moleAlpha)
        )

        // Karakter Babi sesuai chapter: Normal Pig pada posisi pemain saat ini, atau Golden Pig pada Boss (10/20)
        if (isCurrent || isBoss) {
            val pigRes = if (isBoss) themeAssets.goldenPigRes else themeAssets.normalPigRes
            val pigAlpha = if (isUnlocked) 1f else 0.6f
            Image(
                painter = painterResource(id = pigRes),
                contentDescription = if (isBoss) "Boss Level $level" else "Current Level $level",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(pigSize)
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        translationY = if (isCurrent) bounceOffsetY else 0f
                        alpha = pigAlpha
                    }
            )
        }

        // Bintang penanda untuk level yang sudah diselesaikan
        if (isCompleted) {
            Image(
                painter = painterResource(id = R.drawable.star),
                contentDescription = "Completed",
                modifier = Modifier
                    .size(starSize)
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 4.dp)
            )
        }

        // Badge nomor level di bagian bawah lubang mole
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .background(
                    color = badgeBackground,
                    shape = RoundedCornerShape(10.dp)
                )
                .border(
                    width = 1.8.dp,
                    color = if (isCurrent) colorResource(id = R.color.color_ffd54f) else brownBorder,
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(horizontal = 8.dp, vertical = 1.5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isBoss) "BOSS $level" else "LV $level",
                color = if (isUnlocked) Color.White else Color.White.copy(alpha = 0.7f),
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Preview(showSystemUi = true, name = "Saga Map Gabungan (Lv 1-20)")
@Composable
fun SagaMapFullPreview() {
    SagaMapScreen(
        onNavigateBack = {},
        onLevelClick = {},
        previewUnlockedLevel = 11
    )
}

@Preview(showBackground = true, widthDp = 390, name = "Potongan 1 (Lv 1-5)")
@Composable
fun SagaMapPage1To5Preview() {
    SagaMapPage(
        backgroundRes = R.drawable.bg_level_map_1_5,
        nodes = PAGE_1_5_POSITIONS,
        highestUnlockedLevel = 3,
        currentPigLevel = 3,
        onLevelClick = {},
        modifier = Modifier.fillMaxWidth()
    )
}

@Preview(showBackground = true, widthDp = 390, name = "Potongan 2 (Lv 6-10)")
@Composable
fun SagaMapPage6To10Preview() {
    SagaMapPage(
        backgroundRes = R.drawable.bg_level_map_6_10,
        nodes = PAGE_6_10_POSITIONS,
        highestUnlockedLevel = 10,
        currentPigLevel = 10,
        onLevelClick = {},
        modifier = Modifier.fillMaxWidth()
    )
}

@Preview(showBackground = true, widthDp = 390, name = "Potongan 3 (Lv 11-15)")
@Composable
fun SagaMapPage11To15Preview() {
    SagaMapPage(
        backgroundRes = R.drawable.bg_level_map_11_15,
        nodes = PAGE_11_15_POSITIONS,
        topTransitionRes = R.drawable.ic_grass_transition_1,
        highestUnlockedLevel = 13,
        currentPigLevel = 13,
        onLevelClick = {},
        modifier = Modifier.fillMaxWidth()
    )
}

@Preview(showBackground = true, widthDp = 390, name = "Potongan 4 (Lv 16-20)")
@Composable
fun SagaMapPage16To20Preview() {
    SagaMapPage(
        backgroundRes = R.drawable.bg_level_map_16_20,
        nodes = PAGE_16_20_POSITIONS,
        highestUnlockedLevel = 20,
        currentPigLevel = 20,
        onLevelClick = {},
        modifier = Modifier.fillMaxWidth()
    )
}

@Preview(showBackground = true, widthDp = 390, heightDp = 1560, name = "Transisi Lv 10 ke Lv 11")
@Composable
fun SagaMapTransition10To11Preview() {
    Column(modifier = Modifier.fillMaxWidth()) {
        SagaMapPage(
            backgroundRes = R.drawable.bg_level_map_6_10,
            nodes = PAGE_6_10_POSITIONS,
            highestUnlockedLevel = 11,
            currentPigLevel = 11,
            onLevelClick = {},
            modifier = Modifier.fillMaxWidth()
        )
        SagaMapPage(
            backgroundRes = R.drawable.bg_level_map_11_15,
            nodes = PAGE_11_15_POSITIONS,
            topTransitionRes = R.drawable.ic_grass_transition_1,
            highestUnlockedLevel = 11,
            currentPigLevel = 11,
            onLevelClick = {},
            modifier = Modifier.fillMaxWidth()
        )
    }
}
