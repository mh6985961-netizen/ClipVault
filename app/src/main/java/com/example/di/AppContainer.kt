package com.example.di

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import java.io.File
import com.example.data.backup.VaultBackupManager
import com.example.data.branding.AndroidLauncherIconController
import com.example.data.clipboard.ClipboardCaptureEngine
import com.example.data.local.ClipVaultDatabase
import com.example.data.preferences.PowerToolsRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.preferences.clipVaultDataStore
import com.example.data.quickbubble.QuickBubbleCoordinator
import com.example.data.quickbubble.QuickBubblePreferencesRepository
import com.example.data.repository.ClipRepository
import com.example.domain.clipboard.ContentClassifier
import com.example.domain.clipboard.SensitiveContentDetector
import com.example.domain.tools.AutoRoutingEngine
import com.example.domain.tools.ClipMergeAndActionsEngine
import com.example.domain.tools.DevCodecAndCryptoEngine
import com.example.domain.tools.QrCodeGenerator
import com.example.domain.tools.RevisionAndTagEngine
import com.example.domain.tools.SnippetTemplateEngine
import com.example.domain.tools.TextTransformEngine

interface AppContainer {
    val database: ClipVaultDatabase
    val clipRepository: ClipRepository
    val preferencesRepository: UserPreferencesRepository
    val quickBubblePreferencesRepository: QuickBubblePreferencesRepository
    val quickBubbleCoordinator: QuickBubbleCoordinator
    val powerToolsRepository: PowerToolsRepository
    val backupManager: VaultBackupManager
    val launcherIconController: AndroidLauncherIconController
    val contentClassifier: ContentClassifier
    val sensitiveDetector: SensitiveContentDetector
    val clipboardEngine: ClipboardCaptureEngine
    val textTransformEngine: TextTransformEngine
    val devCodecEngine: DevCodecAndCryptoEngine
    val snippetTemplateEngine: SnippetTemplateEngine
    val autoRoutingEngine: AutoRoutingEngine
    val revisionAndTagEngine: RevisionAndTagEngine
    val clipMergeAndActionsEngine: ClipMergeAndActionsEngine
    val qrCodeGenerator: QrCodeGenerator
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    override val database: ClipVaultDatabase by lazy {
        ClipVaultDatabase.getInstance(appContext)
    }

    override val backupManager: VaultBackupManager by lazy {
        VaultBackupManager()
    }

    override val launcherIconController: AndroidLauncherIconController by lazy {
        AndroidLauncherIconController(appContext)
    }

    override val clipRepository: ClipRepository by lazy {
        ClipRepository(
            clipDao = database.clipDao(),
            collectionDao = database.collectionDao(),
            backupManager = backupManager,
            deleteLocalImageUri = { rawUri ->
                runCatching {
                    val parsed = Uri.parse(rawUri)
                    if (parsed.scheme == "file") {
                        val path = parsed.path
                        if (!path.isNullOrBlank()) {
                            val imagesDir = File(appContext.filesDir, "clip_images").canonicalFile
                            val targetFile = File(path).canonicalFile
                            if (targetFile.path.startsWith(imagesDir.path + File.separator) && targetFile.exists()) {
                                targetFile.delete()
                            }
                        }
                    }
                }
            },
            runInTransaction = { block -> database.withTransaction { block() } },
        )
    }

    override val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(
            dataStore = appContext.clipVaultDataStore,
            startupSnapshotPrefs = appContext.getSharedPreferences(
                UserPreferencesRepository.STARTUP_SNAPSHOT_PREFS_NAME,
                Context.MODE_PRIVATE,
            ),
        )
    }

    override val quickBubblePreferencesRepository: QuickBubblePreferencesRepository by lazy {
        QuickBubblePreferencesRepository(
            dataStore = appContext.clipVaultDataStore,
            startupSnapshotPrefs = appContext.getSharedPreferences(
                QuickBubblePreferencesRepository.STARTUP_SNAPSHOT_PREFS_NAME,
                Context.MODE_PRIVATE,
            ),
        )
    }

    override val quickBubbleCoordinator: QuickBubbleCoordinator by lazy {
        QuickBubbleCoordinator()
    }

    override val powerToolsRepository: PowerToolsRepository by lazy {
        PowerToolsRepository(appContext.clipVaultDataStore)
    }

    override val contentClassifier: ContentClassifier by lazy {
        ContentClassifier()
    }

    override val sensitiveDetector: SensitiveContentDetector by lazy {
        SensitiveContentDetector()
    }

    override val autoRoutingEngine: AutoRoutingEngine by lazy {
        AutoRoutingEngine()
    }

    override val revisionAndTagEngine: RevisionAndTagEngine by lazy {
        RevisionAndTagEngine()
    }

    override val clipMergeAndActionsEngine: ClipMergeAndActionsEngine by lazy {
        ClipMergeAndActionsEngine()
    }

    override val clipboardEngine: ClipboardCaptureEngine by lazy {
        ClipboardCaptureEngine(
            context = appContext,
            repository = clipRepository,
            classifier = contentClassifier,
            sensitiveDetector = sensitiveDetector,
            autoRoutingEngine = autoRoutingEngine,
        )
    }

    override val textTransformEngine: TextTransformEngine by lazy {
        TextTransformEngine()
    }

    override val devCodecEngine: DevCodecAndCryptoEngine by lazy {
        DevCodecAndCryptoEngine()
    }

    override val snippetTemplateEngine: SnippetTemplateEngine by lazy {
        SnippetTemplateEngine()
    }

    override val qrCodeGenerator: QrCodeGenerator by lazy {
        QrCodeGenerator()
    }
}
