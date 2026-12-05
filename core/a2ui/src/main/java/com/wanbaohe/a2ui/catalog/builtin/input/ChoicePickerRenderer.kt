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

package com.wanbaohe.a2ui.catalog.builtin.input

import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.a2ui.catalog.A2uiComponentRenderer
import com.wanbaohe.a2ui.catalog.A2uiRenderContext
import com.wanbaohe.a2ui.domain.model.A2uiComponent
import com.wanbaohe.a2ui.domain.model.DynamicValue
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject

class ChoicePickerRenderer @Inject constructor() : A2uiComponentRenderer {

    override val componentType = "ChoicePicker"

    @Composable
    override fun Render(
        component: A2uiComponent,
        context: A2uiRenderContext,
        children: @Composable () -> Unit,
    ) {
        val options = parseOptions(context.resolveDynamic(component.properties["options"]))
        val selectedDynamic = component.properties["selected"] ?: component.properties["value"]
        val selectedValue = context.resolveString(selectedDynamic) ?: options.firstOrNull()?.value ?: ""
        val pointerPath = (selectedDynamic as? DynamicValue.Pointer)?.path

        if (options.isEmpty()) return

        // 等分一行会把长标签拆开并画到相邻格子上。选项按内容宽度换行，每个词都完整。
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(8.dp)
                rowGap(8.dp)
                alignItems(FlexAlignItems.Center)
            },
        ) {
            options.forEach { option ->
                GlassFilterChip(
                    selected = option.value == selectedValue,
                    onClick = {
                        pointerPath?.let { context.updateDataModel(it, JsonPrimitive(option.value)) }
                    },
                    label = { Text(option.label) },
                )
            }
        }
    }

    private fun parseOptions(json: JsonElement?): List<ChoiceOption> {
        if (json == null) return emptyList()
        return runCatching {
            when (json) {
                is JsonArray -> json.mapNotNull { element ->
                    when (element) {
                        is JsonPrimitive -> element.contentOrNull?.let { ChoiceOption(it, it) }
                        is JsonObject -> {
                            val label = element["label"]?.jsonPrimitive?.contentOrNull
                            val value = element["value"]?.jsonPrimitive?.contentOrNull
                            if (label != null && value != null) ChoiceOption(label, value) else null
                        }
                        else -> null
                    }
                }
                is JsonPrimitive -> json.contentOrNull?.let { listOf(ChoiceOption(it, it)) } ?: emptyList()
                else -> emptyList()
            }
        }.getOrDefault(emptyList())
    }

    private data class ChoiceOption(
        val label: String,
        val value: String,
    )
}
