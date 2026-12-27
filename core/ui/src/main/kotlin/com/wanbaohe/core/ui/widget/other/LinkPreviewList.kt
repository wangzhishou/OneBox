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

package com.wanbaohe.core.ui.widget.other

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.helper.LinkPreview
import com.wanbaohe.core.ui.utils.helper.LinkUtils
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.container
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.text.TitleItem
import kotlinx.coroutines.delay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLink

@Composable
fun LinkPreviewList(
    text: String,
    externalLinks: List<String>? = null,
    modifier: Modifier
) {
    val settingsState = LocalSettingsState.current
    if (!settingsState.isLinkPreviewEnabled) return

    var isLoading by rememberSaveable {
        mutableStateOf(false)
    }
    var linkPreviewList by remember {
        mutableStateOf(emptyList<LinkPreview>())
    }
    var expanded by rememberSaveable { mutableStateOf(true) }
    val rotation by animateFloatAsState(if (expanded) 180f else 0f)

    LaunchedEffect(text, externalLinks) {
        delay(
            if (linkPreviewList.isNotEmpty() && text.isNotEmpty()) 1000
            else 0
        )
        isLoading = true
        linkPreviewList = emptyList()
        (LinkUtils.parseLinks(text) + externalLinks.orEmpty()).forEachIndexed { index, link ->
            linkPreviewList += LinkPreview(
                link = link,
                onLoaded = { preview ->
                    linkPreviewList = linkPreviewList.toMutableList().apply { set(index, preview) }
                }
            )
        }
        isLoading = false
    }

    val links = remember(expanded, linkPreviewList) {
        if (linkPreviewList.size > 3 && expanded) {
            linkPreviewList
        } else linkPreviewList.take(3)
    }

    AnimatedVisibility(
        modifier = Modifier.fillMaxWidth(),
        visible = !isLoading && linkPreviewList.isNotEmpty()
    ) {
        Column(
            modifier = Modifier
                .then(modifier)
                .container(
                    shape = ShapeDefaults.large,
                    resultPadding = 0.dp
                )
                .padding(8.dp)
        ) {
            Column {
                TitleItem(
                    text = stringResource(R.string.links),
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLink,
                    modifier = Modifier.padding(8.dp),
                    endContent = {
                        AnimatedVisibility(
                            visible = linkPreviewList.size > 3,
                            modifier = Modifier.size(32.dp)
                        ) {
                            EnhancedIconButton(
                                onClick = { expanded = !expanded }
                            ) {
                                Icon(
                                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandMore,
                                    contentDescription = stringResource(com.shifenmiao.core.R.string.expand),
                                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize).rotate(rotation)
                                )
                            }
                        }
                    }
                )
                Spacer(modifier = Modifier.padding(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    links.forEachIndexed { index, link ->
                        LinkPreviewCard(
                            linkPreview = link,
                            shape = ShapeDefaults.byIndex(
                                index = index,
                                size = links.size
                            )
                        )
                    }
                }
            }
        }
    }
}