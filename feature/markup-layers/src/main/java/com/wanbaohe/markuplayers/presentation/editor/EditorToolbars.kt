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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons as MaterialIcons
import androidx.compose.material.icons.outlined.Gradient
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ai.report.AiContentReportDialog
import com.shifenmiao.common.ai.report.AiContentReportMenuItem
import com.shifenmiao.common.ui.ImmersiveModeState
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.BackgroundColor
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.DeleteSweep
import com.t8rin.imagetoolbox.core.resources.icons.Eraser
import com.t8rin.imagetoolbox.core.resources.icons.Fullscreen
import com.t8rin.imagetoolbox.core.resources.icons.Share
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBurstMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFilters
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRename
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.editor.EditorToolLabel
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.glassDense
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.markuplayers.R
import com.wanbaohe.markuplayers.presentation.screenLogic.MarkupLayersComponent
import com.wanbaohe.markuplayers.presentation.tools.EditorTool
import com.wanbaohe.markuplayers.presentation.tools.EditorTools

@Composable
internal fun EditorTopBarActions(
    component: MarkupLayersComponent,
    immersiveModeState: ImmersiveModeState,
    onOpenCanvasBackground: () -> Unit,
    onOpenEffects: () -> Unit,
    onOpenMask: () -> Unit,
    onOpenBatch: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var showRenameProject by rememberSaveable { mutableStateOf(false) }
    var projectName by rememberSaveable { mutableStateOf("") }
    var showSaveError by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(component.projectSaveError) {
        if (component.projectSaveError != null) showSaveError = true
    }
    var showClearLayersDialog by remember { mutableStateOf(false) }
    var showAiContentReport by remember { mutableStateOf(false) }
    EnhancedIconButton(
        onClick = { component.saveProject() },
        enabled = !component.isProjectSaving
    ) {
        Icon(
            imageVector = MaterialIcons.Outlined.Save,
            contentDescription = stringResource(R.string.studio_project_save)
        )
    }
    Box {
        EnhancedIconButton(onClick = { menuExpanded = true }) {
            Icon(
                imageVector = Icons.Outlined.LineMore,
                contentDescription = stringResource(R.string.markup_more_options)
            )
        }
        EnhancedDropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.studio_project_rename)) },
                leadingIcon = { Icon(Icons.Outlined.LineRename, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    projectName = component.projectName
                    showRenameProject = true
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.studio_effects_edit, component.targetEffects.size)) },
                leadingIcon = { Icon(Icons.Outlined.LineFilters, contentDescription = null) },
                enabled = component.activeToolId != EditorTools.ID_DRAW,
                onClick = {
                    menuExpanded = false
                    onOpenEffects()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.studio_mask)) },
                leadingIcon = { Icon(MaterialIcons.Outlined.Gradient, contentDescription = null) },
                enabled = component.activeToolId != EditorTools.ID_DRAW,
                onClick = {
                    menuExpanded = false
                    onOpenMask()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.studio_batch_recipes)) },
                leadingIcon = { Icon(Icons.Outlined.LineBurstMode, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onOpenBatch()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.markup_menu_immersive_preview)) },
                leadingIcon = { Icon(Icons.Outlined.Fullscreen, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    immersiveModeState.enterImmersive()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.studio_workspace_background)) },
                leadingIcon = { Icon(Icons.Outlined.BackgroundColor, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onOpenCanvasBackground()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.markup_menu_share)) },
                leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    component.shareBitmap(AppToastHost::showConfetti)
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.markup_menu_copy)) },
                leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    component.cacheCurrentImage(Clipboard::copy)
                }
            )
            AiContentReportMenuItem(
                onClick = {
                    menuExpanded = false
                    showAiContentReport = true
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.markup_menu_clear_layers)) },
                leadingIcon = { Icon(Icons.Outlined.DeleteSweep, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    showClearLayersDialog = true
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.studio_effects_clear)) },
                leadingIcon = { Icon(Icons.Rounded.Eraser, contentDescription = null) },
                enabled = component.targetEffects.isNotEmpty(),
                onClick = {
                    menuExpanded = false
                    component.selectFilter(null)
                }
            )
        }
    }

    if (showAiContentReport) {
        AiContentReportDialog(
            contentPreview = component.aiContentReportPreview,
            onDismiss = { showAiContentReport = false },
            onSubmit = { reason, details ->
                component.submitAiContentReport(reason, details)
            },
        )
    }

    EnhancedAlertDialog(
        visible = showRenameProject,
        onDismissRequest = { showRenameProject = false },
        title = { Text(stringResource(R.string.studio_project_rename)) },
        text = {
            GlassOutlinedTextField(
                value = projectName,
                onValueChange = { projectName = it.take(120) },
                label = { Text(stringResource(R.string.studio_project_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        dismissButton = {
            CancelButton(
                text = stringResource(R.string.markup_cancel),
                onClick = { showRenameProject = false }
            )
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.markup_confirm),
                enabled = projectName.isNotBlank(),
                onClick = {
                    component.renameProject(projectName.trim())
                    showRenameProject = false
                }
            )
        }
    )
    EnhancedAlertDialog(
        visible = showSaveError && component.projectSaveError != null,
        onDismissRequest = { showSaveError = false },
        title = { Text(stringResource(R.string.studio_project_save_failed_title)) },
        text = {
            Text(stringResource(R.string.studio_project_save_error, component.projectSaveError.orEmpty()))
        },
        dismissButton = {
            CancelButton(
                text = stringResource(R.string.markup_cancel),
                onClick = { showSaveError = false }
            )
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.studio_retry),
                enabled = !component.isProjectSaving,
                onClick = {
                    showSaveError = false
                    component.saveProject()
                }
            )
        }
    )

    EnhancedAlertDialog(
        visible = showClearLayersDialog,
        onDismissRequest = { showClearLayersDialog = false },
        title = { Text(stringResource(R.string.markup_clear_layers_title)) },
        text = { Text(stringResource(R.string.markup_clear_layers_message)) },
        dismissButton = {
            CancelButton(
                text = stringResource(R.string.markup_cancel),
                onClick = { showClearLayersDialog = false }
            )
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.markup_confirm),
                onClick = {
                    showClearLayersDialog = false
                    component.clearLayers()
                }
            )
        }
    )
}

@Composable
internal fun EditorSideBar(
    component: MarkupLayersComponent,
    onToolClick: (EditorTool) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .glassBackground(
                style = GlassStyle.None,
                shape = ShapeDefaults.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            )
            .heightIn(max = 480.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 8.dp)
    ) {
        EditorTools.sideBar.forEach { tool ->
            EditorToolItem(
                tool = tool,
                isActive = component.activeToolId == tool.id,
                onClick = { onToolClick(tool) }
            )
        }
    }
}

/** 底部主 Tab 栏:Tab 区窄屏可横滑、宽屏按可用宽度均分;「保存」固定右端 */
@Composable
internal fun EditorBottomBar(
    component: MarkupLayersComponent,
    activeBottomTab: String?,
    onToolClick: (EditorTool) -> Unit,
    onExportClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .glassDense(shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val tabs = EditorTools.bottomTab
            val itemWidth = maxOf(TAB_ITEM_MIN_WIDTH, maxWidth / tabs.size)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                tabs.forEach { tool ->
                    EditorToolItem(
                        tool = tool,
                        isActive = activeBottomTab == tool.id,
                        onClick = { onToolClick(tool) },
                        modifier = Modifier.width(itemWidth)
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        if (component.isBackgroundHandoff) {
            ConfirmButton(
                text = stringResource(R.string.markup_use_as_card_background),
                enabled = component.hasImage && !component.isSaving,
                onClick = component::completeBackgroundHandoff
            )
        } else {
            ConfirmButton(
                text = stringResource(R.string.studio_export_image),
                onClick = onExportClick
            )
        }
    }
}

private val TAB_ITEM_MIN_WIDTH = 64.dp

@Composable
internal fun DrawModeActionBar(
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .glassDense(shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        CancelButton(
            text = stringResource(R.string.markup_cancel),
            onClick = onCancel
        )
        Spacer(Modifier.weight(1f))
        ConfirmButton(
            text = stringResource(R.string.markup_draw_done),
            onClick = onConfirm
        )
    }
}

@Composable
internal fun AiRectActionBar(
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .glassDense(shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        CancelButton(
            text = stringResource(R.string.markup_cancel),
            onClick = onCancel
        )
        Text(
            text = stringResource(R.string.markup_ai_rect_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
        )
        ConfirmButton(
            text = stringResource(R.string.markup_confirm),
            onClick = onConfirm
        )
    }
}

@Composable
private fun EditorToolItem(
    tool: EditorTool,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = if (isActive) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .size(width = 64.dp, height = 56.dp)
            .clip(ShapeDefaults.default)
            .background(
                if (isActive) {
                    MaterialTheme.colorScheme.primaryContainer
                } else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = tool.icon,
            contentDescription = stringResource(tool.titleRes),
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        EditorToolLabel(
            text = stringResource(tool.titleRes),
            color = contentColor
        )
    }
}
