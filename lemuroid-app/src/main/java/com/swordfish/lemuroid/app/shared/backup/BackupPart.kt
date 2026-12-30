package com.swordfish.lemuroid.app.shared.backup

import androidx.annotation.StringRes
import com.swordfish.lemuroid.R

/** What a backup is made of; each can be left out when exporting and importing (owner, 2026-12-30). */
enum class BackupPart(
    @StringRes val title: Int,
    @StringRes val description: Int,
    val onAtFirst: Boolean = true,
) {
    SAVES(R.string.backup_part_saves, R.string.backup_part_saves_description),
    LIBRARY(R.string.backup_part_library, R.string.backup_part_library_description),
    PLAY_TIME(R.string.backup_part_play_time, R.string.backup_part_play_time_description),
    SETTINGS(R.string.backup_part_settings, R.string.backup_part_settings_description),
    SCREENSHOTS(R.string.backup_part_screenshots, R.string.backup_part_screenshots_description, onAtFirst = false),
}

/** How much there is of a part: [bytes] for files, [millis] for play time; 0 when it isn't worth telling. */
data class BackupAmount(val bytes: Long = 0L, val millis: Long = 0L) {
    operator fun plus(other: BackupAmount) = BackupAmount(bytes + other.bytes, millis + other.millis)
}
