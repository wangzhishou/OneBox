/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.textcard.presentation.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.widget.card.PreviewCard
import com.wanbaohe.core.ui.widget.card.PreviewCardActionButton
import com.wanbaohe.core.ui.widget.card.PreviewCardTag
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.domain.TextCardProjectSummary
import com.wanbaohe.textcard.presentation.screenLogic.TextCardComponent
import java.text.DateFormat
import java.util.Date

@Composable
fun RecentProjectsSheet(
    visible: Boolean,
    component: TextCardComponent,
    onDismiss: () -> Unit,
) {
    val projects by component.projects.collectAsState()
    var renameProject by remember { mutableStateOf<TextCardProjectSummary?>(null) }
    var deleteProject by remember { mutableStateOf<TextCardProjectSummary?>(null) }
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { onDismiss() },
        title = stringResource(R.string.textcard_recent_projects),
    ) {
        val dateFormat = remember {
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(16.dp),
        ) {
            items(
                items = projects,
                key = { it.id },
                contentType = { "project" },
            ) { project ->
                var menuExpanded by remember(project.id) { mutableStateOf(false) }
                Box {
                    PreviewCard(
                        title = project.name,
                        meta = dateFormat.format(Date(project.updatedAt)),
                        onClick = {
                            onDismiss()
                            component.openProject(project.id)
                        },
                        dense = true,
                        titleLines = 2,
                        modifier = Modifier.width(148.dp),
                        preview = {
                            Picture(
                                model = project.thumbnailPath,
                                contentDescription = project.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.matchParentSize(),
                            )
                        },
                        overlay = {
                            if (project.pageCount > 0) {
                                PreviewCardTag(
                                    text = stringResource(
                                        R.string.textcard_page_count,
                                        project.pageCount,
                                    ),
                                    dense = true,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp),
                                )
                            }
                            PreviewCardActionButton(
                                label = stringResource(R.string.textcard_more_actions),
                                onClick = { menuExpanded = true },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(28.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        },
                    )
                    EnhancedDropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.textcard_export_again)) },
                            onClick = {
                                menuExpanded = false
                                onDismiss()
                                component.openProject(project.id, openExport = true)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.textcard_duplicate_project)) },
                            onClick = {
                                menuExpanded = false
                                component.duplicateProject(project.id)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.textcard_rename_project)) },
                            onClick = {
                                menuExpanded = false
                                renameProject = project
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.textcard_delete_project)) },
                            onClick = {
                                menuExpanded = false
                                deleteProject = project
                            },
                        )
                    }
                }
            }
        }
    }

    renameProject?.let { project ->
        val nameState = remember(project.id) { TextFieldState(project.name) }
        val name = nameState.text.toString().trim()
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { renameProject = null },
            title = { Text(stringResource(R.string.textcard_rename_project)) },
            text = {
                BasicTextField(
                    state = nameState,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onPrimaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassBackground(style = GlassStyle.Thin, shape = ShapeDefaults.default)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            },
            confirmButton = {
                ConfirmButton(
                    enabled = name.isNotEmpty(),
                    onClick = {
                        component.renameProject(project.id, name)
                        renameProject = null
                    },
                )
            },
            dismissButton = { CancelButton(onClick = { renameProject = null }) },
        )
    }
    deleteProject?.let { project ->
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { deleteProject = null },
            title = { Text(stringResource(R.string.textcard_delete_project)) },
            text = {
                Text(stringResource(R.string.textcard_delete_project_hint, project.name))
            },
            confirmButton = {
                ConfirmButton(
                    text = stringResource(com.t8rin.imagetoolbox.core.resources.R.string.delete),
                    onClick = {
                        component.deleteProject(project.id)
                        deleteProject = null
                    },
                )
            },
            dismissButton = { CancelButton(onClick = { deleteProject = null }) },
        )
    }
}
