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

package com.wanbaohe.camera

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCrop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton

@Composable
internal fun PhotoConfirmScreen(
    bitmap: Bitmap,
    previewCropRatio: Float?,
    ratioLabelRes: Int?,
    outputSize: Pair<Int, Int>?,
    editingEnabled: Boolean,
    isProcessing: Boolean,
    onRetake: () -> Unit,
    onEdit: () -> Unit,
    onConfirm: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E12)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width / 2f, size.height * 0.46f),
                    radius = size.minDimension * 0.78f,
                ),
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                CameraHudIconButton(
                    icon = Icons.Outlined.LineChevronLeft,
                    contentDescription = stringResource(R.string.camera_optics_back),
                    onClick = onRetake,
                    enabled = !isProcessing,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.camera_optics_confirm_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.94f),
                        maxLines = 1,
                    )
                    Box(modifier = Modifier.height(16.dp), contentAlignment = Alignment.Center) {
                        outputSize?.let { (w, h) ->
                            Text(
                                text = "$w × $h",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.6f),
                                maxLines = 1,
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(width = 56.dp, height = 36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ratioLabelRes?.let { resId ->
                        GlassSurface(
                            shape = CircleShape,
                            style = GlassStyle.None,
                            color = CameraHudContainerColor,
                            borderWidth = 0.dp,
                        ) {
                            Text(
                                text = stringResource(resId),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                val displayRatio = previewCropRatio
                    ?: (bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat())
                val (w, h) = fitFrameSize(
                    ratio = displayRatio,
                    maxWidth = maxWidth.value,
                    maxHeight = maxHeight.value,
                )
                val radius = RoundedCornerShape(22.dp)
                Box(
                    modifier = Modifier
                        .size(w.dp, h.dp)
                        .shadow(elevation = 24.dp, shape = radius)
                        .clip(radius)
                        .background(Color.Black),
                ) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = stringResource(R.string.camera_optics_confirm_title),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(w.dp, h.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.16f), radius),
                )
            }

            ConfirmBottomActions(
                editingEnabled = editingEnabled,
                isProcessing = isProcessing,
                onRetake = onRetake,
                onEdit = onEdit,
                onConfirm = onConfirm,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            )
        }
    }
}

@Composable
private fun ConfirmBottomActions(
    editingEnabled: Boolean,
    isProcessing: Boolean,
    onRetake: () -> Unit,
    onEdit: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassTonalButton(
            onClick = onRetake,
            enabled = !isProcessing,
            modifier = Modifier
                .weight(1f)
                .height(50.dp),
            color = Color(0xFF26262E),
            contentColor = Color.White,
            style = GlassStyle.None,
            borderWidth = 0.dp,
            elevation = null,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineUndo,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.camera_optics_retake),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (editingEnabled) {
            GlassTonalButton(
                onClick = onEdit,
                enabled = !isProcessing,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                color = Color(0xFF26262E),
                contentColor = Color.White,
                style = GlassStyle.None,
                borderWidth = 0.dp,
                elevation = null,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineCrop,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.camera_optics_crop_title),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        GlassTonalButton(
            onClick = onConfirm,
            enabled = !isProcessing,
            modifier = Modifier
                .weight(if (editingEnabled) 1.3f else 1.2f)
                .height(50.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            style = GlassStyle.None,
            borderWidth = 0.dp,
            elevation = null,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.camera_optics_use_photo),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
