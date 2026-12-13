package com.tagforge.app.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.LocalTagForgePalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Reusable scrollable list with a right-side Apple/One-UI-style vertical Alphabet Index rail,
 * haptic feedback on letter change, and a frosted Apple Liquid Glass magnified letter lens.
 */
@Composable
fun <T> AlphabetIndexedList(
    items: List<T>,
    key: (T) -> Any,
    labelForLetter: (T) -> String,
    maxVisibleRailLabels: Int = 18,
    accentColor: Color = LiquidColors.AccentCyan,
    containScrollWithinList: Boolean = true,
    modifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    // Consume leftover vertical scroll/fling when reaching the top or bottom of this list
    // so scrolling inside the list stays strictly within its bounds and does not move the parent UI.
    val containVerticalScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset = Offset(x = 0f, y = available.y)

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity
            ): Velocity = Velocity(x = 0f, y = available.y)
        }
    }

    val indexEntries: List<Pair<String, Int>> = remember(items) {
        val map = linkedMapOf<String, Int>()
        items.forEachIndexed { idx, item ->
            val firstChar = labelForLetter(item).trim().firstOrNull()?.uppercaseChar()
            val letterKey = if (firstChar != null && firstChar.isLetter()) firstChar.toString() else "#"
            if (!map.containsKey(letterKey)) {
                map[letterKey] = idx
            }
        }
        map.entries.map { it.key to it.value }
    }

    val railLabels: List<String> = remember(indexEntries, maxVisibleRailLabels) {
        if (indexEntries.size <= maxVisibleRailLabels) {
            indexEntries.map { it.first }
        } else {
            List(maxVisibleRailLabels) { i ->
                val srcIdx = ((i.toFloat() / (maxVisibleRailLabels - 1)) * (indexEntries.size - 1))
                    .roundToInt()
                    .coerceIn(0, indexEntries.lastIndex)
                indexEntries[srcIdx].first
            }
        }
    }

    val showRail = indexEntries.size >= 3
    val currentEntries by rememberUpdatedState(indexEntries)
    var activeLetter by remember { mutableStateOf<String?>(null) }
    var lastDisplayLetter by remember { mutableStateOf("") }
    var pointerYInRail by remember { mutableFloatStateOf(0f) }
    var railHeightPx by remember { mutableFloatStateOf(1f) }

    val palette = LocalTagForgePalette.current
    val containerShape = RoundedCornerShape((16f * palette.cardCornerScale).dp)

    Box(
        modifier = modifier
            .then(
                if (containScrollWithinList) Modifier.nestedScroll(containVerticalScrollConnection)
                else Modifier
            )
            .clip(containerShape)
            .background(if (palette.isLight) palette.surfaceSubtle else Color.Black.copy(alpha = 0.20f))
            .border(1.dp, palette.borderSubtle, containerShape)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 8.dp,
                top = 8.dp,
                bottom = 8.dp,
                end = if (showRail) 40.dp else 8.dp
            ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(items, key = key) { item ->
                itemContent(item)
            }
        }

        // Wide 48dp touch hit-area on the right edge with systemGestureExclusion() so
        // Samsung/Android back-edge swipe never steals the first touch on the alphabet rail.
        if (showRail) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(48.dp)
                    .systemGestureExclusion()
                    .onSizeChanged { railHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            down.consume()
                            val pointerId = down.id

                            fun selectAtY(y: Float) {
                                val entries = currentEntries
                                if (entries.isEmpty()) return
                                val height = size.height.toFloat().coerceAtLeast(1f)
                                railHeightPx = height
                                pointerYInRail = y.coerceIn(0f, height)
                                val frac = (pointerYInRail / height).coerceIn(0f, 1f)
                                val entryIdx = (frac * (entries.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, entries.lastIndex)
                                val (letter, targetIdx) = entries[entryIdx]
                                if (activeLetter != letter) {
                                    activeLetter = letter
                                    lastDisplayLetter = letter
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scope.launch {
                                        listState.scrollToItem(targetIdx)
                                    }
                                }
                            }

                            try {
                                selectAtY(down.position.y)

                                while (true) {
                                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == pointerId }
                                        ?: event.changes.firstOrNull()
                                        ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    change.consume()
                                    selectAtY(change.position.y)
                                }
                            } finally {
                                activeLetter = null
                            }
                        }
                    },
                contentAlignment = Alignment.CenterEnd
            ) {
                // Sleek 26dp frosted visual rail centered inside the 48dp touch zone
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(vertical = 6.dp, horizontal = 5.dp)
                        .width(26.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(
                            if (activeLetter != null) accentColor.copy(alpha = if (palette.isLight) 0.16f else 0.22f)
                            else if (palette.isLight) palette.cardBase.copy(alpha = 0.90f) else palette.surfaceSubtle
                        )
                        .border(
                            width = 0.8.dp,
                            color = if (activeLetter != null) accentColor.copy(alpha = 0.65f)
                            else palette.borderSubtle,
                            shape = RoundedCornerShape(percent = 50)
                        )
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    railLabels.forEach { label ->
                        val isCurrent = activeLetter == label
                        Text(
                            text = label,
                            color = if (isCurrent) accentColor else LiquidColors.TextSecondary,
                            fontSize = if (isCurrent) 11.sp else 9.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                            lineHeight = 11.sp
                        )
                    }
                }
            }
        }

        // Frosted Apple Liquid Glass magnified letter lens following the finger
        val bubbleSizeDp = 68.dp
        val bubbleSizePx = with(density) { bubbleSizeDp.toPx() }
        val clampedOffsetY = (pointerYInRail - bubbleSizePx / 2f)
            .coerceIn(8f, (railHeightPx - bubbleSizePx - 8f).coerceAtLeast(8f))
            .roundToInt()

        AnimatedVisibility(
            visible = activeLetter != null,
            enter = fadeIn() + scaleIn(initialScale = 0.72f),
            exit = fadeOut() + scaleOut(targetScale = 0.72f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 54.dp)
                .offset { IntOffset(0, clampedOffsetY) }
        ) {
            Box(
                modifier = Modifier
                    .size(bubbleSizeDp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.cardElevated.copy(alpha = 0.96f),
                                palette.cardBase.copy(alpha = 0.94f)
                            )
                        )
                    )
                    .border(
                        width = 1.4.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.78f),
                                palette.borderStrong
                            )
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = activeLetter ?: lastDisplayLetter,
                    color = if (palette.isLight) accentColor else palette.textPrimary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
