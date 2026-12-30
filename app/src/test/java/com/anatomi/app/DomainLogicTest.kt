package com.anatomi.app

import com.anatomi.app.domain.DissectionCommandStack
import com.anatomi.app.engine.ClippingPlaneController
import com.anatomi.app.ui.anatomy.ClippingAxis
import com.anatomi.app.ui.viewer3d.AnatomyMetadataResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainLogicTest {

    @Test
    fun dissectionCommandStackSupportsHideUndoRedoAndReset() {
        val stack = DissectionCommandStack()
        val s1 = stack.hide(listOf("Frontal bone"))
        assertTrue("Frontal bone" in s1.hiddenMeshNames)
        assertTrue(stack.canUndo)

        val s2 = stack.toggleIsolate("Femur.r")
        assertEquals("Femur.r", s2.isolatedMeshName)

        val undone = stack.undo()
        assertNull(undone.isolatedMeshName)
        assertTrue(stack.canRedo)

        val redone = stack.redo()
        assertEquals("Femur.r", redone.isolatedMeshName)

        val reset = stack.reset()
        assertTrue(reset.hiddenMeshNames.isEmpty())
        assertFalse(stack.canUndo)
    }

    @Test
    fun clippingPlaneControllerEvaluatesAxialPlane() {
        val ctrl = ClippingPlaneController()
        val eq = ctrl.computePlane(ClippingAxis.AXIAL, 0.5f, inverted = false)
        assertTrue(eq.enabled)
        assertTrue(ctrl.isWorldPointClipped(0f, 0.5f, 0f, eq))
        assertFalse(ctrl.isWorldPointClipped(0f, -0.5f, 0f, eq))
    }

    @Test
    fun metadataResolverClassifiesRealGlbLayers() {
        assertEquals("kas", AnatomyMetadataResolver.glbSystemForLayer("kas_deep"))
        assertEquals("cover", AnatomyMetadataResolver.classifySubLayer("kas", "Inguinal ligament.l"))
        assertEquals("kas_deep", AnatomyMetadataResolver.classifySubLayer("kas", "Pectoralis minor muscle.r"))
        assertEquals("kas_superficial", AnatomyMetadataResolver.classifySubLayer("kas", "External abdominal oblique muscle.l"))
    }
}
