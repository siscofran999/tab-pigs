package com.sisco.tabpigs.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sisco.tabpigs.R

@Composable
fun PlayHudHeader(
    level: Int,
    isBossLevel: Boolean,
    currentValue: Int,
    maxValue: Int,
    formattedTime: String,
    isTimeLow: Boolean,
    modifier: Modifier = Modifier
) {
    val brownBorder = colorResource(id = R.color.color_4a2306)
    val rawProgress = (currentValue.toFloat() / maxValue.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animatedBarProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 120),
        label = "HudBarProgress"
    )
    val progressPercent = (rawProgress * 100).toInt()

    Column(
        modifier = modifier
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
                        text = currentValue.toString().padStart(2, '0'),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isBossLevel) Color(0xFFD32F2F) else Color(0xFF2E7D32)
                    )
                    Text(
                        text = " / $maxValue",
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
                    color = if (isTimeLow) colorResource(id = R.color.red) else brownBorder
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
}

@Preview(showBackground = true)
@Composable
fun PlayHudHeaderPreview() {
    PlayHudHeader(
        level = 11,
        isBossLevel = false,
        currentValue = 18,
        maxValue = 36,
        formattedTime = "00:25",
        isTimeLow = false
    )
}
