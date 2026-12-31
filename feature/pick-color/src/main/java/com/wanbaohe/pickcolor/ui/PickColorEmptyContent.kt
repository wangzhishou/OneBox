/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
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

package com.wanbaohe.pickcolor.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.model.color.ColorPickHistoryEntry
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoLibrary
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.toHex
import com.wanbaohe.core.ui.widget.color_picker.AddToPaletteSheet
import com.wanbaohe.core.ui.widget.color_picker.LargeColorBlock
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.pickcolor.study.StudyEditor

@Composable
internal fun PickColorEmptyContent(
    example: StudyEditor?,
    showStudy: Boolean,
    recentColors: List<ColorPickHistoryEntry>,
    onExample: () -> Unit,
    onPickImage: () -> Unit,
    onTakePhoto: () -> Unit,
    onShowHistory: () -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    var actionEntry by remember { mutableStateOf<ColorPickHistoryEntry?>(null) }
    var paletteTargetArgb by remember { mutableStateOf<Int?>(null) }
    val margin = AppTheme.dimens.pageHorizontal
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = margin)) {
        val wide = maxWidth >= 720.dp && maxWidth > maxHeight
        val actionsHeight = if (recentColors.isEmpty()) 116.dp else 268.dp
        val previewHeight = (maxHeight - actionsHeight).coerceIn(270.dp, 640.dp)
        val controls: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        justifyContent(FlexJustifyContent.End)
                        columnGap(12.dp)
                        rowGap(8.dp)
                    }
                ) {
                    GlassTonalButton(
                        onClick = onTakePhoto,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        borderWidth = 0.dp
                    ) {
                        Icon(Icons.Outlined.LineCameraAlt, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.take_photo))
                    }
                    GlassTonalButton(
                        onClick = onPickImage,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        borderWidth = 0.dp
                    ) {
                        Icon(Icons.Outlined.LinePhotoLibrary, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.pick_image_alt))
                    }
                }
                if (recentColors.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.recently_picked), Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.show_all),
                            Modifier.clickable(onClick = onShowHistory).padding(vertical = 14.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.labelLarge)
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = .5f, behindFraction = .3f) },
                    ) {
                        items(recentColors, key = { it.argb }, contentType = { "color" }) { entry ->
                            val color = Color(entry.argb)
                            LargeColorBlock(
                                color = color,
                                onClick = { Clipboard.copy(color.toHex(), R.string.color_copied) },
                                onLongClick = { actionEntry = entry },
                                primaryText = color.toHex(),
                                modifier = Modifier.width(128.dp).heightIn(min = 80.dp)
                            )
                        }
                    }
                }
            }
        }
        val preview: @Composable (Modifier) -> Unit = { modifier ->
            if (example != null && example.study.samples.isNotEmpty()) {
                val label = stringResource(if (showStudy) CoreR.string.color_study_tab else R.string.pick_color_tab_pick)
                val target = modifier.clickable(onClickLabel = label, onClick = onExample)
                if (showStudy) {
                    StudyStage(editor = example, interactive = false, modifier = target)
                } else {
                    Image(
                        bitmap = remember(example) { example.source.image.asImageBitmap() },
                        contentDescription = label,
                        modifier = target,
                    )
                }
            }
        }
        if (wide) {
            Row(
                Modifier.align(Alignment.Center).widthIn(max = 920.dp).fillMaxSize().padding(vertical = 16.dp),
                Arrangement.spacedBy(24.dp), Alignment.CenterVertically
            ) {
                preview(Modifier.weight(1f).fillMaxHeight())
                Box(Modifier.width(if (recentColors.isEmpty()) 268.dp else 340.dp)
                    .verticalScroll(rememberScrollState())) { controls() }
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                preview(Modifier.widthIn(max = 440.dp).fillMaxWidth().height(previewHeight))
                Box(Modifier.widthIn(max = 480.dp).fillMaxWidth()) { controls() }
            }
        }
    }

    actionEntry?.let { entry ->
        PickColorHistoryActionsSheet(
            entry = entry,
            showUseColor = false,
            onDismiss = { actionEntry = null },
            onSelect = { actionEntry = null },
            onCopy = {
                actionEntry = null
                Clipboard.copy(
                    text = Color(entry.argb).toHex(),
                    message = R.string.color_copied
                )
            },
            onToggleFavorite = {
                actionEntry = null
                onToggleFavorite(entry.argb)
            },
            onAddToPalette = {
                actionEntry = null
                paletteTargetArgb = entry.argb
            },
            onDelete = {
                actionEntry = null
                onRemove(entry.argb)
            }
        )
    }

    paletteTargetArgb?.let { argb ->
        AddToPaletteSheet(
            color = Color(argb),
            visible = true,
            onDismiss = { paletteTargetArgb = null }
        )
    }
}
