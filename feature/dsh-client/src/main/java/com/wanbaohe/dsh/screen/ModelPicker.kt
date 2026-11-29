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

package com.wanbaohe.dsh.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import com.wanbaohe.core.ui.widget.glass.GlassButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.dsh.R
import com.wanbaohe.dsh.component.DshRootComponent
import com.wanbaohe.dsh.wire.model.ModelProviderGroup
import com.wanbaohe.dsh.wire.model.ModelReasoningEffort
import com.wanbaohe.dsh.wire.model.ModelSelection
import com.wanbaohe.dsh.wire.model.ModelCatalog
import com.wanbaohe.dsh.wire.model.catalogEntryOf
import com.wanbaohe.dsh.wire.model.isRoutable

/**
 * 模型选择器(DSH 0.1.5-rc.2):
 * `session/modelCatalog` 拉目录(provider 分组 + 默认选择 + 可路由 provider 名单),
 * reasoningEffort 档位以 FilterChip 选择;「应用」走 `session/selectModel`。
 * 选择可与目录成员无关(服务端语义);provider 不可路由只警示不拦截
 * (prompt 前服务端会回 `session/model-unavailable`)。
 */
@Composable
fun ModelPickerDialog(
    sessionId: String,
    component: DshRootComponent,
    onDismiss: () -> Unit
) {
    var catalog by remember { mutableStateOf<ModelCatalog?>(null) }
    var failed by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<ModelSelection?>(null) }
    var effort by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(sessionId) {
        val loaded = component.loadModelCatalog(sessionId)
        if (loaded == null) {
            failed = true
        } else {
            catalog = loaded
            picked = loaded.default
            // 推理力度初值:当前值 → 主机推荐默认 → 首档(无默认选择时留空)
            val currentSelection = loaded.default
            val reasoning = currentSelection?.let { loaded.catalogEntryOf(it) }?.reasoning
            effort = currentSelection?.reasoningEffort
                ?: reasoning?.defaultEffort
                ?: reasoning?.efforts?.firstOrNull()?.id
        }
    }

    val pickedEfforts = catalog?.let { c ->
        picked?.let { c.catalogEntryOf(it)?.reasoning?.efforts }
    }.orEmpty()

    EnhancedAlertDialog(

        visible = true,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dsh_model_picker)) },
        text = {
            when {
                failed -> Text(stringResource(R.string.dsh_model_load_failed))
                catalog == null -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                }

                else -> ModelCatalogContent(
                    catalog = catalog!!,
                    picked = picked,
                    effort = effort,
                    efforts = pickedEfforts,
                    onPick = { selection ->
                        picked = selection
                        // 换模型后重定力度档:主机默认 → 首档
                        val reasoning = catalog!!.catalogEntryOf(selection)?.reasoning
                        effort = reasoning?.defaultEffort ?: reasoning?.efforts?.firstOrNull()?.id
                    },
                    onEffortChange = { effort = it }
                )
            }
        },
        confirmButton = {
            GlassButton(
                onClick = {
                    val selection = picked ?: return@GlassButton
                    component.applyModelSelection(
                        sessionId = sessionId,
                        provider = selection.provider,
                        model = selection.model,
                        reasoningEffort = if (pickedEfforts.isEmpty()) null else effort
                    )
                    onDismiss()
                },
                enabled = picked != null && catalog != null
            ) {
                Text(stringResource(R.string.dsh_model_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dsh_cancel))
            }
        }
    )
}

/** 目录主体:routable 警示 + provider 分组(默认展开当前选择所在组)+ 力度档 */
@Composable
private fun ModelCatalogContent(
    catalog: ModelCatalog,
    picked: ModelSelection?,
    effort: String?,
    efforts: List<ModelReasoningEffort>,
    onPick: (ModelSelection) -> Unit,
    onEffortChange: (String?) -> Unit
) {
    LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
        if (picked != null && !catalog.isRoutable(picked.provider)) {
            item(key = "routable_warning") {
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = stringResource(R.string.dsh_model_routable_warning),
                        modifier = Modifier.padding(8.dp),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
        for (group in catalog.groups) {
            item(key = "group_${group.id}") {
                ModelGroupSection(
                    group = group,
                    picked = picked,
                    initiallyExpanded = picked?.provider == group.id,
                    onPick = onPick
                )
            }
        }
        if (picked != null && efforts.isNotEmpty()) {
            item(key = "efforts") {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    Text(
                        text = stringResource(R.string.dsh_model_reasoning_effort),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlexBox(
                        config = {
                            wrap(FlexWrap.Wrap)
                            columnGap(6.dp)
                        },
                    ) {
                        for (option in efforts) {
                            FilterChip(
                                shape = OneBoxDesignSystem.chipShape,
                                selected = effort == option.id,
                                onClick = { onEffortChange(option.id) },
                                label = { Text(option.name, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** provider 分组:头部可展开/收起(默认只展开当前选择所在组),模型单选行 */
@Composable
private fun ModelGroupSection(
    group: ModelProviderGroup,
    picked: ModelSelection?,
    initiallyExpanded: Boolean,
    onPick: (ModelSelection) -> Unit
) {
    var expanded by remember(group.id) { mutableStateOf(initiallyExpanded) }
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = group.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (expanded) "▾" else "▸",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (expanded) {
            for (model in group.models) {
                val selected = picked != null &&
                    picked.provider == group.id && picked.model == model.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(ModelSelection(provider = group.id, model = model.id)) }
                        .padding(start = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Column(modifier = Modifier.padding(vertical = 2.dp)) {
                        Text(text = model.name, fontSize = 13.sp)
                        Text(
                            text = model.id,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
