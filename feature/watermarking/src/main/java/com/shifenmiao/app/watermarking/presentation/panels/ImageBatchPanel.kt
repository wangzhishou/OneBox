/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.shifenmiao.app.watermarking.presentation.panels

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults

private val THUMB_SIZE = 72.dp

/**
 * 批量图片非模态小面板：单行横滚缩略图，选中态改用扁平 primaryContainer 衬底（无描边），
 * 顶部右侧提供「添加」快捷入口。
 */
@Composable
fun ImageBatchPanel(
    uris: List<Uri>,
    selectedUri: Uri,
    onSelect: (Uri) -> Unit,
    onRemove: (Uri) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumbShape = ShapeDefaults.default
    val batchLabel = stringResource(R.string.watermark_batch)
    val tabs = remember(batchLabel) {
        listOf(EditorPanelTab(id = "images", label = batchLabel))
    }

    EditorPagedPanel(
        tabs = tabs,
        userScrollEnabled = false,
        modifier = modifier,
        trailingHeaderContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(ShapeDefaults.small)
                    .glassBackground(
                        style = GlassStyle.Thin,
                        shape = ShapeDefaults.small,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    )
                    .clickable(onClick = onAdd)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineAddCircleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.add),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                )
            }
        },
    ) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp),
        ) {
            items(
                items = uris,
                key = Uri::toString,
                contentType = { "batch_image_thumb" },
            ) { uri ->
                val isSelected = uri == selectedUri
                Box(
                    modifier = Modifier
                        .size(THUMB_SIZE)
                        .clip(thumbShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent
                        )
                        .clickable { onSelect(uri) }
                        .padding(if (isSelected) 3.dp else 0.dp),
                ) {
                    Picture(
                        model = uri,
                        contentDescription = null,
                        modifier = Modifier
                            .matchParentSize()
                            .clip(thumbShape),
                        contentScale = ContentScale.Crop,
                        shape = thumbShape,
                        showTransparencyChecker = false,
                        shimmerEnabled = false,
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                            .size(22.dp)
                            .clip(ShapeDefaults.circle)
                            .glassBackground(
                                style = GlassStyle.Regular,
                                shape = ShapeDefaults.circle,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                            )
                            .clickable { onRemove(uri) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineClose,
                            contentDescription = stringResource(R.string.delete),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}
