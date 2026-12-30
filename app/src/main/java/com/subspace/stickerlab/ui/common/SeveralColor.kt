package com.subspace.stickerlab.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** Several things are being selected (elements, bones, areas, projects): a teal no other bar has. */
private val SEVERAL = Color(0xFF009688)

/** The ground of a header bar: [normal], or, while [several] things are being selected, one that shows it at a glance. */
@Composable
fun headerColor(several: Boolean, normal: Color = MaterialTheme.colorScheme.surface): Color {
    val color by animateColorAsState(if (several) lerp(MaterialTheme.colorScheme.surface, SEVERAL, 0.5f) else normal, label = "header")
    return color
}
