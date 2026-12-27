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

package com.wanbaohe.core.ui.widget.controls.selection


import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyHorizontalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNewLabel
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.modifier.fadingEdges
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import kotlinx.coroutines.delay

@Composable
fun <T : Any> DataMultipleSelector(
    value: List<T>,
    onValueChange: (List<T>) -> Unit,
    entries: List<T>,
    title: String,
    titleIcon: ImageVector?,
    itemContentText: @Composable (T) -> String,
    spanCount: Int = 2,
    modifier: Modifier = Modifier,
    badgeContent: (@Composable RowScope.() -> Unit)? = null,
    shape: Shape = OneBoxDesignSystem.chipShape,
    color: Color = MaterialTheme.colorScheme.surface,
    selectedItemColor: Color = MaterialTheme.colorScheme.tertiaryContainer,
    initialExpanded: Boolean = false,
    onNewItemChange: (String) -> Unit,
    onDeleteChange: (T) -> Unit = {},
    onEditItemChange: (T, String) -> Unit,
    showEdit: Boolean = true
) {
    val newSpanCount = spanCount.coerceAtLeast(1)
    var showNewItemDialog by rememberSaveable { mutableStateOf(false) }
    var showManageIcon by rememberSaveable { mutableStateOf(false) }
    var showEditItemDialog by rememberSaveable { mutableStateOf(false) }
    var editItem by remember { mutableStateOf<T?>(null) }
    var editInitialText by rememberSaveable { mutableStateOf("") }

    Column(modifier = modifier) {
        var expanded by rememberSaveable(initialExpanded, newSpanCount) {
            mutableStateOf(
                initialExpanded && newSpanCount > 1
            )
        }
        val rotation by animateFloatAsState(
            targetValue = if (expanded) 180f else 0f,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "dataMultipleSelectorExpandRotation",
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(OneBoxDesignSystem.chipShape)
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (newSpanCount > 1) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandMore,
                        contentDescription = stringResource(com.shifenmiao.core.R.string.expand),
                        modifier = Modifier
                            .size(OneBoxDesignSystem.chevronSize)
                            .rotate(rotation),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            if (showEdit) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(OneBoxDesignSystem.chipShape)
                        .clickable(role = Role.Button) { showNewItemDialog = true }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        modifier = Modifier.size(14.dp),
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNewLabel,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = stringResource(com.t8rin.imagetoolbox.core.resources.R.string.create_new),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(OneBoxDesignSystem.chipShape)
                        .clickable(role = Role.Button) { showManageIcon = !showManageIcon }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        modifier = Modifier.size(16.dp),
                        imageVector = if (showManageIcon) {
                            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose
                        } else {
                            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNote
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = if (showManageIcon) {
                            stringResource(com.t8rin.imagetoolbox.core.resources.R.string.cancel)
                        } else {
                            stringResource(com.shifenmiao.core.R.string.manage)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        val state = rememberLazyStaggeredGridState()
        LaunchedEffect(value, entries) {
            delay(300)
            val targetIndex = entries.indexOfFirst { it in value }.takeIf { it >= 0 } ?: 0
            if (state.layoutInfo.visibleItemsInfo.all { it.index != targetIndex }) {
                state.scrollToItem(targetIndex)
            }
        }

        val gridMaxHeight by animateDpAsState(
            targetValue = if (expanded) 52.dp * newSpanCount else 36.dp,
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            label = "dataMultipleSelectorGridHeight",
        )
        LazyHorizontalStaggeredGrid(
            verticalArrangement = Arrangement.spacedBy(
                space = 8.dp,
                alignment = Alignment.CenterVertically,
            ),
            state = state,
            horizontalItemSpacing = 8.dp,
            rows = StaggeredGridCells.Adaptive(32.dp),
            modifier = Modifier
                .heightIn(max = gridMaxHeight)
                .fadingEdges(
                    scrollableState = state,
                    isVertical = false,
                    spanCount = newSpanCount,
                ),
        ) {
            items(entries) { entry ->
                val selected by remember(entry, value) {
                    derivedStateOf { entry in value }
                }
                val currentText = itemContentText(entry)
                GlassFilterChip(
                    selected = selected,
                    onClick = {
                        val newValue = if (selected) {
                            value.toMutableList().apply { remove(entry) }
                        } else {
                            value.toMutableList().apply { add(entry) }
                        }
                        onValueChange(newValue)
                    },
                    label = {
                        Text(
                            text = currentText,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                    leadingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else null,
                    trailingIcon = if (showManageIcon) {
                        {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button) {
                                            editItem = entry
                                            editInitialText = currentText
                                            showEditItemDialog = true
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Edit,
                                        contentDescription = stringResource(com.t8rin.imagetoolbox.core.resources.R.string.edit),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button) {
                                            onDeleteChange(entry)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                                        contentDescription = stringResource(com.t8rin.imagetoolbox.core.resources.R.string.delete),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    } else null,
                    shape = shape,
                    glassContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    glassSelectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }
    }

    if (showNewItemDialog) {
        NewItemDialog(
            initialText = "",
            onDismiss = { showNewItemDialog = false },
            onConfirm = { newValue ->
                onNewItemChange(newValue)
                showNewItemDialog = false
            },
        )
    }
    val currentEditItem = editItem
    if (showEditItemDialog && currentEditItem != null) {
        NewItemDialog(
            initialText = editInitialText,
            onDismiss = { showEditItemDialog = false },
            onConfirm = { newValue ->
                onEditItemChange(currentEditItem, newValue)
                showEditItemDialog = false
            },
            isEdit = true,
        )
    }
}

@Composable
fun NewItemDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    initialText: String = "",
    isEdit: Boolean = false,
) {
    val textState = rememberTextFieldState(initialText = initialText)
    EnhancedAlertDialog(
        visible = true,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (isEdit) {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNote
                    } else {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNewLabel
                    },
                    contentDescription = null,
                )
                Text(
                    text = if (isEdit) {
                        stringResource(com.t8rin.imagetoolbox.core.resources.R.string.edit)
                    } else {
                        stringResource(com.t8rin.imagetoolbox.core.resources.R.string.create_new)
                    },
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
            }
        },
        text = {
            OneBoxOutlinedTextField(
                state = textState,
                modifier = Modifier.fillMaxWidth(),
                lineLimits = TextFieldLineLimits.SingleLine,
            )
        },
        confirmButton = {
            OnePrimaryButton(
                text = stringResource(com.shifenmiao.core.R.string.button_confirm),
                onClick = { onConfirm(textState.text.toString()) },
                enabled = textState.text.isNotBlank(),
            )
        },
        dismissButton = {
            OneSecondaryButton(
                text = stringResource(com.shifenmiao.core.R.string.button_cancel),
                onClick = onDismiss,
            )
        },
    )
}
