/*
 * GameDao.kt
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

package com.swordfish.lemuroid.lib.library.db.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun selectById(id: Int): Game?

    @Query("SELECT id FROM games WHERE id IN (:ids)")
    fun selectExistingIds(ids: List<Int>): List<Int>

    @Query("SELECT * FROM games WHERE fileUri = :fileUri")
    fun selectByFileUri(fileUri: String): Game?

    @Query("SELECT * FROM games WHERE isFavorite = 1 ORDER BY COALESCE(customName, title) ASC")
    fun selectFavorites(): PagingSource<Int, Game>

    @Query(
        """
        SELECT * FROM games WHERE lastPlayedAt IS NOT NULL AND isFavorite = 0 ORDER BY lastPlayedAt DESC LIMIT :limit
        """,
    )
    fun selectFirstUnfavoriteRecents(limit: Int): Flow<List<Game>>

    @Query("SELECT * FROM games WHERE isFavorite = 1 ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun selectFirstFavoritesRecents(limit: Int): Flow<List<Game>>

    @Query("SELECT * FROM games WHERE lastPlayedAt IS NOT NULL ORDER BY lastPlayedAt DESC LIMIT :limit")
    suspend fun asyncSelectFirstRecents(limit: Int): List<Game>

    @Query("SELECT * FROM games WHERE isFavorite = 1 ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun selectFirstFavorites(limit: Int): Flow<List<Game>>

    @Query("SELECT * FROM games WHERE lastPlayedAt IS NULL LIMIT :limit")
    fun selectFirstNotPlayed(limit: Int): Flow<List<Game>>

    @Query("SELECT * FROM games WHERE lastPlayedAt IS NOT NULL ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun selectFirstRecents(limit: Int): Flow<List<Game>>

    /** Games not played yet, added after [since1] in the folder whose files start with [folder1], or the same for the second. */
    @Query(
        "SELECT * FROM games WHERE lastPlayedAt IS NULL AND (" +
            "(lastIndexedAt > :since1 AND substr(fileUri, 1, length(:folder1)) = :folder1) OR " +
            "(lastIndexedAt > :since2 AND substr(fileUri, 1, length(:folder2)) = :folder2)) " +
            "ORDER BY lastIndexedAt DESC, title COLLATE NOCASE LIMIT :limit",
    )
    fun selectNewGames(
        folder1: String,
        since1: Long,
        folder2: String,
        since2: Long,
        limit: Int,
    ): Flow<List<Game>>

    @Query("SELECT EXISTS(SELECT 1 FROM games WHERE substr(fileUri, 1, length(:folder)) = :folder)")
    fun hasGamesIn(folder: String): Boolean

    /** Every game reduced to what Discover needs to pick from; re-emitted when the library changes. */
    @Query("SELECT id, systemId, lastPlayedAt IS NOT NULL AS played FROM games")
    fun selectDiscoveryCandidates(): Flow<List<DiscoveryCandidate>>

    @Query("SELECT * FROM games WHERE id IN (:ids)")
    suspend fun selectByIds(ids: List<Int>): List<Game>

    @Query("SELECT * FROM games WHERE systemId = :systemId ORDER BY COALESCE(customName, title) ASC, id DESC")
    fun selectBySystem(systemId: String): PagingSource<Int, Game>

    @Query("SELECT * FROM games WHERE systemId IN (:systemIds) ORDER BY COALESCE(customName, title) ASC, id DESC")
    fun selectBySystems(systemIds: List<String>): PagingSource<Int, Game>

    @Query("SELECT * FROM games ORDER BY COALESCE(customName, title) ASC")
    suspend fun selectAll(): List<Game>

    /** Every game, for "All systems". */
    @Query("SELECT * FROM games ORDER BY COALESCE(customName, title) ASC, id DESC")
    fun selectAllPaged(): PagingSource<Int, Game>

    @Query("SELECT DISTINCT systemId FROM games ORDER BY systemId ASC")
    suspend fun selectSystems(): List<String>

    @Query("SELECT count(*) count, systemId systemId FROM games GROUP BY systemId")
    fun selectSystemsWithCount(): Flow<List<SystemCount>>

    @Insert
    fun insert(games: List<Game>): List<Long>

    @Delete
    fun delete(games: List<Game>)

    @Update
    suspend fun update(game: Game)

    @Update
    fun update(games: List<Game>)
}

data class SystemCount(val systemId: String, val count: Int)
