package com.owenlejeune.inkfin.ui.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme

private const val PEEK_FRACTION = 4

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val navMotionScheme = MotionScheme.expressive()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun forwardSlideTransform(): ContentTransform =
    slideInHorizontally(navMotionScheme.defaultSpatialSpec()) { it } +
        fadeIn(navMotionScheme.defaultEffectsSpec()) togetherWith
        slideOutHorizontally(navMotionScheme.defaultSpatialSpec()) { -it / PEEK_FRACTION } +
        fadeOut(navMotionScheme.defaultEffectsSpec())

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun popSlideTransform(): ContentTransform =
    slideInHorizontally(navMotionScheme.defaultSpatialSpec()) { -it / PEEK_FRACTION } +
        fadeIn(navMotionScheme.defaultEffectsSpec()) togetherWith
        slideOutHorizontally(navMotionScheme.defaultSpatialSpec()) { it } +
        fadeOut(navMotionScheme.defaultEffectsSpec())

fun predictivePopSlideTransform(): ContentTransform = popSlideTransform()
