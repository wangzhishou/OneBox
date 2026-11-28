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

package com.wanbaohe.dynamicui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.wanbaohe.dynamicui.ir.UiNode
import com.wanbaohe.dynamicui.ir.propString
import com.wanbaohe.dynamicui.renderer.ComponentRegistry
import com.wanbaohe.dynamicui.renderer.RenderContext
import com.wanbaohe.dynamicui.state.UiStateScope
import com.wanbaohe.dynamicui.state.rememberResolvedString

/**
 * Media component renderers: AsyncImage (Coil3).
 * Registered via [registerMediaComponents].
 */

// ─── Registration ────────────────────────────────────────────────────────────

fun ComponentRegistry.registerMediaComponents() {
    register("AsyncImage") { node, scope, ctx, itemCtx -> AsyncImageRenderer(node, scope, ctx, itemCtx) }
    register("Image") { node, scope, ctx, itemCtx -> AsyncImageRenderer(node, scope, ctx, itemCtx) }
    register("NetworkImage") { node, scope, ctx, itemCtx -> AsyncImageRenderer(node, scope, ctx, itemCtx) }
}

// ─── AsyncImage (Coil 3) ──────────────────────────────────────────────────────

@Composable
private fun AsyncImageRenderer(node: UiNode, scope: UiStateScope, ctx: RenderContext, itemContext: Map<String, Any?> = emptyMap()) {
    val model = rememberResolvedString(
        node.props["url"] ?: node.props["model"] ?: node.props["src"],
        scope,
        itemContext,
    )
    val contentDescription = node.propString("contentDescription")
    val contentScale = parseContentScale(node.propString("contentScale").ifEmpty { node.propString("scale") })

    AsyncImage(
        model = model.ifEmpty { null },
        contentDescription = contentDescription,
        modifier = ctx.modifierPipeline.build(node.modifier),
        contentScale = contentScale,
    )
}

// ─── Helpers ─────────────────────────────────────────────────────────────────

private fun parseContentScale(raw: String?): ContentScale = when (raw) {
    "Crop" -> ContentScale.Crop
    "FillBounds" -> ContentScale.FillBounds
    "FillHeight" -> ContentScale.FillHeight
    "FillWidth" -> ContentScale.FillWidth
    "Fit" -> ContentScale.Fit
    "Inside" -> ContentScale.Inside
    "None" -> ContentScale.None
    else -> ContentScale.Crop
}

