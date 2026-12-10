package com.owenlejeune.inkfin.ui.screens

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowWidthSizeClass
import com.owenlejeune.inkfin.R
import com.owenlejeune.inkfin.core.data.viewmodel.ReaderViewModel
import com.owenlejeune.inkfin.ui.components.reader.EpubReaderLayout
import com.owenlejeune.inkfin.ui.components.reader.TwoPageReaderLayout
import kotlinx.coroutines.CancellationException
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    bookId: String,
    onBackClick: () -> Unit,
    readerViewModel: ReaderViewModel = koinViewModel(
        key = bookId,
        parameters = { parametersOf(bookId) }
    )
) {
    val uiState by readerViewModel.uiState.collectAsStateWithLifecycle()
    val windowAdaptiveInfo = currentWindowAdaptiveInfo()
    val verticalHinge = windowAdaptiveInfo.windowPosture.hingeList.firstOrNull { it.isVertical }
    val isExpandedOrMedium = windowAdaptiveInfo.windowSizeClass.windowWidthSizeClass != WindowWidthSizeClass.COMPACT
    val shouldUseDualPage = verticalHinge != null || isExpandedOrMedium
    val hingeGapDp = with(LocalDensity.current) {
        (verticalHinge?.bounds?.width ?: 0f).toDp()
    }
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    PredictiveBackHandler(enabled = true) { progress ->
        try {
            progress.collect { _ -> }
            readerViewModel.onCloseReader(onBackClick)
        } catch (_: CancellationException) {
        }
    }

    LaunchedEffect(shouldUseDualPage) {
        readerViewModel.setDualPageMode(shouldUseDualPage)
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
                        val progressPct = uiState.downloadPercentageText
                        if (progressPct != null && progressPct in 1..99) {
                            CircularProgressIndicator(
                                progress = { uiState.downloadProgress ?: 0f },
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = stringResource(R.string.label_downloading_book, progressPct),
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
                            text = uiState.errorMessage ?: "",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = readerViewModel::retryLoad) {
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
                        onPaginationUpdated = readerViewModel::updateEpubPagination,
                        onTapLeft = readerViewModel::previousPage,
                        onTapRight = readerViewModel::nextPage,
                        onTapCenter = readerViewModel::toggleControls,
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
                        onTapLeft = readerViewModel::previousPage,
                        onTapRight = readerViewModel::nextPage,
                        onTapCenter = readerViewModel::toggleControls,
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
                        IconButton(onClick = {
                            readerViewModel.onCloseReader(onBackClick)
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = Color.White
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { readerViewModel.setDualPageMode(!uiState.isDualPageMode) }) {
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
                            IconButton(onClick = readerViewModel::toggleRtl) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = stringResource(R.string.action_toggle_manga_mode),
                                    tint = if (uiState.isRightToLeft) MaterialTheme.colorScheme.primary else Color.White
                                )
                            }
                        }
                    },
                    windowInsets = WindowInsets(0.dp),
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                R.string.label_page_indicator,
                                uiState.displayPage,
                                uiState.maxPage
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

                    if (uiState.maxPage > 1) {
                        Slider(
                            value = uiState.currentPageIndex.toFloat().coerceIn(0f, (uiState.maxPage - 1).toFloat()),
                            onValueChange = { readerViewModel.seekToPage(it.toInt()) },
                            valueRange = 0f..(uiState.maxPage - 1).toFloat(),
                            steps = if (uiState.maxPage <= 150) (uiState.maxPage - 2).coerceAtLeast(0) else 0,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
