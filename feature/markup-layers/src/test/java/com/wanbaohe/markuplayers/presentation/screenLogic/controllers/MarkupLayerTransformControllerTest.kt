/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.markuplayers.presentation.screenLogic.controllers

import androidx.compose.ui.unit.IntSize
import com.wanbaohe.markuplayers.domain.model.LayerTransform
import com.wanbaohe.markuplayers.domain.model.LayerType
import com.wanbaohe.markuplayers.domain.model.MarkupLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkupLayerTransformControllerTest {

    @Test
    fun snapTransform_snapsCenterAnd15DegreeIncrements() {
        val controller = MarkupLayerTransformController()
        val snapped = controller.snapTransform(
            LayerTransform(centerX = 0.508f, centerY = 0.491f, rotation = 44.2f)
        )
        assertEquals(0.5f, snapped.centerX, 0.0001f)
        assertEquals(0.5f, snapped.centerY, 0.0001f)
        assertEquals(45f, snapped.rotation, 0.0001f)
    }

    @Test
    fun applyTransformTransient_movesLinkedSelectedLayersTogether() {
        val controller = MarkupLayerTransformController()
        val primary = MarkupLayer(
            id = "a",
            type = LayerType.Text.Default,
            transform = LayerTransform(centerX = 0.4f, centerY = 0.5f, scale = 1f, rotation = 0f),
        )
        val secondary = MarkupLayer(
            id = "b",
            type = LayerType.Text.Default,
            transform = LayerTransform(centerX = 0.6f, centerY = 0.5f, scale = 1f, rotation = 0f),
        )
        controller.setSelection(setOf("a", "b"), primaryId = "a")

        val updated = controller.applyTransformTransient(
            id = "a",
            transform = primary.transform.copy(centerX = 0.5f, centerY = 0.6f),
            layers = listOf(primary, secondary),
            sourceSize = IntSize(1000, 1000),
        )

        assertNotNull(updated)
        val movedB = updated!!.first { it.id == "b" }
        assertEquals(0.7f, movedB.transform.centerX, 0.001f)
        assertEquals(0.6f, movedB.transform.centerY, 0.001f)
    }

    @Test
    fun groupAndSelectLayer_selectsAllUnlockedMembers() {
        val controller = MarkupLayerTransformController()
        val layer1 = MarkupLayer(id = "1", type = LayerType.Text.Default)
        val layer2 = MarkupLayer(id = "2", type = LayerType.Text.Default)
        controller.setSelection(setOf("1", "2"), primaryId = "1")

        val grouped = controller.groupSelected(listOf(layer1, layer2))
        assertNotNull(grouped)
        assertNotNull(grouped!![0].groupId)
        assertEquals(grouped[0].groupId, grouped[1].groupId)

        controller.clearSelection()
        controller.selectLayer("1", grouped)
        assertEquals(setOf("1", "2"), controller.selectedLayerIds)

        val ungrouped = controller.ungroupSelected(grouped)
        assertNotNull(ungrouped)
        assertNull(ungrouped!![0].groupId)
        assertNull(ungrouped[1].groupId)
    }

    @Test
    fun computeTextAnchorShift_anchorsLeftAndRightAlignedText() {
        val controller = MarkupLayerTransformController()
        val leftLayer = MarkupLayer(
            id = "l",
            type = LayerType.Text.Default.copy(alignment = LayerType.Text.TextAlignment.Left),
            transform = LayerTransform(centerX = 0.5f),
        )
        val shiftedLeft = controller.computeTextAnchorShift(leftLayer, deltaWidthPx = 100f, canvasWidthPx = 1000f)
        assertNotNull(shiftedLeft)
        assertEquals(0.55f, shiftedLeft!!.centerX, 0.0001f)

        val centerLayer = leftLayer.copy(
            type = LayerType.Text.Default.copy(alignment = LayerType.Text.TextAlignment.Center)
        )
        assertNull(controller.computeTextAnchorShift(centerLayer, deltaWidthPx = 100f, canvasWidthPx = 1000f))
        assertTrue(controller.selectedLayerIds.isEmpty())
    }
}
