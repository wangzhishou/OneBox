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
 */

package com.wanbaohe.textstudio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompareArrows
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPasteGo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDataObject
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineManageSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScan
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSort
import com.wanbaohe.core.text.codec.SniffedTextKind
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.textstudio.component.TextStudioComponent
import com.wanbaohe.textstudio.component.TextStudioTab

@Composable
fun TextStudioScreen(component: TextStudioComponent) {
    val state by component.uiState.collectAsStateWithLifecycle()
    val holder = rememberSaveableStateHolder()

    val navItems = listOf(
        BottomNavItem(
            id = TextStudioTab.FORMAT.key,
            label = stringResource(R.string.text_studio_tab_format),
            icon = Icons.Outlined.LineDataObject,
        ),
        BottomNavItem(
            id = TextStudioTab.PARSE.key,
            label = stringResource(R.string.text_studio_tab_parse),
            icon = Icons.Outlined.LineKey,
        ),
        BottomNavItem(
            id = TextStudioTab.REGEX.key,
            label = stringResource(R.string.text_studio_tab_regex),
            icon = Icons.Outlined.LineManageSearch,
        ),
        BottomNavItem(
            id = TextStudioTab.BATCH.key,
            label = stringResource(R.string.text_studio_tab_batch),
            icon = Icons.Outlined.LineSort,
        ),
        BottomNavItem(
            id = TextStudioTab.DIFF.key,
            label = stringResource(R.string.text_studio_tab_diff),
            icon = Icons.Outlined.LineCompareArrows,
        ),
    )

    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    val bottomBarInset = remember(bottomBarHeightPx) {
        WindowInsets(bottom = bottomBarHeightPx)
    }

    BaseScreen(
        title = stringResource(R.string.text_studio_title),
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        actions = {
            GlassIconButton(onClick = component::inspectClipboard) {
                Icon(
                    imageVector = Icons.Outlined.LineScan,
                    contentDescription = stringResource(R.string.text_studio_paste_and_parse),
                )
            }
        },
        // 底栏固定叠加在底部：键盘弹出时自然被键盘盖住，内容区用 max(底栏高度, 键盘高度) 随动，
        // 避免底栏显隐动画与 imePadding 互相抢高度产生回弹或空白。
        foreground = {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onSizeChanged { bottomBarHeightPx = it.height },
            ) {
                BottomNavigationBar(
                    items = navItems,
                    selectedItemId = state.activeTab.key,
                    onItemClick = { component.selectTab(TextStudioTab.fromKey(it.id)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.ime.union(bottomBarInset)),
        ) {
            if (state.sniffedKind != SniffedTextKind.NONE) {
                ClipboardSniffBar(
                    kind = state.sniffedKind,
                    onApply = component::applySniffedClipboard,
                    onDismiss = component::dismissSniffBanner,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            holder.SaveableStateProvider(state.activeTab.key) {
                when (state.activeTab) {
                    TextStudioTab.DIFF -> DiffTabContent(
                        component = component,
                        state = state,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )

                    else -> Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        when (state.activeTab) {
                            TextStudioTab.FORMAT -> FormatTabContent(component, state)
                            TextStudioTab.PARSE -> ParseTabContent(component, state)
                            TextStudioTab.REGEX -> RegexTabContent(component)
                            TextStudioTab.BATCH -> BatchTabContent(component)
                            TextStudioTab.DIFF -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipboardSniffBar(
    kind: SniffedTextKind,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val labelRes = when (kind) {
        SniffedTextKind.JSON -> R.string.text_studio_sniff_json
        SniffedTextKind.JWT -> R.string.text_studio_sniff_jwt
        SniffedTextKind.TIMESTAMP -> R.string.text_studio_sniff_timestamp
        SniffedTextKind.URL -> R.string.text_studio_sniff_url
        SniffedTextKind.NONE -> return
    }
    GlassSurface(
        style = GlassStyle.Regular,
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = ThemeCorners(14.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            GlassTonalButton(onClick = onApply) {
                StudioButtonContent(
                    icon = Icons.Outlined.LineContentPasteGo,
                    label = stringResource(R.string.text_studio_paste_and_parse),
                )
            }
            GlassIconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineClose,
                    contentDescription = stringResource(R.string.clear),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
