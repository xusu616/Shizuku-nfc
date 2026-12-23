package org.shizuku.nfc.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.offset

/** A signed layout inset: spring overshoot can extend the content past the start edge. */
internal fun Modifier.animatedStartInset(start: Dp): Modifier = layout { measurable, constraints ->
    val inset = start.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = -inset))
    layout(constraints.constrainWidth(placeable.width + inset), placeable.height) {
        placeable.placeRelative(inset, 0)
    }
}
