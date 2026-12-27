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

package com.wanbaohe.core.ui.widget.avatar

import android.graphics.RectF
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.wanbaohe.core.resources.illustration.AvatarPreset
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface

@Immutable
data class AvatarStyle(
    val container: Color,
    val ink: Color,
    val facesEnd: Boolean = true,
)

@Composable
fun PresetAvatar(
    preset: AvatarPreset,
    modifier: Modifier = Modifier,
    style: AvatarStyle = AvatarStyle(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer),
) {
    val facesRight = style.facesEnd == (LocalLayoutDirection.current == LayoutDirection.Ltr)
    val art = remember(preset, style, facesRight) {
        preset.illustration(style.container.toArgb(), style.ink.toArgb(), facesRight, opening = style.facesEnd)
    }
    Spacer(modifier.size(56.dp).drawWithCache {
        val bounds = RectF(0f, 0f, size.width, size.height)
        onDrawBehind { drawIntoCanvas { art.draw(it.nativeCanvas, bounds) } }
    })
}

@Composable
fun PresetAvatarPicker(
    selected: AvatarPreset?,
    onSelect: (AvatarPreset) -> Unit,
    modifier: Modifier = Modifier,
    style: AvatarStyle = AvatarStyle(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer),
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        // Divide in pixels to avoid rounding the last item onto a new line.
        val size = with(LocalDensity.current) {
            (constraints.maxWidth / AvatarPreset.entries.size).toDp().coerceIn(48.dp, 72.dp)
        }
        FlexBox(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.Center)
            },
        ) {
            AvatarPreset.entries.forEach { preset ->
                val label = stringResource(when (preset) {
                    AvatarPreset.Dialogue -> R.string.avatar_preset_dialogue
                    AvatarPreset.Cat -> R.string.avatar_preset_cat
                    AvatarPreset.Robot -> R.string.avatar_preset_robot
                    AvatarPreset.Planet -> R.string.avatar_preset_planet
                    AvatarPreset.Sprout -> R.string.avatar_preset_sprout
                })
                val active = preset == selected
                val shape = MaterialTheme.shapes.large
                Box(
                    Modifier.size(size).clip(shape)
                        .selectable(selected = active, role = Role.RadioButton) { onSelect(preset) }
                        .semantics { contentDescription = label },
                ) {
                    if (active) {
                        GlassSurface(
                            Modifier.matchParentSize(), color = style.container,
                            style = GlassStyle.Thick, borderWidth = 0.dp, shape = shape,
                        ) {}
                    }
                    PresetAvatar(preset, Modifier.fillMaxSize().padding(5.dp), style)
                    if (active) {
                        Icon(
                            Icons.Outlined.LineCheckCircleOutline, null,
                            Modifier.align(Alignment.BottomEnd).padding(3.dp).size(16.dp),
                            tint = style.ink,
                        )
                    }
                }
            }
        }
    }
}
