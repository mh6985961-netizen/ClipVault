package com.example.data.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import com.example.data.preferences.UserPreferences
import com.example.data.repository.ClipRepository
import com.example.data.repository.SaveClipResult
import com.example.domain.clipboard.ContentClassifier
import com.example.domain.clipboard.SensitiveContentDetector
import com.example.domain.model.ClipType
import com.example.domain.model.PendingSensitiveClip
import com.example.domain.model.SensitivePolicy
import com.example.domain.tools.AutoRoutingEngine
import com.example.domain.tools.AutoRoutingRule
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface ClipboardCaptureOutcome {
    data class Captured(
        val clipId: Long,
        val type: ClipType,
        val trimmedClipIds: List<Long> = emptyList(),
    ) : ClipboardCaptureOutcome
    data class UpdatedDuplicate(val clipId: Long) : ClipboardCaptureOutcome
    data object SkippedDuplicate : ClipboardCaptureOutcome
    data class PendingSensitive(val pending: PendingSensitiveClip) : ClipboardCaptureOutcome
    data class BlockedSensitive(val reason: String) : ClipboardCaptureOutcome
    data object EmptyOrUnsupported : ClipboardCaptureOutcome
    data object CaptureDisabled : ClipboardCaptureOutcome
}

data class ClipboardSnapshot(
    val text: String,
    val imageUri: Uri?,
    val fileUri: Uri?,
    val mimeType: String?,
    val isSystemMarkedSensitive: Boolean,
)

/**
 * Privacy-respecting, lifecycle-aware Android Clipboard Capture Engine.
 *
 * Platform constraints respected:
 * - Android 10+ restricts clipboard reads to the active foreground app with window focus.
 * - Never polls in the background or runs a persistent background service.
 * - Never logs clipboard payload content.
 * - Honors Android 13+ EXTRA_IS_SENSITIVE both on read and on write.
 */
class ClipboardCaptureEngine(
    private val context: Context,
    private val repository: ClipRepository,
    private val classifier: ContentClassifier,
    private val sensitiveDetector: SensitiveContentDetector,
    private val autoRoutingEngine: AutoRoutingEngine = AutoRoutingEngine(),
) {
    private val appContext = context.applicationContext
    private val clipboardManager: ClipboardManager? =
        appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    @Volatile
    private var lastSelfWrittenHash: String? = null

    private var primaryClipListener: ClipboardManager.OnPrimaryClipChangedListener? = null

    fun startForegroundMonitoring(onClipboardChanged: () -> Unit) {
        stopForegroundMonitoring()
        val listener = ClipboardManager.OnPrimaryClipChangedListener {
            onClipboardChanged()
        }
        primaryClipListener = listener
        runCatching {
            clipboardManager?.addPrimaryClipChangedListener(listener)
        }
    }

    fun stopForegroundMonitoring() {
        val listener = primaryClipListener ?: return
        primaryClipListener = null
        runCatching {
            clipboardManager?.removePrimaryClipChangedListener(listener)
        }
    }

    fun readCurrentClipboard(): ClipboardSnapshot? {
        val manager = clipboardManager ?: return null
        if (!manager.hasPrimaryClip()) return null
        val clipData = runCatching { manager.primaryClip }.getOrNull() ?: return null
        if (clipData.itemCount <= 0) return null

        val description = clipData.description
        val item = clipData.getItemAt(0)
        val mimeType = if (description != null && description.mimeTypeCount > 0) {
            description.getMimeType(0)
        } else {
            null
        }

        val isSystemSensitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            description?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true
        } else {
            description?.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true
        }

        val uri = item.uri
        val isImageByDesc = mimeType?.startsWith("image/", ignoreCase = true) == true
        val rawText = item.text?.toString()
            ?: if (uri == null) runCatching { item.coerceToText(appContext)?.toString() }.getOrNull() else null

        val textValue = rawText.orEmpty()
        if (textValue.isBlank() && uri == null) return null

        return ClipboardSnapshot(
            text = textValue,
            imageUri = if (isImageByDesc) uri else null,
            fileUri = if (!isImageByDesc && uri != null) uri else null,
            mimeType = mimeType,
            isSystemMarkedSensitive = isSystemSensitive,
        )
    }

    suspend fun captureFromClipboard(
        preferences: UserPreferences,
        isManual: Boolean,
        routingRules: List<AutoRoutingRule> = emptyList(),
    ): ClipboardCaptureOutcome {
        if (!isManual && !preferences.autoCaptureEnabled) {
            return ClipboardCaptureOutcome.CaptureDisabled
        }

        val rawSnapshot = readCurrentClipboard() ?: return ClipboardCaptureOutcome.EmptyOrUnsupported

        // Resolve ContentResolver MIME type on IO when a URI is present so Main never stalls
        val snapshot = withContext(Dispatchers.IO) {
            val rawUri = rawSnapshot.imageUri ?: rawSnapshot.fileUri
            if (rawUri == null) {
                rawSnapshot
            } else {
                val resolvedMime = runCatching { appContext.contentResolver.getType(rawUri) }
                    .getOrNull()
                    ?: rawSnapshot.mimeType
                val isImage = resolvedMime?.startsWith("image/", ignoreCase = true) == true
                rawSnapshot.copy(
                    imageUri = if (isImage) rawUri else null,
                    fileUri = if (!isImage) rawUri else null,
                    mimeType = resolvedMime,
                )
            }
        }

        val persistedImagePath = if (snapshot.imageUri != null) {
            persistImageToAppStorage(snapshot.imageUri)
        } else {
            null
        }

        // Perform hashing, classification, sensitive scan, and auto-routing on Default dispatcher
        val prepared = withContext(Dispatchers.Default) {
            if (!isManual && snapshot.text.isNotBlank() && snapshot.imageUri == null) {
                val incomingHash = ClipRepository.sha256(snapshot.text.trim())
                if (incomingHash == lastSelfWrittenHash) {
                    return@withContext null to ClipboardCaptureOutcome.SkippedDuplicate
                }
            }

            val effectiveContent = when {
                snapshot.text.isNotBlank() -> snapshot.text
                snapshot.fileUri != null -> snapshot.fileUri.toString()
                persistedImagePath != null -> "Copied Image"
                else -> ""
            }

            if (effectiveContent.isBlank() && persistedImagePath == null) {
                return@withContext null to ClipboardCaptureOutcome.EmptyOrUnsupported
            }

            val detectedType = classifier.classify(
                content = effectiveContent,
                mimeType = snapshot.mimeType,
                hasImageUri = persistedImagePath != null,
                hasFileUri = snapshot.fileUri != null,
            )

            val sensitive = sensitiveDetector.assess(
                content = effectiveContent,
                isSystemMarkedSensitive = snapshot.isSystemMarkedSensitive,
            )

            if (sensitive.isSensitive) {
                val reason = sensitive.reason ?: "Sensitive content"
                when (preferences.sensitivePolicy) {
                    SensitivePolicy.BLOCK_SILENTLY -> {
                        return@withContext null to ClipboardCaptureOutcome.BlockedSensitive(reason)
                    }
                    SensitivePolicy.PROMPT_BEFORE_SAVE -> {
                        return@withContext null to ClipboardCaptureOutcome.PendingSensitive(
                            PendingSensitiveClip(
                                content = effectiveContent,
                                detectedType = detectedType,
                                reason = reason,
                                mimeType = snapshot.mimeType,
                            ),
                        )
                    }
                    SensitivePolicy.ALLOW_WITH_BADGE -> Unit
                }
            }

            val routeMatch = autoRoutingEngine.evaluate(
                content = effectiveContent,
                detectedType = detectedType,
                rules = routingRules,
            )
            val resolvedCollectionId = routeMatch?.targetCollectionId ?: preferences.defaultCollectionId
            val autoTitle = classifier.suggestAutoTitle(effectiveContent, detectedType)

            PreparedClipboardSave(
                effectiveContent = effectiveContent,
                detectedType = detectedType,
                autoTitle = autoTitle,
                resolvedCollectionId = resolvedCollectionId,
                autoPin = routeMatch?.autoPin == true,
                autoFavorite = routeMatch?.autoFavorite == true,
                isSensitive = sensitive.isSensitive,
                sensitiveReason = sensitive.reason,
            ) to null
        }

        val earlyOutcome = prepared.second
        if (earlyOutcome != null) {
            deletePersistedImageQuietly(persistedImagePath)
            return earlyOutcome
        }
        val saveSpec = prepared.first ?: run {
            deletePersistedImageQuietly(persistedImagePath)
            return ClipboardCaptureOutcome.EmptyOrUnsupported
        }

        val saveResult = repository.saveClip(
            content = saveSpec.effectiveContent,
            type = saveSpec.detectedType,
            title = saveSpec.autoTitle,
            collectionId = saveSpec.resolvedCollectionId,
            isPinned = saveSpec.autoPin,
            isFavorite = saveSpec.autoFavorite,
            isSensitive = saveSpec.isSensitive,
            sensitiveReason = saveSpec.sensitiveReason,
            imageUri = persistedImagePath,
            mimeType = snapshot.mimeType,
            duplicatePolicy = preferences.duplicatePolicy,
            maxHistoryItems = preferences.maxHistoryItems,
        )

        if (saveResult !is SaveClipResult.Inserted) {
            deletePersistedImageQuietly(persistedImagePath)
        }

        return when (saveResult) {
            is SaveClipResult.Inserted -> ClipboardCaptureOutcome.Captured(
                clipId = saveResult.clipId,
                type = saveSpec.detectedType,
                trimmedClipIds = saveResult.trimmedClipIds,
            )
            is SaveClipResult.UpdatedDuplicate -> ClipboardCaptureOutcome.UpdatedDuplicate(saveResult.clipId)
            SaveClipResult.SkippedDuplicate -> ClipboardCaptureOutcome.SkippedDuplicate
            SaveClipResult.IgnoredEmpty -> ClipboardCaptureOutcome.EmptyOrUnsupported
        }
    }

    private suspend fun deletePersistedImageQuietly(rawUri: String?) {
        if (rawUri.isNullOrBlank()) return
        withContext(Dispatchers.IO) {
            runCatching {
                val parsed = Uri.parse(rawUri)
                if (parsed.scheme == "file") {
                    val path = parsed.path ?: return@runCatching
                    val imagesDir = File(appContext.filesDir, "clip_images").canonicalFile
                    val targetFile = File(path).canonicalFile
                    if (targetFile.path.startsWith(imagesDir.path + File.separator) && targetFile.exists()) {
                        targetFile.delete()
                    }
                }
            }
        }
    }

    private data class PreparedClipboardSave(
        val effectiveContent: String,
        val detectedType: ClipType,
        val autoTitle: String,
        val resolvedCollectionId: Long?,
        val autoPin: Boolean,
        val autoFavorite: Boolean,
        val isSensitive: Boolean,
        val sensitiveReason: String?,
    )

    /**
     * Copies a clip's text back to the system clipboard, marking sensitive payloads on Android 13+
     * and recording the hash to prevent self-capture loops.
     */
    fun copyTextToSystemClipboard(
        label: String,
        text: String,
        isSensitive: Boolean = false,
    ): Boolean {
        val manager = clipboardManager ?: return false
        lastSelfWrittenHash = ClipRepository.sha256(text.trim())

        val clip = ClipData.newPlainText(label.ifBlank { "ClipVault" }, text)
        if (isSensitive) {
            val extras = PersistableBundle().apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                } else {
                    putBoolean("android.content.extra.IS_SENSITIVE", true)
                }
            }
            clip.description.extras = extras
        }

        return runCatching {
            manager.setPrimaryClip(clip)
            true
        }.getOrDefault(false)
    }

    /**
     * Copies a user-selected image URI (e.g., from Android Photo Picker) into app-private storage
     * so previews remain readable offline without requiring storage permissions.
     */
    suspend fun persistImageToAppStorage(sourceUri: Uri): String? = withContext(Dispatchers.IO) {
        var targetFile: File? = null
        try {
            val imagesDir = File(appContext.filesDir, "clip_images").apply { mkdirs() }
            val createdFile = File(imagesDir, "clip_${UUID.randomUUID()}.img")
            targetFile = createdFile
            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(createdFile).use { output ->
                    val buffer = ByteArray(8192)
                    var totalCopied = 0L
                    val maxImageBytes = 15L * 1024L * 1024L // 15 MB cap
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalCopied += read
                        if (totalCopied > maxImageBytes) {
                            createdFile.delete()
                            return@withContext null
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: run {
                createdFile.delete()
                return@withContext null
            }
            Uri.fromFile(createdFile).toString()
        } catch (ce: CancellationException) {
            targetFile?.delete()
            throw ce
        } catch (_: Exception) {
            targetFile?.delete()
            null
        }
    }
}
