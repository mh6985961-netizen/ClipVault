package com.example.domain.model

enum class ClipType(val label: String) {
    TEXT("Text"),
    LINK("Link"),
    EMAIL("Email"),
    PHONE("Phone"),
    CODE("Code"),
    IMAGE("Image"),
    FILE("File");

    companion object {
        fun fromKey(key: String?): ClipType =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: TEXT
    }
}

enum class ClipSortOrder(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    ALPHABETICAL("A–Z"),
    MOST_USED("Most Used");

    companion object {
        fun fromKey(key: String?): ClipSortOrder =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: NEWEST
    }
}

enum class ClipDateFilter(val label: String, val durationMillis: Long?) {
    ALL_TIME("Any Time", null),
    TODAY("24 Hours", 24L * 60L * 60L * 1000L),
    LAST_7_DAYS("7 Days", 7L * 24L * 60L * 60L * 1000L),
    LAST_30_DAYS("30 Days", 30L * 24L * 60L * 60L * 1000L),
}

enum class QuickFilter(val label: String) {
    ALL("All"),
    RECENT("Recent"),
    PINNED("Pinned"),
    FAVORITES("Favorites"),
    TEXT("Text"),
    LINKS("Links"),
    CODE("Code"),
    IMAGES("Images"),
    FILES("Files"),
}

enum class DuplicatePolicy(val label: String, val description: String) {
    UPDATE_TIMESTAMP(
        label = "Refresh Existing",
        description = "Move duplicate clips to the top instead of creating copies",
    ),
    IGNORE(
        label = "Skip Duplicates",
        description = "Ignore identical content already stored in your vault",
    ),
    KEEP_BOTH(
        label = "Keep All Copies",
        description = "Save every clipboard capture even when identical",
    );

    companion object {
        fun fromKey(key: String?): DuplicatePolicy =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: UPDATE_TIMESTAMP
    }
}

enum class SensitivePolicy(val label: String, val description: String) {
    PROMPT_BEFORE_SAVE(
        label = "Ask Before Saving",
        description = "Hold detected passwords, OTPs, cards, or keys for your confirmation",
    ),
    BLOCK_SILENTLY(
        label = "Never Auto-Save",
        description = "Automatically skip potentially sensitive clipboard content",
    ),
    ALLOW_WITH_BADGE(
        label = "Save & Mask",
        description = "Save sensitive items with masked previews and a warning badge",
    );

    companion object {
        fun fromKey(key: String?): SensitivePolicy =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: PROMPT_BEFORE_SAVE
    }
}

enum class AutoDeletePolicy(val label: String, val maxAgeMillis: Long?) {
    NEVER("Never", null),
    AFTER_24_HOURS("After 24 Hours", 24L * 60L * 60L * 1000L),
    AFTER_7_DAYS("After 7 Days", 7L * 24L * 60L * 60L * 1000L),
    AFTER_30_DAYS("After 30 Days", 30L * 24L * 60L * 60L * 1000L),
    AFTER_90_DAYS("After 90 Days", 90L * 24L * 60L * 60L * 1000L);

    companion object {
        fun fromKey(key: String?): AutoDeletePolicy =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: NEVER
    }
}
