package org.shizuku.nfc.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

@Composable
internal fun PayloadSourceSelector(
    modes: List<Pair<PayloadMode, String>>,
    selectedMode: PayloadMode,
    onModeChange: (PayloadMode) -> Unit
) {
    val motion = LocalSpringSettings.current
    val rowBounds = remember { mutableStateMapOf<PayloadMode, Rect>() }
    val accent = MaterialTheme.colorScheme.primary
    // Black/white inversion guarantees readable contrast even with wallpaper accents.
    val onAccent = contrastingText(accent)
    val shape = RoundedCornerShape(16.dp)

    // The spring can carry the highlight over the following input area.
    Box(Modifier.fillMaxWidth().zIndex(1f)) {
        Column(
            Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            modes.forEach { (mode, title) ->
                SourceRow(
                    title = title,
                    selected = selectedMode == mode,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .onGloballyPositioned { coordinates ->
                            val top = coordinates.positionInParent().y
                            rowBounds[mode] = Rect(0f, top, coordinates.size.width.toFloat(), top + coordinates.size.height)
                        }
                        .clip(shape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .selectable(
                            selected = selectedMode == mode,
                            role = Role.RadioButton,
                            onClick = { if (selectedMode != mode) onModeChange(mode) }
                        )
                )
            }
        }

        rowBounds[selectedMode]?.let { bounds ->
            val top by animateFloatAsState(bounds.top, motion.spec(), label = "payloadHighlightTop")
            val bottom by animateFloatAsState(bounds.bottom, motion.spec(), label = "payloadHighlightBottom")
            // A single moving mask paints both the background and its inverted content.
            // Text changes color exactly where the box passes, including during rapid taps.
            Column(
                modifier = Modifier
                    .matchParentSize()
                    .clearAndSetSemantics { }
                    .drawWithContent {
                        val path = Path().apply {
                            addRoundRect(RoundRect(Rect(0f, top, size.width, bottom), CornerRadius(16.dp.toPx())))
                        }
                        // Paint the entire moving box, including overshoot outside this layout.
                        drawPath(path, accent)
                        clipPath(path) {
                            this@drawWithContent.drawContent()
                        }
                    },
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                modes.forEach { (mode, title) ->
                    SourceRow(title, selectedMode == mode, onAccent)
                }
            }
        }
    }
}

@Composable
private fun SourceRow(
    title: String,
    selected: Boolean,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 72.dp).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = contentColor,
                unselectedColor = contentColor
            )
        )
        Spacer(Modifier.width(16.dp))
        Text(title, color = contentColor, style = MaterialTheme.typography.bodyLarge)
    }
}
