package com.owenlejeune.inkfin.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowWidthSizeClass
import com.owenlejeune.inkfin.R
import com.owenlejeune.inkfin.core.data.viewmodel.ReaderUiState
import com.owenlejeune.inkfin.ui.components.reader.EpubReaderLayout
import com.owenlejeune.inkfin.ui.components.reader.TwoPageReaderLayout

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
    onToggleRtl: () -> Unit,
    onEpubPaginationUpdated: (Int, Int) -> Unit = { _, _ -> },
    onRetry: () -> Unit = {}
) {
    val windowAdaptiveInfo = currentWindowAdaptiveInfo()
    val verticalHinge = windowAdaptiveInfo.windowPosture.hingeList.firstOrNull { it.isVertical }
    val isExpandedOrMedium = windowAdaptiveInfo.windowSizeClass.windowWidthSizeClass != WindowWidthSizeClass.COMPACT
    val shouldUseDualPage = verticalHinge != null || isExpandedOrMedium
    val hingeGapDp = with(LocalDensity.current) {
        (verticalHinge?.bounds?.width ?: 0f).toDp()
    }
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    BackHandler(onBack = onBackClick)

    LaunchedEffect(shouldUseDualPage) {
        onToggleDualPage(shouldUseDualPage)
    }

    val backgroundColor = if (uiState.isEpubMode) {
        MaterialTheme.colorScheme.surface
    } else {
        Color.Black
    }

    Scaffold(
        containerColor = backgroundColor
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                uiState.isLoading -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val progress = uiState.downloadProgress
                        if (progress != null && progress in 0.01f..0.99f) {
                            CircularProgressIndicator(
                                progress = { progress },
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = stringResource(R.string.label_downloading_book, (progress * 100).toInt()),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                        } else {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = stringResource(R.string.label_preparing_book),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                        }
                    }
                }
                !uiState.errorMessage.isNullOrBlank() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = onRetry) {
                            Text(stringResource(R.string.btn_retry))
                        }
                    }
                }
                uiState.isEpubMode -> {
                    EpubReaderLayout(
                        chapters = uiState.epubChapters,
                        currentPageIndex = uiState.currentPageIndex,
                        initialFraction = uiState.initialEpubFraction,
                        isDualPageMode = uiState.isDualPageMode,
                        hingeGapDp = hingeGapDp,
                        onPaginationUpdated = onEpubPaginationUpdated,
                        onTapLeft = onPreviousPage,
                        onTapRight = onNextPage,
                        onTapCenter = onToggleControls,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    TwoPageReaderLayout(
                        pages = uiState.pages,
                        currentPageIndex = uiState.currentPageIndex,
                        isDualPageMode = uiState.isDualPageMode,
                        isRightToLeft = uiState.isRightToLeft,
                        hingeGapDp = hingeGapDp,
                        onTapLeft = onPreviousPage,
                        onTapRight = onNextPage,
                        onTapCenter = onToggleControls,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            AnimatedVisibility(
                visible = uiState.showControls || uiState.errorMessage != null,
                enter = fadeIn(animationSpec = effectsSpec),
                exit = fadeOut(animationSpec = effectsSpec),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                TopAppBar(
                    title = {
                        Text(
                            text = uiState.bookName,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                        if (!uiState.isEpubMode) {
                            IconButton(onClick = onToggleRtl) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = stringResource(R.string.action_toggle_manga_mode),
                                    tint = if (uiState.isRightToLeft) MaterialTheme.colorScheme.primary else Color.White
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Black.copy(alpha = 0.78f)
                    )
                )
            }

            AnimatedVisibility(
                visible = uiState.showControls && !uiState.isLoading && uiState.errorMessage == null && uiState.totalPages > 0,
                enter = fadeIn(animationSpec = effectsSpec),
                exit = fadeOut(animationSpec = effectsSpec),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.78f))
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
                            text = stringResource(
                                R.string.label_page_indicator,
                                displayPage,
                                maxPage
                            ),
                            style = MaterialTheme.typography.bodyMediumEmphasized,
                            color = Color.White
                        )

                        if (!uiState.isEpubMode && uiState.isRightToLeft) {
                            Text(
                                text = stringResource(R.string.label_rtl_manga),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (maxPage > 1) {
                        Slider(
                            value = uiState.currentPageIndex.toFloat().coerceIn(0f, (maxPage - 1).toFloat()),
                            onValueChange = { onSeekToPage(it.toInt()) },
                            valueRange = 0f..(maxPage - 1).toFloat(),
                            steps = if (maxPage <= 150) (maxPage - 2).coerceAtLeast(0) else 0,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
