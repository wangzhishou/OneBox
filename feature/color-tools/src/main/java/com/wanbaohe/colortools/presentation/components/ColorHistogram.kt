/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.wanbaohe.colortools.presentation.components

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.t8rin.histogram.HistogramType
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAreaChart
import com.wanbaohe.colortools.R
import com.wanbaohe.core.ui.widget.controls.selection.ImageSelector
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.image.HistogramChart

@Composable
internal fun ColorHistogram() {
    var imageUri by rememberSaveable {
        mutableStateOf<Uri?>(null)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ImageSelector(
            value = imageUri,
            onValueChange = { imageUri = it },
            subtitle = stringResource(CoreR.string.image_for_histogram),
            shape = MaterialTheme.shapes.medium
        )
        if (imageUri == null) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                style = GlassStyle.Regular,
                borderWidth = 0.dp,
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineAreaChart,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(CoreR.string.image_for_histogram),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            HistogramSection(
                title = stringResource(R.string.color_tools_histogram_rgb),
                imageUri = imageUri,
                type = HistogramType.RGB
            )
            HistogramSection(
                title = stringResource(R.string.color_tools_histogram_brightness),
                imageUri = imageUri,
                type = HistogramType.Brightness
            )
            HistogramSection(
                title = stringResource(R.string.color_tools_histogram_camera),
                imageUri = imageUri,
                type = HistogramType.Camera
            )
        }
    }
}

@Composable
private fun HistogramSection(
    title: String,
    imageUri: Uri?,
    type: HistogramType
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            HistogramChart(
                model = imageUri,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                initialType = type,
                onSwapType = null,
                linesThickness = 1.dp,
                bordersShape = MaterialTheme.shapes.medium
            )
        }
    }
}
