package com.sisco.tabpigs.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sisco.tabpigs.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

enum class BossPhase {
    ACTIVE,
    HIDING,
    BOMB_TRAP,
    RESPAWNING
}

data class BossHitFloatingText(
    val id: Long = System.nanoTime(),
    val holeIndex: Int,
    val text: String,
    val isHeal: Boolean = false,
    val offsetX: Int = 0,
    val offsetY: Int = 0
)

@Composable
fun BossArenaBoard(
    isGameRunning: Boolean,
    bossPhase: BossPhase,
    bossHoleIndex: Int,
    bombHoleIndex: Int,
    bombClickable: Boolean,
    bossHitTrigger: Int,
    floatingTexts: List<BossHitFloatingText>,
    onBossHit: () -> Unit,
    onBombHit: () -> Unit,
    onFloatingTextFinished: (Long) -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes bossDrawableRes: Int = R.drawable.ic_golden_pig_lv_1_10,
    @DrawableRes bombDrawableRes: Int = R.drawable.ic_pig_bomb_lv1_10,
    @DrawableRes holeDrawableRes: Int = R.drawable.ic_mole_lv_1_10
) {
    // Animasi Squash & Bounce + Hit Shake khusus saat Boss dipukul
    val bossScaleX = remember { Animatable(1f) }
    val bossScaleY = remember { Animatable(1f) }
    val bossShakeX = remember { Animatable(0f) }

    LaunchedEffect(bossHitTrigger) {
        if (bossHitTrigger > 0) {
            // Squash cepat lalu memantul (Bounce)
            launch {
                bossScaleX.snapTo(1.14f)
                bossScaleX.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessHigh
                    )
                )
            }
            launch {
                bossScaleY.snapTo(0.84f)
                bossScaleY.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessHigh
                    )
                )
            }
            // Hit Shake kiri-kanan singkat
            launch {
                bossShakeX.snapTo(0f)
                bossShakeX.animateTo(-14f, tween(30))
                bossShakeX.animateTo(14f, tween(35))
                bossShakeX.animateTo(-8f, tween(30))
                bossShakeX.animateTo(0f, tween(30))
            }
        }
    }

    // Grid 2x2 lubang besar agar Boss Golden Pig (ukuran 2x) tampil dominan dan nyaman di-tap
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        for (row in 0 until 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (col in 0 until 2) {
                    val holeIndex = row * 2 + col
                    val isShowingBoss = isGameRunning && bossPhase == BossPhase.ACTIVE && holeIndex == bossHoleIndex
                    val isShowingBomb = isGameRunning && bossPhase == BossPhase.BOMB_TRAP && holeIndex == bombHoleIndex

                    val bossTranslationY by animateFloatAsState(
                        targetValue = if (isShowingBoss) 0f else 180f,
                        animationSpec = tween(durationMillis = 140),
                        label = "BossY_$holeIndex"
                    )
                    val bossAlpha by animateFloatAsState(
                        targetValue = if (isShowingBoss) 1f else 0f,
                        animationSpec = tween(durationMillis = 140),
                        label = "BossAlpha_$holeIndex"
                    )

                    val bombTranslationY by animateFloatAsState(
                        targetValue = if (isShowingBomb) 0f else 140f,
                        animationSpec = tween(durationMillis = 120),
                        label = "BossBombY_$holeIndex"
                    )
                    val bombAlpha by animateFloatAsState(
                        targetValue = if (isShowingBomb) 1f else 0f,
                        animationSpec = tween(durationMillis = 120),
                        label = "BossBombAlpha_$holeIndex"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clickable(
                                enabled = isShowingBoss || (isShowingBomb && bombClickable),
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) {
                                when {
                                    isShowingBoss -> onBossHit()
                                    isShowingBomb && bombClickable -> onBombHit()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        // Lubang Mole diperbesar menyesuaikan grid 2x2
                        Image(
                            painter = painterResource(id = holeDrawableRes),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Giant Golden Pig Boss (~2x ukuran babi normal)
                        if (isShowingBoss || bossAlpha > 0.01f) {
                            Image(
                                painter = painterResource(id = bossDrawableRes),
                                contentDescription = "Pig Boss",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        translationY = bossTranslationY
                                        translationX = if (holeIndex == bossHoleIndex) bossShakeX.value else 0f
                                        scaleX = if (holeIndex == bossHoleIndex) bossScaleX.value * 1.12f else 1.12f
                                        scaleY = if (holeIndex == bossHoleIndex) bossScaleY.value * 1.12f else 1.12f
                                        alpha = bossAlpha
                                    }
                                    .padding(PaddingValues(bottom = 48.dp, end = 4.dp))
                            )
                        }

                        // Pig Bomb Jebakan saat Boss bersembunyi
                        if (isShowingBomb || bombAlpha > 0.01f) {
                            Image(
                                painter = painterResource(id = bombDrawableRes),
                                contentDescription = "Pig Bomb Trap",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize(0.75f)
                                    .graphicsLayer {
                                        translationY = bombTranslationY
                                        alpha = bombAlpha
                                    }
                                    .padding(PaddingValues(bottom = 30.dp))
                            )
                        }

                        // Floating Text acak (-1 atau +1 HP) di sekitar Boss/lubang
                        val holeTexts = floatingTexts.filter { it.holeIndex == holeIndex }
                        holeTexts.forEach { floatingItem ->
                            BossFloatingBubbleText(
                                item = floatingItem,
                                onAnimationFinished = { onFloatingTextFinished(floatingItem.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BossFloatingBubbleText(
    item: BossHitFloatingText,
    onAnimationFinished: () -> Unit
) {
    var isAnimating by remember(item.id) { mutableStateOf(false) }

    LaunchedEffect(item.id) {
        isAnimating = true
        delay(420.milliseconds)
        onAnimationFinished()
    }

    val driftY by animateFloatAsState(
        targetValue = if (isAnimating) -65f else 0f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "BossFloatY"
    )

    val alpha by animateFloatAsState(
        targetValue = if (isAnimating) 0f else 1f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "BossFloatAlpha"
    )

    val fillColor = if (item.isHeal) Color(0xFFF87171) else Color(0xFFFFD54F)
    val fontSize = if (item.isHeal) 22.sp else 28.sp

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = item.offsetX.dp.roundToPx(),
                    y = (item.offsetY + driftY).dp.roundToPx()
                )
            }
            .alpha(alpha),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = item.text,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            color = Color(0xFF4A2306),
            textAlign = TextAlign.Center,
            style = TextStyle.Default.copy(
                drawStyle = Stroke(miter = 10f, width = 10f, join = StrokeJoin.Round),
                shadow = Shadow(color = Color(0x66000000), offset = Offset(0f, 3f), blurRadius = 4f)
            )
        )
        Text(
            text = item.text,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            color = fillColor,
            textAlign = TextAlign.Center
        )
    }
}

@Preview(showBackground = true)
@Composable
fun BossArenaBoardPreview() {
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.bg_whack_mole_lv1_10),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            BossArenaBoard(
                isGameRunning = true,
                bossPhase = BossPhase.BOMB_TRAP,
                bossHoleIndex = 0,
                bombHoleIndex = 1,
                bombClickable = false,
                bossHitTrigger = 0,
                floatingTexts = listOf(
                    BossHitFloatingText(id = 1L, holeIndex = 0, text = "-1", offsetX = 24, offsetY = -28)
                ),
                onBossHit = {},
                onBombHit = {},
                onFloatingTextFinished = {}
            )
        }
    }
}
