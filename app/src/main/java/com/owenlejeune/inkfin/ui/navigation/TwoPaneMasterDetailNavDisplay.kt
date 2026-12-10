package com.owenlejeune.inkfin.ui.navigation

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import com.owenlejeune.inkfin.ui.helpers.LocalIsInTwoPane
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TwoPaneMasterDetailNavDisplay(
    navigation: Navigator<NavKey>,
    isExpanded: Boolean,
    entryProvider: (NavKey) -> NavEntry<NavKey>,
    isMasterScreen: (NavKey) -> Boolean = { it is AppScreen.Library },
    isFullScreenRoute: (NavKey) -> Boolean = { it is AppScreen.Reader },
    modifier: Modifier = Modifier,
) {
    val backStack = navigation.backStack

    val baseIndex = backStack.indexOfLast(isMasterScreen).coerceAtLeast(0)
    val detailBackStack = remember(backStack.toList(), baseIndex) {
        backStack.filterIndexed { index, _ -> index > baseIndex }
    }

    val isTopFullScreen = backStack.lastOrNull()?.let(isFullScreenRoute) == true
    val showDetails = isExpanded && detailBackStack.isNotEmpty() && !isTopFullScreen

    var predictiveDismissProgress by remember { mutableFloatStateOf(0f) }

    // Intercept back gesture when closing the last detail screen in two-pane mode
    PredictiveBackHandler(enabled = showDetails && detailBackStack.size == 1) { progress ->
        try {
            progress.collect { backEvent ->
                predictiveDismissProgress = backEvent.progress.coerceIn(0f, 1f)
            }
            predictiveDismissProgress = 0f
            navigation.popBackStack()
        } catch (_: CancellationException) {
            predictiveDismissProgress = 0f
        }
    }

    val targetDetailProgress = if (showDetails) {
        (1f - predictiveDismissProgress * 0.35f).coerceIn(0f, 1f)
    } else {
        0f
    }
    val detailProgressState = animateFloatAsState(
        targetValue = targetDetailProgress,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "DetailPaneProgress",
    )
    val isRightPaneAnimating by remember { derivedStateOf { detailProgressState.value > 0f } }

    val lastValidDetailBackStack = remember { mutableStateOf<List<NavKey>>(emptyList()) }
    if (detailBackStack.isNotEmpty()) {
        lastValidDetailBackStack.value = detailBackStack
    }
    LaunchedEffect(showDetails, isRightPaneAnimating) {
        if (!showDetails && !isRightPaneAnimating) {
            lastValidDetailBackStack.value = emptyList()
        }
    }

    val dividerThickness = 1.dp
    val showRightPane = isExpanded && !isTopFullScreen && (showDetails || isRightPaneAnimating) && lastValidDetailBackStack.value.isNotEmpty()

    val masterBackStack by remember(backStack.toList(), isExpanded, isTopFullScreen) {
        derivedStateOf {
            if (isTopFullScreen || !isExpanded) {
                backStack.toList()
            } else {
                val idx = backStack.indexOfLast(isMasterScreen).coerceAtLeast(0)
                backStack.take(idx + 1)
            }
        }
    }

    Layout(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clipToBounds(),
        content = {
            Box(
                modifier = Modifier.layout { measurable, constraints ->
                    val totalWidth = constraints.maxWidth
                    val totalHeight = constraints.maxHeight
                    val progress = if (isExpanded && !isTopFullScreen) detailProgressState.value.coerceIn(0f, 1f) else 0f
                    val masterWidth = if (progress > 0f) {
                        val fullRightWidth = (totalWidth / 2f).roundToInt()
                        val visibleRightWidth = (fullRightWidth * progress).roundToInt()
                        (totalWidth - visibleRightWidth).coerceAtLeast(0)
                    } else {
                        totalWidth
                    }
                    val placeable = measurable.measure(Constraints.fixed(masterWidth, totalHeight))
                    layout(totalWidth, totalHeight) {
                        placeable.placeRelative(0, 0)
                    }
                }
            ) {
                NavDisplay(
                    backStack = masterBackStack,
                    onBack = { navigation.popBackStack() },
                    transitionSpec = { forwardSlideTransform() },
                    popTransitionSpec = { popSlideTransform() },
                    predictivePopTransitionSpec = { _ -> predictivePopSlideTransform() },
                    entryProvider = entryProvider,
                )
            }

            if (showRightPane) {
                VerticalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    thickness = dividerThickness,
                )

                Box(
                    modifier = Modifier.background(MaterialTheme.colorScheme.background)
                ) {
                    CompositionLocalProvider(LocalIsInTwoPane provides true) {
                        NavDisplay(
                            backStack = lastValidDetailBackStack.value,
                            onBack = { navigation.popBackStack() },
                            transitionSpec = { forwardSlideTransform() },
                            popTransitionSpec = { popSlideTransform() },
                            predictivePopTransitionSpec = { _ -> predictivePopSlideTransform() },
                            entryProvider = entryProvider,
                        )
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val totalWidth = constraints.maxWidth
        val totalHeight = constraints.maxHeight

        if (measurables.size == 1) {
            val masterPlaceable = measurables[0].measure(Constraints.fixed(totalWidth, totalHeight))
            layout(totalWidth, totalHeight) {
                masterPlaceable.placeRelative(0, 0)
            }
        } else {
            val dividerPx = dividerThickness.roundToPx().coerceAtMost(totalWidth)
            val fullRightWidth = ((totalWidth - dividerPx) / 2f).roundToInt().coerceAtLeast(0) + dividerPx
            val fullDetailWidth = (fullRightWidth - dividerPx).coerceAtLeast(0)
            val splitMasterWidth = (totalWidth - fullRightWidth).coerceAtLeast(0)
            val directionSign = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f

            val masterPlaceable = measurables[0].measure(Constraints.fixed(totalWidth, totalHeight))
            val dividerPlaceable = measurables[1].measure(Constraints.fixed(dividerPx, totalHeight))
            val detailPlaceable = measurables[2].measure(Constraints.fixed(fullDetailWidth, totalHeight))

            layout(totalWidth, totalHeight) {
                masterPlaceable.placeRelative(0, 0)
                dividerPlaceable.placeRelativeWithLayer(splitMasterWidth, 0) {
                    val progress = detailProgressState.value.coerceIn(0f, 1f)
                    val visibleRightWidth = (fullRightWidth * progress).roundToInt()
                    translationX = directionSign * (fullRightWidth - visibleRightWidth)
                }
                detailPlaceable.placeRelativeWithLayer(splitMasterWidth + dividerPx, 0) {
                    val progress = detailProgressState.value.coerceIn(0f, 1f)
                    val visibleRightWidth = (fullRightWidth * progress).roundToInt()
                    translationX = directionSign * (fullRightWidth - visibleRightWidth)
                }
            }
        }
    }
}
