package com.example.ui.quickbubble

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.domain.motion.SpringTokens
import com.example.domain.quickbubble.QuickBubbleGeometryEngine
import com.example.ui.motion.SpringTransitions
import com.example.ui.motion.alphaSpec
import com.example.ui.motion.floatSpec
import com.example.ui.motion.toComposeSpring

/**
 * Messenger-style bottom-center circular X dismiss target rendered inside a non-touchable
 * `WindowManager` overlay layer while dragging the collapsed Quick Bubble.
 */
@Composable
fun QuickBubbleDismissTarget(
    visible: Boolean,
    isTargeted: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val targetDiameter = QuickBubbleGeometryEngine.DISMISS_TARGET_DIAMETER_DP.dp
    val enterScaleSpec = if (reducedMotion) SpringTokens.ReducedMotion.floatSpec() else SpringTokens.Snappy.floatSpec()
    val exitScaleSpec = if (reducedMotion) SpringTokens.ReducedMotion.floatSpec() else SpringTokens.Snappy.floatSpec()

    val targetScaleState = animateFloatAsState(
        targetValue = if (isTargeted) 1.18f else 1f,
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.floatSpec() else SpringTokens.Bouncy.floatSpec(),
        label = "qb_dismiss_target_scale",
    )
    val haloScaleState = animateFloatAsState(
        targetValue = if (isTargeted) 1f else 0.72f,
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.floatSpec() else SpringTokens.Snappy.floatSpec(),
        label = "qb_dismiss_halo_scale",
    )
    val haloAlphaState = animateFloatAsState(
        targetValue = if (isTargeted) 0.24f else 0f,
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.alphaSpec() else SpringTokens.AlphaGlide.alphaSpec(),
        label = "qb_dismiss_halo_alpha",
    )
    val containerColor by animateColorAsState(
        targetValue = if (isTargeted) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f)
        },
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.toComposeSpring() else SpringTokens.Snappy.toComposeSpring(),
        label = "qb_dismiss_container_color",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isTargeted) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.toComposeSpring() else SpringTokens.Snappy.toComposeSpring(),
        label = "qb_dismiss_border_color",
    )
    val iconTint by animateColorAsState(
        targetValue = if (isTargeted) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.toComposeSpring() else SpringTokens.Snappy.toComposeSpring(),
        label = "qb_dismiss_icon_tint",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxSize(),
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = SpringTransitions.springFadeIn(reducedMotion = reducedMotion) +
                scaleIn(initialScale = 0.56f, animationSpec = enterScaleSpec),
            exit = SpringTransitions.springFadeOut(reducedMotion = reducedMotion) +
                scaleOut(targetScale = 0.64f, animationSpec = exitScaleSpec),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .testTag("qb_dismiss_target")
                    .semantics {
                        contentDescription = "Dismiss Quick Bubble"
                    },
            ) {
                val errorHaloColor = MaterialTheme.colorScheme.error
                Box(
                    modifier = Modifier
                        .size(targetDiameter + 22.dp)
                        .graphicsLayer {
                            val hScale = haloScaleState.value
                            scaleX = hScale
                            scaleY = hScale
                            alpha = haloAlphaState.value
                        }
                        .clip(CircleShape)
                        .background(errorHaloColor),
                )

                Surface(
                    shape = CircleShape,
                    color = containerColor,
                    tonalElevation = if (isTargeted) 10.dp else 6.dp,
                    shadowElevation = if (isTargeted) 12.dp else 8.dp,
                    border = BorderStroke(
                        width = if (isTargeted) 2.dp else 1.5.dp,
                        color = borderColor,
                    ),
                    modifier = Modifier
                        .size(targetDiameter)
                        .graphicsLayer {
                            val tScale = targetScaleState.value
                            scaleX = tScale
                            scaleY = tScale
                        },
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Drag here to temporarily dismiss Quick Bubble",
                            tint = iconTint,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
        }
    }
}
