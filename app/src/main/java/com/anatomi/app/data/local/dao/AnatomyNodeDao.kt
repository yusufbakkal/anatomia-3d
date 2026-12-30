package com.anatomi.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.anatomi.app.data.local.entity.AnatomyNodeEntity
import com.anatomi.app.data.local.entity.SavedBookmarkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AnatomyNodeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(nodes: List<AnatomyNodeEntity>)

    @Query("SELECT COUNT(*) FROM anatomy_nodes")
    suspend fun countNodes(): Int

    @Query("SELECT * FROM anatomy_nodes ORDER BY latinName ASC")
    fun observeAllNodes(): Flow<List<AnatomyNodeEntity>>

    @Query("SELECT * FROM anatomy_nodes WHERE nodeId = :nodeId LIMIT 1")
    suspend fun findById(nodeId: String): AnatomyNodeEntity?

    @Query("SELECT * FROM anatomy_nodes WHERE LOWER(rawMeshName) = LOWER(:rawName) LIMIT 1")
    suspend fun findByRawMeshName(rawName: String): AnatomyNodeEntity?

    @Query("SELECT * FROM anatomy_nodes WHERE nodeId IN (:ids)")
    suspend fun findByIds(ids: List<String>): List<AnatomyNodeEntity>

    @Query("SELECT * FROM anatomy_nodes WHERE jointPivotConfigJson != ''")
    fun observeJointNodes(): Flow<List<AnatomyNodeEntity>>

    @Query(
        """
        SELECT anatomy_nodes.* FROM anatomy_nodes
        JOIN anatomy_nodes_fts ON anatomy_nodes.rowid = anatomy_nodes_fts.rowid
        WHERE anatomy_nodes_fts MATCH :ftsQuery
        LIMIT 30
        """
    )
    suspend fun searchFts(ftsQuery: String): List<AnatomyNodeEntity>

    @Query("SELECT * FROM saved_scene_bookmarks ORDER BY createdAtMs DESC")
    fun observeBookmarks(): Flow<List<SavedBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: SavedBookmarkEntity): Long

    @Query("DELETE FROM saved_scene_bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmark(bookmarkId: Long)
}
