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

package com.wanbaohe.markuplayers.presentation.editor

import com.wanbaohe.markuplayers.data.project.MarkupDocumentCodec
import com.wanbaohe.markuplayers.domain.model.LayerTransform
import com.wanbaohe.markuplayers.domain.model.LayerType
import com.wanbaohe.markuplayers.domain.model.MarkupLayer
import com.wanbaohe.markuplayers.domain.project.MarkupDocument
import com.wanbaohe.markuplayers.presentation.home.StudioTemplates
import com.wanbaohe.markuplayers.presentation.screenLogic.controllers.partitionVisibleLayersAroundBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlagshipP1FeaturesTest {

    @Test
    fun smartSnapAlignsToCanvasCenterAndSiblings() {
        val sibling = MarkupLayer(
            id = "sibling",
            type = LayerType.Text.Default,
            transform = LayerTransform(centerX = 0.25f, centerY = 0.75f)
        )
        val active = MarkupLayer(
            id = "active",
            type = LayerType.Text.Default,
            transform = LayerTransform(centerX = 0.508f, centerY = 0.742f, rotation = 44.1f)
        )
        val snap = computeSmartSnap("active", active.transform, listOf(sibling, active))
        assertEquals(0.5f, snap.transform.centerX, 0.0001f)
        assertEquals(0.75f, snap.transform.centerY, 0.0001f)
        assertEquals(45f, snap.transform.rotation, 0.0001f)
        assertTrue(0.5f in snap.verticalGuides)
        assertTrue(0.75f in snap.horizontalGuides)
        assertEquals(45, snap.snappedAngleDeg)
    }

    @Test
    fun textShadowRoundTripsThroughDocumentCodec() {
        val shadow = LayerType.Text.TextShadow(
            color = 0xAA112233.toInt(),
            offsetXRatio = 0.005f,
            offsetYRatio = 0.007f,
            blurRatio = 0.01f,
        )
        val doc = MarkupDocument(
            baseUri = "/tmp/base.png",
            width = 1080,
            height = 1080,
            layers = listOf(
                MarkupLayer(
                    id = "t1",
                    type = LayerType.Text.Default.copy(text = "Hello", shadow = shadow)
                )
            )
        )
        val decoded = MarkupDocumentCodec.decode(MarkupDocumentCodec.encode(doc))
        val textLayer = decoded.layers.single().type as LayerType.Text
        assertEquals(shadow, textLayer.shadow)
    }

    @Test
    fun studioTemplatesProduceValidSerializableDocuments() {
        assertTrue(StudioTemplates.all.size >= 6)
        StudioTemplates.all.forEach { template ->
            val layers = template.buildLayers { id -> "res_$id" }
            assertTrue("Template ${template.id} should have layers", layers.isNotEmpty())
            val doc = MarkupDocument(
                baseUri = "/tmp/${template.id}.png",
                width = template.width,
                height = template.height,
                layers = layers
            )
            val roundTripped = MarkupDocumentCodec.decode(MarkupDocumentCodec.encode(doc))
            assertEquals(layers.size, roundTripped.layers.size)
            assertNotNull(roundTripped.layers.first().id)
        }
    }

    @Test
    fun partitionVisibleLayersAroundBasePreservesZOrderWhenLayersHidden() {
        val hiddenA = MarkupLayer(
            id = "A",
            type = LayerType.Text.Default,
            transform = LayerTransform(visible = false),
        )
        val visibleB = MarkupLayer(
            id = "B",
            type = LayerType.Text.Default,
            transform = LayerTransform(visible = true),
        )
        val (below1, above1) = partitionVisibleLayersAroundBase(
            layers = listOf(hiddenA, visibleB),
            baseOrder = 1,
        )
        assertTrue(below1.isEmpty())
        assertEquals(listOf("B"), above1.map { it.id })

        val visibleA = hiddenA.copy(transform = LayerTransform(visible = true))
        val hiddenB = visibleB.copy(transform = LayerTransform(visible = false))
        val visibleC = MarkupLayer(
            id = "C",
            type = LayerType.Text.Default,
            transform = LayerTransform(visible = true),
        )
        val (below2, above2) = partitionVisibleLayersAroundBase(
            layers = listOf(visibleA, hiddenB, visibleC),
            baseOrder = 2,
        )
        assertEquals(listOf("A"), below2.map { it.id })
        assertEquals(listOf("C"), above2.map { it.id })
    }
}
