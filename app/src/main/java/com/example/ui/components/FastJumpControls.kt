package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyanGlowSurface
import com.example.ui.theme.DimSlateText
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import kotlin.math.roundToInt

/**
 * Fast-navigation bar with interactive Slider + Top/Bottom & page jump pills.
 * Built for both touch scrubbing and Android TV / STB D-Pad remotes so users
 * can reach the bottom-most group or channel in one action.
 */
@Composable
fun FastJumpSliderBar(
    currentIndex: Int,
    totalCount: Int,
    onJumpToIndex: (Int) -> Unit,
    onJumpToBottom: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    testTagPrefix: String = "fast_jump"
) {
    if (totalCount <= 1) return

    val lastIndex = (totalCount - 1).coerceAtLeast(1)
    val clampedIndex = currentIndex.coerceIn(0, lastIndex)

    var isDragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(clampedIndex.toFloat()) }
    val sliderPos = if (isDragging) dragValue else clampedIndex.toFloat()
    val displayNumber = (sliderPos.roundToInt() + 1).coerceIn(1, totalCount)

    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.85f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "#$displayNumber/$totalCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FastJumpChip(
                        label = if (compact) "" else "Atas",
                        icon = Icons.Default.KeyboardDoubleArrowUp,
                        contentDescription = "Ke paling atas",
                        highlight = false,
                        onClick = { onJumpToIndex(0) },
                        modifier = Modifier.testTag("${testTagPrefix}_top")
                    )

                    if (!compact && totalCount > 25) {
                        val step = (totalCount / 8).coerceIn(10, 50)
                        FastJumpChip(
                            label = "-$step",
                            icon = null,
                            contentDescription = "Naik $step baris",
                            highlight = false,
                            onClick = { onJumpToIndex((clampedIndex - step).coerceAtLeast(0)) },
                            modifier = Modifier.testTag("${testTagPrefix}_page_up")
                        )
                        FastJumpChip(
                            label = "+$step",
                            icon = null,
                            contentDescription = "Turun $step baris",
                            highlight = false,
                            onClick = { onJumpToIndex((clampedIndex + step).coerceAtMost(lastIndex)) },
                            modifier = Modifier.testTag("${testTagPrefix}_page_down")
                        )
                    }

                    FastJumpChip(
                        label = if (compact) "Bawah" else "Bawah",
                        icon = Icons.Default.KeyboardDoubleArrowDown,
                        contentDescription = "Ke paling bawah",
                        highlight = true,
                        onClick = onJumpToBottom,
                        modifier = Modifier.testTag("${testTagPrefix}_bottom")
                    )
                }
            }

            Spacer(Modifier.height(2.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
                contentAlignment = Alignment.Center
            ) {
                Slider(
                    value = sliderPos.coerceIn(0f, lastIndex.toFloat()),
                    onValueChange = { value ->
                        isDragging = true
                        dragValue = value
                        onJumpToIndex(value.roundToInt().coerceIn(0, lastIndex))
                    },
                    onValueChangeFinished = {
                        isDragging = false
                    },
                    valueRange = 0f..lastIndex.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = ElectricCyan,
                        activeTrackColor = ElectricCyan,
                        inactiveTrackColor = SlateBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${testTagPrefix}_slider")
                )
            }
        }
    }
}

@Composable
private fun FastJumpChip(
    label: String,
    icon: ImageVector?,
    contentDescription: String,
    highlight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .tvFocusable(
                shape = RoundedCornerShape(7.dp),
                selected = highlight,
                onClick = onClick
            )
            .background(if (highlight) CyanGlowSurface else SlateCardElevated)
            .padding(horizontal = if (label.isEmpty()) 6.dp else 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (highlight) ElectricCyan else SilverText,
                modifier = Modifier.size(14.dp)
            )
            if (label.isNotEmpty()) {
                Spacer(Modifier.width(2.dp))
            }
        }
        if (label.isNotEmpty()) {
            Text(
                text = label,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
                color = if (highlight) ElectricCyan else IceWhite,
                maxLines = 1
            )
        }
    }
}

/**
 * Compact D-Pad focusable quick utility button for TV / STB headers.
 */
@Composable
fun TvQuickActionChip(
    label: String,
    icon: ImageVector,
    contentDescription: String,
    accentColor: Color = ElectricCyan,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .tvFocusable(
                shape = RoundedCornerShape(8.dp),
                selected = highlighted,
                onClick = onClick
            )
            .background(if (highlighted) CyanGlowSurface else SlateCard)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (highlighted) accentColor else SilverText,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) accentColor else IceWhite,
            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
