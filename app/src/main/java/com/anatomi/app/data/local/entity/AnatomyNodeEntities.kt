package com.anatomi.app.data.local.entity

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "anatomy_nodes")
data class AnatomyNodeEntity(
    @PrimaryKey val nodeId: String,
    val rawMeshName: String,
    val side: String,
    val latinName: String,
    val turkishName: String,
    val englishName: String,
    val systemId: String,
    val regionId: String,
    val depthLayer: Int,
    val parentGroupId: String,
    val hierarchyPath: String,
    val structureType: String,
    val description: String,
    val origin: String,
    val insertion: String,
    val innervation: String,
    val bloodSupply: String,
    val action: String,
    val clinicalNotes: String,
    val relatedNodeIdsJson: String,
    val landmarkPinsJson: String,
    val jointPivotConfigJson: String
)

@Fts4(contentEntity = AnatomyNodeEntity::class)
@Entity(tableName = "anatomy_nodes_fts")
data class AnatomyNodeFtsEntity(
    val latinName: String,
    val turkishName: String,
    val englishName: String,
    val rawMeshName: String,
    val hierarchyPath: String,
    val description: String
)

@Entity(tableName = "saved_scene_bookmarks")
data class SavedBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val createdAtMs: Long,
    val gender: String,
    val activeSystemsCsv: String,
    val hiddenNodesCsv: String,
    val fadedNodesCsv: String,
    val selectedNodesCsv: String,
    val clipAxis: String,
    val clipValue: Float,
    val clipInverted: Boolean,
    val cameraMatrixCsv: String,
    val thumbnailPath: String
)

@Serializable
data class LandmarkPinDto(
    val id: String,
    val label: String,
    val kind: String = "landmark",
    val x: Float,
    val y: Float,
    val z: Float
)

@Serializable
data class JointPivotConfigDto(
    val jointId: String,
    val jointNameTr: String,
    val motionName: String,
    val pivotX: Float,
    val pivotY: Float,
    val pivotZ: Float,
    val axisX: Float,
    val axisY: Float,
    val axisZ: Float,
    val minAngleDeg: Float,
    val maxAngleDeg: Float,
    val childMeshPatterns: List<String> = emptyList()
)

@Serializable
data class AnatomyMetadataDto(
    val nodeId: String,
    val rawMeshName: String,
    val side: String = "median",
    val latinName: String,
    val turkishName: String,
    val englishName: String,
    val systemId: String,
    val regionId: String,
    val depthLayer: Int = 1,
    val parentGroupId: String = "",
    val hierarchyPath: String = "",
    val structureType: String = "structure",
    val description: String = "",
    val origin: String = "",
    val insertion: String = "",
    val innervation: String = "",
    val bloodSupply: String = "",
    val action: String = "",
    val clinicalNotes: String = "",
    val relatedNodeIds: List<String> = emptyList(),
    val landmarkPins: List<LandmarkPinDto> = emptyList(),
    val jointPivotConfig: JointPivotConfigDto? = null
)
