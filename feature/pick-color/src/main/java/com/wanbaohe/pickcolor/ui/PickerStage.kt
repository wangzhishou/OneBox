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

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.*
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.toHex
import com.wanbaohe.core.ui.widget.color_picker.AddToPaletteSheet
import com.wanbaohe.core.ui.widget.color_picker.colorSwatchOutline
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.transparencyChecker
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.pickcolor.PickColorFromImageComponent
import net.engawapg.lib.zoomable.rememberZoomState
import net.engawapg.lib.zoomable.toggleScale
import net.engawapg.lib.zoomable.zoomable
import com.shifenmiao.core.R as CoreR

@Composable
internal fun PickerStage(
    component: PickColorFromImageComponent,
    bitmap: Bitmap,
    pan: Boolean,
    modifier: Modifier,
    onBlank: () -> Unit,
) {
    key(bitmap) {
        val zoom = rememberZoomState(maxScale = 20f)
        val image = remember { bitmap.asImageBitmap() }
        val description = stringResource(R.string.pick_color_hint_title)
        Box(
            modifier.clipToBounds().zoomable(
                zoomState = zoom,
                enableOneFingerZoom = pan,
                onDoubleTap = { if (pan) zoom.toggleScale(5f, it) },
                onTap = { if (pan) onBlank() }
            ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                Modifier.aspectRatio(bitmap.width.toFloat() / bitmap.height)
                    .then(if (bitmap.hasAlpha()) Modifier.transparencyChecker() else Modifier)
                    .semantics { contentDescription = description }
                    .then(if (pan) Modifier else Modifier.pickPixel(component))
            ) {
                drawImage(image, dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                    filterQuality = if (zoom.scale > 3f) FilterQuality.None else FilterQuality.Low)
                val position = component.pickedPosition
                if (position.isSpecified) {
                    val center = Offset(position.x * size.width, position.y * size.height)
                    val unit = 1.dp.toPx() / zoom.scale
                    drawCircle(Color.Black, 14 * unit, center, style = Stroke(5 * unit))
                    drawCircle(Color.White, 14 * unit, center, style = Stroke(3 * unit))
                    drawCircle(component.color, 13 * unit, center)
                    drawCircle(Color.Black, 2 * unit, center)
                    drawCircle(Color.White, unit, center)
                }
            }
        }
    }
}

// The zoom layer maps touches into image-local coordinates. Two fingers stay with zoomable.
private fun Modifier.pickPixel(component: PickColorFromImageComponent) = pointerInput(component) {
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        var dragging = false
        while (true) {
            val event = awaitPointerEvent()
            val touch = event.changes.singleOrNull() ?: break
            if (touch.isConsumed || touch.id != down.id) break
            if ((touch.position - down.position).getDistance() > viewConfiguration.touchSlop) dragging = true
            if (dragging || !touch.pressed) {
                touch.consume()
                component.pickPixel(touch.position.x / size.width, touch.position.y / size.height)
            }
            if (!touch.pressed) break
        }
    }
}

@Composable
internal fun PickerReadout(
    component: PickColorFromImageComponent,
    expanded: Boolean,
    onToggle: (() -> Unit)?,
) {
    val color = component.color
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            Modifier.fillMaxWidth()
                .then(if (onToggle != null) Modifier.clickable(onClick = onToggle) else Modifier)
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (color.isSpecified) {
                val argb = color.toArgb()
                val saved = component.history.any { it.argb == argb && it.isFavorite }
                val shape = MaterialTheme.shapes.medium
                Box(
                    Modifier.size(40.dp).clip(shape)
                        .then(if (color.alpha < 1f) Modifier.transparencyChecker() else Modifier)
                        .background(color).colorSwatchOutline(color, shape)
                )
                Text(
                    color.toHex(),
                    Modifier.weight(1f).padding(start = 4.dp),
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDirection = TextDirection.Ltr, fontFamily = FontFamily.Monospace
                    )
                )
                GlassIconButton(
                    onClick = {
                        component.recordColor(color)
                        Clipboard.copy(color.toHex(), R.string.color_copied)
                    },
                    showBackground = false,
                ) { Icon(Icons.Outlined.LineCopy, stringResource(R.string.copy)) }
                GlassIconButton(onClick = { component.toggleFavorite(argb) }, showBackground = false) {
                    Icon(
                        if (saved) Icons.Outlined.LineFavoriteFilled else Icons.Outlined.LineFavorite,
                        stringResource(if (saved) R.string.pick_color_unfavorite else R.string.favorite)
                    )
                }
            } else {
                Icon(Icons.Outlined.LinePickColor, null, Modifier.size(24.dp))
                Text(
                    stringResource(R.string.pick_color_hint_title),
                    Modifier.weight(1f).padding(horizontal = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (onToggle != null) {
                GlassIconButton(onClick = onToggle, showBackground = false) {
                    Icon(
                        if (expanded) Icons.Outlined.LineExpandMore else Icons.Outlined.LineExpandLess,
                        stringResource(if (expanded) CoreR.string.robot_quick_hide else CoreR.string.expand),
                        modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                    )
                }
            }
        }
    }
}

@Composable
internal fun PickerDetails(component: PickColorFromImageComponent) {
    val editor = component.editor ?: return
    val color = component.color
    var paletteColor by remember { mutableStateOf<Color?>(null) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        if (color.isSpecified) {
            val rgb = remember(color) { color.toRgbTriplet() }
            val hsl = remember(color) { color.toHslTriplet() }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr)
                    Text(stringResource(R.string.pick_color_rgb_value, rgb.red, rgb.green, rgb.blue), style = style)
                    Text(stringResource(R.string.pick_color_hsl_value, hsl.hue, hsl.saturation, hsl.lightness), style = style)
                }
                GlassIconButton(onClick = { paletteColor = color }) {
                    Icon(Icons.Outlined.LinePaletteTools, stringResource(R.string.add_to_palette))
                }
            }
        } else Text(stringResource(R.string.pick_color_hint_desc), style = MaterialTheme.typography.bodyMedium)
        PickColorImagePalette(editor.source.palette, component::updateColor)
    }
    paletteColor?.let {
        AddToPaletteSheet(color = it, visible = true, onDismiss = { paletteColor = null })
    }
}
