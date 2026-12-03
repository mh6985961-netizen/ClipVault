package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.domain.model.ClipType
import com.example.domain.model.CollectionIcons
import com.example.ui.theme.ClipVaultThemeTokens
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ClipTypeVisual(
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color,
)

@Composable
fun clipTypeVisual(type: ClipType): ClipTypeVisual {
    val extended = ClipVaultThemeTokens.extendedColors
    return when (type) {
        ClipType.TEXT -> ClipTypeVisual(
            icon = Icons.AutoMirrored.Rounded.Notes,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        ClipType.LINK -> ClipTypeVisual(
            icon = Icons.Rounded.Link,
            containerColor = extended.linkContainer,
            contentColor = extended.onLinkContainer,
        )
        ClipType.EMAIL -> ClipTypeVisual(
            icon = Icons.Rounded.Email,
            containerColor = extended.emailContainer,
            contentColor = extended.onEmailContainer,
        )
        ClipType.PHONE -> ClipTypeVisual(
            icon = Icons.Rounded.Phone,
            containerColor = extended.phoneContainer,
            contentColor = extended.onPhoneContainer,
        )
        ClipType.CODE -> ClipTypeVisual(
            icon = Icons.Rounded.Code,
            containerColor = extended.codeContainer,
            contentColor = extended.onCodeContainer,
        )
        ClipType.IMAGE -> ClipTypeVisual(
            icon = Icons.Rounded.Image,
            containerColor = extended.imageContainer,
            contentColor = extended.onImageContainer,
        )
        ClipType.FILE -> ClipTypeVisual(
            icon = Icons.AutoMirrored.Rounded.InsertDriveFile,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        )
    }
}

fun collectionIconForKey(key: String): ImageVector = when (key) {
    CollectionIcons.LINK -> Icons.Rounded.Link
    CollectionIcons.CODE -> Icons.Rounded.Code
    CollectionIcons.WORK -> Icons.Rounded.Work
    CollectionIcons.BOOKMARK -> Icons.Rounded.Bookmark
    CollectionIcons.RECEIPT -> Icons.AutoMirrored.Rounded.ReceiptLong
    CollectionIcons.IMAGE -> Icons.Rounded.Image
    CollectionIcons.STAR -> Icons.Rounded.Star
    CollectionIcons.LOCK -> Icons.Rounded.Lock
    CollectionIcons.TERMINAL -> Icons.Rounded.Terminal
    CollectionIcons.NOTES -> Icons.Rounded.Description
    CollectionIcons.SPARK -> Icons.Rounded.AutoAwesome
    else -> Icons.Rounded.Folder
}

private val relativeDateFormatter = ThreadLocal.withInitial {
    SimpleDateFormat("MMM d", Locale.getDefault())
}

private val exactDateFormatter = ThreadLocal.withInitial {
    SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault())
}

fun formatRelativeTimestamp(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val diff = (nowMillis - timestampMillis).coerceAtLeast(0L)
    val minute = 60_000L
    val hour = 60 * minute
    val day = 24 * hour

    return when {
        diff < minute -> "Just now"
        diff < hour -> "${diff / minute}m ago"
        diff < day -> "${diff / hour}h ago"
        diff < 2 * day -> "Yesterday"
        else -> relativeDateFormatter.get()!!.format(Date(timestampMillis))
    }
}

fun formatExactTimestamp(timestampMillis: Long): String =
    exactDateFormatter.get()!!.format(Date(timestampMillis))

fun formatByteSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
}

fun contextualGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Late night vault"
    }
}
