package org.shizuku.nfc.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch

/**
 * 紧凑型弹窗基类（完全仿照 shizuku-ftp/CompactSettingsDialog），
 * 保证在小屏幕或大字体模式下，正文可垂直滑动，底部按钮始终可点击
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CompactSettingsDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    animateStatusCard: Boolean = false,
) {
    val motion = LocalSpringSettings.current
    val rotateCard = animateStatusCard && motion.cardRotationActive
    val rotation = remember { Animatable(if (rotateCard) -4f else 0f) }
    val scale = remember { Animatable(if (animateStatusCard) 0.96f else 1f) }
    val opacity = remember { Animatable(if (animateStatusCard) 0f else 1f) }
    LaunchedEffect(animateStatusCard, motion.cardSpringActive, rotateCard) {
        if (animateStatusCard) {
            launch { rotation.animateTo(0f, motion.cardSpec()) }
            launch { scale.animateTo(1f, motion.cardSpec()) }
            opacity.animateTo(1f, motion.linearSpec())
        }
    }
    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            modifier = Modifier.graphicsLayer {
                rotationZ = rotation.value
                alpha = opacity.value
                scaleX = scale.value
                scaleY = scale.value
            },
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp)
            ) {
                ProvideTextStyle(MaterialTheme.typography.headlineSmall, title)
                Spacer(Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium, text)
                }
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}
