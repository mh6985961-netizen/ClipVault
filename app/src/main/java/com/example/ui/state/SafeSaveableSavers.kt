package com.example.ui.state

import androidx.compose.runtime.saveable.Saver

/**
 * Maximum character length persisted in Android's SavedStateHandle / Activity Bundle.
 * Prevents TransactionTooLargeException when pasting very large JSON, log, or code clips.
 */
const val MAX_BUNDLE_SAVED_TEXT_CHARS = 16_384

/**
 * Bundle-safe [Saver] for `List<String>` used with `rememberSaveable(stateSaver = ...) { mutableStateOf(...) }`.
 * Converts arbitrary Kotlin read-only lists (such as `emptyList()`, `subList`, or `filter` results
 * that are not always Parcelable/Serializable across Android OS versions) to `ArrayList<String>`.
 */
val StringListSaver: Saver<List<String>, ArrayList<String>> = Saver(
    save = { list -> ArrayList(list) },
    restore = { restored -> restored.toList() },
)

/**
 * Bundle-safe [Saver] for large editable text buffers used with `rememberSaveable(stateSaver = ...) { mutableStateOf(...) }`.
 * Keeps full text in memory during active sessions while bounding saved instance state size.
 */
fun boundedStringSaver(
    maxChars: Int = MAX_BUNDLE_SAVED_TEXT_CHARS,
): Saver<String, String> = Saver(
    save = { value ->
        if (value.length <= maxChars) value else value.take(maxChars)
    },
    restore = { restored -> restored },
)
