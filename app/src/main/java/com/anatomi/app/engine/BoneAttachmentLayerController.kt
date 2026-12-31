package com.anatomi.app.engine

import com.anatomi.app.data.local.entity.LandmarkPinDto
import com.anatomi.app.ui.detail.AnatomicalAttachment
import com.anatomi.app.ui.detail.AnatomicalAttachmentData

class BoneAttachmentLayerController {
    fun filterAttachmentPins(
        allPins: List<LandmarkPinDto>,
        showAttachments: Boolean
    ): List<LandmarkPinDto> {
        if (!showAttachments) return emptyList()
        return allPins.filter { it.kind == "origin" || it.kind == "insertion" || it.kind == "landmark" }
    }

    fun resolveAttachmentInfo(nodeId: String, latinBase: String): AnatomicalAttachment? {
        val normalized = latinBase.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        return AnatomicalAttachmentData.forStructure(nodeId)
            ?: AnatomicalAttachmentData.forStructure(normalized)
    }
}
