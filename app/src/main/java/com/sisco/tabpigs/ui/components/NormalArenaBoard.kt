package com.sisco.tabpigs.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.sisco.tabpigs.utils.ActiveMole
import com.sisco.tabpigs.utils.FloatingTextData
import com.sisco.tabpigs.utils.ItemType
import com.sisco.tabpigs.utils.LevelThemeAssets

@Composable
fun NormalArenaBoard(
    activeMoles: List<ActiveMole>,
    isGameRunning: Boolean,
    themeAssets: LevelThemeAssets,
    floatingTexts: List<FloatingTextData>,
    onMoleTap: (ActiveMole) -> Unit,
    onFloatingTextFinished: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = modifier
    ) {
        items(9) { index ->
            val activeMole = activeMoles.firstOrNull { it.holeIndex == index }
            val isShowingPig = activeMole != null && isGameRunning
            var displayedItemType by remember { mutableStateOf(ItemType.NORMAL) }
            if (activeMole != null) {
                displayedItemType = activeMole.type
            }

            // Animasi naik-turun & transparansi babi
            val pigTranslationY by animateFloatAsState(
                targetValue = if (isShowingPig) 0f else 120f,
                animationSpec = tween(durationMillis = 120),
                label = "PigYAnimation"
            )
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
                        interactionSource = remember { MutableInteractionSource() }
                    ) {
                        val tappedMole = activeMoles.firstOrNull { it.holeIndex == index }
                        if (tappedMole != null && isGameRunning) {
                            onMoleTap(tappedMole)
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

                val textsForThisHole = floatingTexts.filter { it.holeIndex == index }
                textsForThisHole.forEach { floatingItem ->
                    FloatingBubbleText(
                        itemType = floatingItem.type,
                        onAnimationFinished = { onFloatingTextFinished(floatingItem.id) }
                    )
                }
            }
        }
    }
}
