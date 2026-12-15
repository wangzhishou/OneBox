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

package com.shifenmiao.online.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.database.item.entity.Category
import com.shifenmiao.database.item.entity.toModel
import com.shifenmiao.model.item.ItemDataUiState
import com.shifenmiao.model.reorderable.ReorderableType
import com.shifenmiao.online.component.CreateHtmlComponent
import com.shifenmiao.online.component.CreateHtmlUiState
import com.shifenmiao.online.component.CreateNoteComponent
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import kotlinx.coroutines.flow.StateFlow
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.Check

private val EditorCategoryChipShape = ThemeCorners(16.dp)
private val EditorCategoryChipPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)

@Composable
private fun EditorCategoryChipLabel(
    text: String,
    selected: Boolean = false,
) {
    Text(
        text = text,
        style = if (selected) {
            MaterialTheme.typography.labelMediumEmphasized
        } else {
            MaterialTheme.typography.labelMedium
        }
    )
}

@Composable
private fun editorCategoryChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
)

// ===================== CategorySelection for CreateNoteComponent =====================

@Composable
fun NoteCategorySelection(
    modifier: Modifier = Modifier.padding(horizontal = AppTheme.dimens.pageHorizontal),
    createNoteComponent: CreateNoteComponent,
    uiState: ItemDataUiState
) {
    val categoriesState = createNoteComponent.categories.collectAsState()
    val onNavigator = LocalOnNavigate.current
    val listState = rememberLazyListState()
    val selectedCategoryIds = uiState.selectedCategories.map { it.id }.toSet()
    val chipColors = editorCategoryChipColors()

    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        state = listState
    ) {
        item(key = "manage_category", contentType = "manage_chip") {
            GlassFilterChip(
                selected = false,
                onClick = {
                    onNavigator(Screen.Reorderable(type = createNoteComponent.reorderableType))
                },
                leadingIcon = {
                    Icon(
                        modifier = Modifier.size(16.dp),
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettings,
                        contentDescription = null
                    )
                },
                label = {
                    EditorCategoryChipLabel(text = stringResource(R.string.manage))
                },
                shape = EditorCategoryChipShape,
                contentPadding = EditorCategoryChipPadding,
                glassContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                glassBorderWidth = 0.dp,
                colors = chipColors,
                border = null
            )
        }
        items(
            items = categoriesState.value,
            key = { it.id },
            contentType = { "category_chip" },
        ) { category ->
            val isSelected = category.id in selectedCategoryIds
            GlassFilterChip(
                selected = isSelected,
                onClick = {
                    val updatedCategories = if (isSelected) {
                        uiState.selectedCategories.filterNot { it.id == category.id }
                    } else {
                        uiState.selectedCategories + category.toModel()
                    }
                    createNoteComponent.saveCategories(updatedCategories.toList())
                },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            modifier = Modifier.size(16.dp),
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                            contentDescription = null
                        )
                    }
                } else null,
                label = {
                    EditorCategoryChipLabel(text = category.name, selected = isSelected)
                },
                shape = EditorCategoryChipShape,
                contentPadding = EditorCategoryChipPadding,
                glassContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                glassBorderWidth = 0.dp,
                colors = chipColors,
                border = null
            )
        }
    }
}

// ===================== CategorySelection for CreateHtmlComponent =====================

@Composable
fun HtmlCategorySelection(
    modifier: Modifier = Modifier,
    createHtmlComponent: CreateHtmlComponent,
    uiState: CreateHtmlUiState
) {
    DraftCategorySelection(
        modifier = modifier,
        categories = createHtmlComponent.categories,
        selectedCategories = uiState.selectedCategories,
        reorderableType = createHtmlComponent.reorderableType,
        onSaveCategories = { createHtmlComponent.saveCategories(it) },
    )
}

// ===================== Unified category selection: chips + trailing "manage" chip =====================

@Composable
fun DraftCategorySelection(
    modifier: Modifier = Modifier,
    categories: StateFlow<List<Category>>,
    selectedCategories: Set<Category>,
    reorderableType: ReorderableType,
    onSaveCategories: (List<Category>) -> Unit,
) {
    val categoriesState = categories.collectAsState()
    val onNavigator = LocalOnNavigate.current
    val listState = rememberLazyListState()
    val chipColors = editorCategoryChipColors()

    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        state = listState,
    ) {
        items(
            items = categoriesState.value,
            key = { it.id },
            contentType = { "category_chip" },
        ) { category ->
            val isSelected = selectedCategories.contains(category)
            GlassFilterChip(
                selected = isSelected,
                onClick = {
                    val updatedCategories = if (isSelected) {
                        selectedCategories - category
                    } else {
                        selectedCategories + category
                    }
                    onSaveCategories(updatedCategories.toList())
                },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            modifier = Modifier.size(16.dp),
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                            contentDescription = null,
                        )
                    }
                } else null,
                label = {
                    EditorCategoryChipLabel(text = category.name, selected = isSelected)
                },
                shape = EditorCategoryChipShape,
                contentPadding = EditorCategoryChipPadding,
                glassContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                glassBorderWidth = 0.dp,
                colors = chipColors,
                border = null,
            )
        }

        // Trailing "manage" chip — navigates to category management
        item(key = "add_category", contentType = "manage_chip") {
            GlassFilterChip(
                selected = false,
                onClick = {
                    onNavigator(Screen.Reorderable(type = reorderableType))
                },
                leadingIcon = {
                    Icon(
                        modifier = Modifier.size(16.dp),
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettings,
                        contentDescription = null,
                    )
                },
                label = {
                    EditorCategoryChipLabel(text = stringResource(R.string.creation_meta_add_category))
                },
                shape = EditorCategoryChipShape,
                contentPadding = EditorCategoryChipPadding,
                glassContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                glassBorderWidth = 0.dp,
                colors = chipColors,
                border = null,
            )
        }
    }
}

@Composable
fun ItemTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
) {
    OneBoxOutlinedTextField(
        state = state,
        modifier = modifier.fillMaxWidth(),
        label = label,
        lineLimits = lineLimits,
        trailingIcon = trailingIcon,
        leadingIcon = leadingIcon,
        supportingText = supportingText,
        isError = isError,
        placeholder = placeholder,
    )
}

@Deprecated("请优先迁移到基于 TextFieldState 的 ItemTextField 重载")
@Composable
fun ItemTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 10,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
) {
    OneBoxOutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = label,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines.coerceAtMost(20),
        trailingIcon = trailingIcon,
        leadingIcon = leadingIcon,
        supportingText = supportingText,
        isError = isError,
        placeholder = placeholder
    )
}
