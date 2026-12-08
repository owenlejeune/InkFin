package com.owenlejeune.inkfin.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowWidthSizeClass
import com.owenlejeune.inkfin.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    uiState: ReaderUiState,
    onBackClick: () -> Unit,
    onNextPage: () -> Unit,
    onPreviousPage: () -> Unit,
    onSeekToPage: (Int) -> Unit,
    onToggleControls: () -> Unit,
    onToggleDualPage: (Boolean) -> Unit,
    onToggleRtl: () -> Unit
) {
    val windowAdaptiveInfo = currentWindowAdaptiveInfo()
    val isExpandedOrFoldable = windowAdaptiveInfo.windowSizeClass.windowWidthSizeClass != WindowWidthSizeClass.COMPACT
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    LaunchedEffect(isExpandedOrFoldable, screenWidthDp) {
        if (screenWidthDp > 600) {
            onToggleDualPage(true)
        } else {
            onToggleDualPage(false)
        }
    }

    Scaffold(
        containerColor = Color.Black
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Main Reader Image Layout
            TwoPageReaderLayout(
                pages = uiState.pages,
                currentPageIndex = uiState.currentPageIndex,
                isDualPageMode = uiState.isDualPageMode,
                isRightToLeft = uiState.isRightToLeft,
                onTapLeft = onPreviousPage,
                onTapRight = onNextPage,
                onTapCenter = onToggleControls,
                modifier = Modifier.fillMaxSize()
            )

            // Top Overlay Bar
            AnimatedVisibility(
                visible = uiState.showControls,
                enter = fadeIn(animationSpec = effectsSpec),
                exit = fadeOut(animationSpec = effectsSpec),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                TopAppBar(
                    title = {
                        Text(
                            text = uiState.bookName,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = Color.White
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = Color.White
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { onToggleDualPage(!uiState.isDualPageMode) }) {
                            Icon(
                                imageVector = if (uiState.isDualPageMode) {
                                    Icons.AutoMirrored.Rounded.MenuBook
                                } else {
                                    Icons.Rounded.AutoStories
                                },
                                contentDescription = stringResource(R.string.action_toggle_dual_page),
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = onToggleRtl) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = stringResource(R.string.action_toggle_manga_mode),
                                tint = if (uiState.isRightToLeft) MaterialTheme.colorScheme.primary else Color.White
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Black.copy(alpha = 0.75f)
                    )
                )
            }

            // Bottom Overlay Scrubber Bar
            AnimatedVisibility(
                visible = uiState.showControls,
                enter = fadeIn(animationSpec = effectsSpec),
                exit = fadeOut(animationSpec = effectsSpec),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val displayPage = uiState.currentPageIndex + 1
                    val maxPage = uiState.totalPages.coerceAtLeast(1)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.label_page_indicator, displayPage, maxPage),
                            style = MaterialTheme.typography.bodyMediumEmphasized,
                            color = Color.White
                        )

                        if (uiState.isRightToLeft) {
                            Text(
                                text = stringResource(R.string.label_rtl_manga),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (maxPage > 1) {
                        Slider(
                            value = uiState.currentPageIndex.toFloat(),
                            onValueChange = { onSeekToPage(it.toInt()) },
                            valueRange = 0f..(maxPage - 1).toFloat(),
                            steps = (maxPage - 2).coerceAtLeast(0),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
