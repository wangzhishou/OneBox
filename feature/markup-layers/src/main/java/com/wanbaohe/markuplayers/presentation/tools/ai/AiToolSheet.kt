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

package com.wanbaohe.markuplayers.presentation.tools.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.editor.EditorHorizontalActionItem
import com.wanbaohe.core.ui.widget.editor.EditorHorizontalActionStrip
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.markuplayers.R
import com.wanbaohe.markuplayers.data.image.OnnxCutoutModelState
import com.wanbaohe.markuplayers.domain.model.AiImageOp
import com.wanbaohe.markuplayers.domain.model.LayerType
import com.wanbaohe.markuplayers.presentation.screenLogic.MarkupLayersComponent
import kotlin.math.roundToInt

private const val LOCAL_CUTOUT_ACTION_ID = "__local_cutout__"

/**
 * 非模态「AI 处理」底部面板（挂载于 GlassEditorBottomChrome，无暗色蒙层）：
 * - 页 1「快捷处理」：单行横向滚动条，主推项「离线抠图」以 primaryContainer 置顶高亮，
 *   后续紧接 Cloud AI Pro 能力（图标 + 单行短标签，最大化画布可视区域）；
 *   高清端侧模型下载入口收进头部右侧轻量胶囊，不额外占纵向高度。
 * - 页 2「AI 生成」：紧凑 Prompt 输入框 + 生成按钮，选中图片图层时为图生图，未选中时为文生图。
 */
@Composable
internal fun AiToolPanel(
    component: MarkupLayersComponent,
    pointsCost: Int,
    onLocalCutoutClick: () -> Unit,
    onOpClick: (AiImageOp) -> Unit,
    onGenerateSubmit: (prompt: String, edit: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedImageLayer = component.selectedLayer?.takeIf {
        it.type is LayerType.Image && !it.transform.locked
    }
    val canProcess = if (component.selectedLayer == null) {
        component.hasImage
    } else {
        selectedImageLayer != null
    }
    val onnxModelState by component.onnxCutoutModelState.collectAsState()
    var prompt by rememberSaveable { mutableStateOf("") }

    val quickTabLabel = stringResource(R.string.markup_ai_tab_quick)
    val generateTabLabel = stringResource(R.string.markup_ai_tab_generate)
    val tabs = remember(quickTabLabel, generateTabLabel) {
        listOf(
            EditorPanelTab(id = "quick", label = quickTabLabel),
            EditorPanelTab(id = "generate", label = generateTabLabel),
        )
    }

    val localCutoutTitle = stringResource(R.string.markup_local_cutout_title)
    val opNames = AiImageOp.entries.map { it to stringResource(it.nameRes) }
    val actionItems = remember(localCutoutTitle, opNames, canProcess, component.isAiProcessing) {
        val enabled = canProcess && !component.isAiProcessing
        buildList {
            add(
                EditorHorizontalActionItem(
                    id = LOCAL_CUTOUT_ACTION_ID,
                    label = localCutoutTitle,
                    icon = AiImageOp.Segment.icon,
                    highlighted = true,
                    enabled = enabled,
                )
            )
            opNames.forEach { (op, name) ->
                add(
                    EditorHorizontalActionItem(
                        id = op.name,
                        label = name,
                        icon = op.icon,
                        highlighted = false,
                        enabled = enabled,
                    )
                )
            }
        }
    }

    EditorPagedPanel(
        tabs = tabs,
        pageHeight = 104.dp,
        modifier = modifier,
        trailingHeaderContent = {
            OnnxModelHeaderPill(
                modelState = onnxModelState,
                onDownloadClick = component::downloadOnnxCutoutModel,
            )
        },
    ) { page ->
        when (page) {
            0 -> {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    EditorHorizontalActionStrip(
                        items = actionItems,
                        onItemClick = { item ->
                            if (!canProcess) {
                                AppToastHost.showFailureToast(
                                    R.string.studio_ai_image_target_required
                                )
                                return@EditorHorizontalActionStrip
                            }
                            if (component.isAiProcessing) return@EditorHorizontalActionStrip
                            if (item.id == LOCAL_CUTOUT_ACTION_ID) {
                                onLocalCutoutClick()
                            } else {
                                AiImageOp.entries.firstOrNull { it.name == item.id }?.let(onOpClick)
                            }
                        },
                    )
                    if (onnxModelState is OnnxCutoutModelState.Downloading) {
                        val progress = (onnxModelState as OnnxCutoutModelState.Downloading).progress
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth().height(2.dp),
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(2.dp),
                            )
                        }
                    }
                }
            }

            else -> {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        GlassOutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            placeholder = {
                                Text(
                                    text = stringResource(
                                        if (selectedImageLayer != null) R.string.markup_ai_edit_image_hint
                                        else R.string.markup_ai_generate_hint
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        ConfirmButton(
                            text = stringResource(R.string.markup_ai_generate_action),
                            enabled = !component.isAiProcessing,
                            onClick = {
                                if (prompt.isBlank()) {
                                    AppToastHost.showFailureToast(R.string.markup_ai_generate_empty)
                                    return@ConfirmButton
                                }
                                onGenerateSubmit(prompt.trim(), selectedImageLayer != null)
                                prompt = ""
                            },
                        )
                    }
                    Text(
                        text = stringResource(R.string.markup_ai_generate_points_hint, pointsCost),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun OnnxModelHeaderPill(
    modelState: OnnxCutoutModelState,
    onDownloadClick: () -> Unit,
) {
    when (modelState) {
        is OnnxCutoutModelState.NotDownloaded,
        is OnnxCutoutModelState.Failed -> {
            Text(
                text = stringResource(R.string.markup_local_cutout_onnx_download),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(ShapeDefaults.small)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .clickable(onClick = onDownloadClick)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        is OnnxCutoutModelState.Downloading -> {
            val progress = modelState.progress
            Text(
                text = if (progress != null) {
                    stringResource(
                        R.string.markup_local_cutout_onnx_downloading,
                        (progress * 100f).roundToInt().coerceIn(0, 100),
                    )
                } else {
                    stringResource(R.string.markup_local_cutout_onnx_downloading_indeterminate)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }

        OnnxCutoutModelState.Ready -> {
            Text(
                text = stringResource(R.string.markup_local_cutout_onnx_ready),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
