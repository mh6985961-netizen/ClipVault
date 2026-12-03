package com.example.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.ui.design.ScallopedMedallionShape
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.expressivePressScale
import com.example.ui.theme.performExpressiveTick
import kotlinx.coroutines.delay

private const val DEVELOPER_NAME = "Mahim Hasan"
private const val DEVELOPER_ROLE = "Developer of ClipVault"
private const val DEVELOPER_WEBSITE_DISPLAY = "mahim.qzz.io"
private const val DEVELOPER_WEBSITE_URL = "https://mahim.qzz.io"
private const val DEVELOPER_EMAIL = "mh6985961@gmail.com"

/**
 * Material 3 Expressive Developer Information tile displayed as the first card on Settings.
 * Features the concentric drafting watermark, 8-lobed scalloped terminal emblem with orbital arc,
 * live status feedback pill, and asymmetric Website / Contact / Share action cluster.
 */
@Composable
fun DeveloperInformationCard(
    onCopyWebsiteLink: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val tertiary = MaterialTheme.colorScheme.tertiary
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer
    val onTertiaryContainer = MaterialTheme.colorScheme.onTertiaryContainer
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val onSecondaryContainer = MaterialTheme.colorScheme.onSecondaryContainer
    val orbitalTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val orbitalAccentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)

    val emblemShape = remember {
        ScallopedMedallionShape(lobes = 8, amplitudeFraction = 0.09f)
    }

    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(feedbackMessage) {
        if (feedbackMessage != null) {
            delay(1800L)
            feedbackMessage = null
        }
    }

    val openDeveloperWebsite: (String) -> Unit = { feedback ->
        haptics.performExpressiveTick()
        feedbackMessage = feedback
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(DEVELOPER_WEBSITE_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    val openDeveloperEmail: () -> Unit = {
        haptics.performExpressiveTick()
        feedbackMessage = "Contacting $DEVELOPER_NAME"
        val mailtoUri = Uri.parse("mailto:$DEVELOPER_EMAIL")
        val sendToLaunched = runCatching {
            val emailIntent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(DEVELOPER_EMAIL))
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(emailIntent)
            true
        }.getOrDefault(false)

        if (!sendToLaunched) {
            runCatching {
                val fallbackIntent = Intent(Intent.ACTION_VIEW, mailtoUri).apply {
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(DEVELOPER_EMAIL))
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "Developer Information: $DEVELOPER_NAME, $DEVELOPER_ROLE"
            }
            .testTag("settings_developer_info_card"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val watermarkSize = 208.dp.toPx()
                    val rightOverflow = 40.dp.toPx()
                    val topOverflow = 40.dp.toPx()
                    val originX = size.width - watermarkSize + rightOverflow
                    val originY = -topOverflow
                    val scale = watermarkSize / 200f
                    val stroke = Stroke(width = 1.5.dp.toPx())
                    val watermarkColor = primary.copy(alpha = 0.08f)

                    val outerTopLeft = Offset(originX + 24f * scale, originY + 24f * scale)
                    val outerSize = Size(152f * scale, 152f * scale)
                    val outerCorner = CornerRadius(48f * scale, 48f * scale)

                    val innerTopLeft = Offset(originX + 50f * scale, originY + 50f * scale)
                    val innerSize = Size(100f * scale, 100f * scale)
                    val innerCorner = CornerRadius(32f * scale, 32f * scale)

                    val circleCenter = Offset(originX + 100f * scale, originY + 100f * scale)
                    val circleRadius = 24f * scale

                    onDrawBehind {
                        drawRoundRect(
                            color = watermarkColor,
                            topLeft = outerTopLeft,
                            size = outerSize,
                            cornerRadius = outerCorner,
                            style = stroke,
                        )
                        drawRoundRect(
                            color = watermarkColor,
                            topLeft = innerTopLeft,
                            size = innerSize,
                            cornerRadius = innerCorner,
                            style = stroke,
                        )
                        drawCircle(
                            color = watermarkColor,
                            radius = circleRadius,
                            center = circleCenter,
                            style = stroke,
                        )
                    }
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Top Row: 8-Lobed Scalloped Emblem + Identity Text Stack
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // 72dp Orbital Ring + 52dp Scalloped Emblem + Terminal Icon
                    Box(
                        modifier = Modifier.size(72.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithCache {
                                    val strokeWidthPx = 4.dp.toPx()
                                    val inset = strokeWidthPx / 2f + 1.dp.toPx()
                                    val arcTopLeft = Offset(inset, inset)
                                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                                    val ringStroke = Stroke(width = strokeWidthPx)
                                    val accentStroke = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                                    onDrawBehind {
                                        drawArc(
                                            color = orbitalTrackColor,
                                            startAngle = 0f,
                                            sweepAngle = 360f,
                                            useCenter = false,
                                            topLeft = arcTopLeft,
                                            size = arcSize,
                                            style = ringStroke,
                                        )
                                        drawArc(
                                            color = orbitalAccentColor,
                                            startAngle = -132f,
                                            sweepAngle = 84f,
                                            useCenter = false,
                                            topLeft = arcTopLeft,
                                            size = arcSize,
                                            style = accentStroke,
                                        )
                                    }
                                },
                        )

                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(emblemShape)
                                .background(primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Terminal,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    // Identity Stack
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Developer",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.01.em,
                                ),
                                color = primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Surface(
                                shape = ExpressiveShapes.Pill,
                                color = primaryContainer,
                                modifier = Modifier.padding(start = 8.dp),
                            ) {
                                AnimatedContent(
                                    targetState = feedbackMessage,
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "dev_status_pill_transition",
                                ) { message ->
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        if (message == null) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(primary),
                                            )
                                            Text(
                                                text = "ClipVault",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = onPrimaryContainer,
                                                maxLines = 1,
                                            )
                                        } else {
                                            Text(
                                                text = message,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = onPrimaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            text = DEVELOPER_NAME,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.02).em,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Text(
                            text = DEVELOPER_ROLE,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Bottom Row: Asymmetric M3 Expressive Action Cluster (Website + Contact + Share)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 1. Primary Tonal Pill: Website
                    Surface(
                        onClick = { openDeveloperWebsite("Opening $DEVELOPER_WEBSITE_DISPLAY") },
                        shape = CircleShape,
                        color = primaryContainer,
                        contentColor = onPrimaryContainer,
                        modifier = Modifier
                            .weight(1.22f)
                            .fillMaxHeight()
                            .expressivePressScale(pressedScale = 0.96f)
                            .semantics {
                                role = Role.Button
                                contentDescription = "Open developer website $DEVELOPER_WEBSITE_DISPLAY"
                            }
                            .testTag("dev_info_website_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = "Website",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = DEVELOPER_WEBSITE_DISPLAY,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = onPrimaryContainer.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // 2. Secondary Expressive Tonal Pill: Contact
                    Surface(
                        onClick = openDeveloperEmail,
                        shape = CircleShape,
                        color = tertiaryContainer,
                        contentColor = onTertiaryContainer,
                        modifier = Modifier
                            .weight(1.08f)
                            .fillMaxHeight()
                            .expressivePressScale(pressedScale = 0.96f)
                            .semantics {
                                role = Role.Button
                                contentDescription = "Contact $DEVELOPER_NAME"
                            }
                            .testTag("dev_info_contact_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mail,
                                contentDescription = null,
                                tint = tertiary,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = "Contact",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = onTertiaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Email",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = onTertiaryContainer.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // 3. Compact Share Pill Button
                    Surface(
                        onClick = {
                            haptics.performExpressiveTick()
                            feedbackMessage = "Link copied!"
                            onCopyWebsiteLink()
                            runCatching {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "$DEVELOPER_NAME — $DEVELOPER_ROLE")
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "$DEVELOPER_NAME — $DEVELOPER_ROLE\n$DEVELOPER_WEBSITE_URL",
                                    )
                                }
                                context.startActivity(
                                    Intent.createChooser(shareIntent, "Share developer profile").apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    },
                                )
                            }
                        },
                        shape = CircleShape,
                        color = secondaryContainer,
                        contentColor = onSecondaryContainer,
                        modifier = Modifier
                            .width(48.dp)
                            .fillMaxHeight()
                            .expressivePressScale(pressedScale = 0.94f)
                            .semantics {
                                role = Role.Button
                                contentDescription = "Share developer profile"
                            }
                            .testTag("dev_info_share_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share developer profile",
                                tint = onSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
