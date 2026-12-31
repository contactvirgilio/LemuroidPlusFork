/*
 * GameMetadataProvider.kt
 *
 * Copyright (C) 2017 Retrograde Project
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.swordfish.lemuroid.lib.library.metadata

import com.swordfish.lemuroid.lib.storage.StorageFile

interface GameMetadataProvider {
    /**
     * What a file is from its name and folder alone, when that settles it: such a file isn't read at
     * all. [storageFile] has no checksum or serial yet.
     */
    fun retrieveByFolder(storageFile: StorageFile): GameMetadata? = null

    suspend fun retrieveMetadata(storageFile: StorageFile): GameMetadata?

    fun scanStarted() {}

    /** Only after a complete scan. [unread] are the addresses of the files it skipped as known to be no game. */
    fun scanFinished(unread: Set<String>) {}
}
