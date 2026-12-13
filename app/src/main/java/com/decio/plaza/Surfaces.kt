package com.decio.plaza

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

fun Modifier.tonedSurface(shape: Shape, tint: Color): Modifier = clip(shape).background(tint)

fun Modifier.tonedBackground(shape: Shape, tint: Color): Modifier = background(tint, shape)

fun Modifier.pageFill(base: Color): Modifier = background(base)
