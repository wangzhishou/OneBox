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

package com.wanbaohe.app.hub.favorites

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.model.HomeTabKey
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.wanbaohe.app.hub.HubHostMode
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTopAppBarType
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners

/**
 * 「我的收藏」独立可扩展页面（个人中心 Bento 资产卡 / DeepLink `onebox://screen/favorites` 入口）。
 */
@Composable
fun FavoritesScreen(
    component: FavoritesHubComponent,
    onGoBack: () -> Unit,
) {
    val state by component.uiState.collectAsState()
    val onNavigate = LocalOnNavigate.current
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    val searchState = rememberTextFieldState()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(searchState.text) {
        component.updateSearchQuery(searchState.text.toString())
    }
    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            runCatching { focusRequester.requestFocus() }
        } else if (searchState.text.isNotEmpty()) {
            searchState.edit { replace(0, length, "") }
        }
    }

    BaseScreen(
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(CoreR.string.my_favorites_title),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (state.totalFavoritedCount > 0) {
                    GlassSurface(
                        shape = ThemeCorners(50),
                        style = GlassStyle.Medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        borderWidth = 0.dp,
                    ) {
                        Text(
                            text = state.totalFavoritedCount.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        },
        type = EnhancedTopAppBarType.Center,
        onGoBack = onGoBack,
        isShowDefaultActions = false,
        supportGlassEffect = true,
        consumeImeInsets = true,
        actions = {
            GlassIconButton(
                onClick = { searchExpanded = !searchExpanded },
            ) {
                Icon(
                    imageVector = if (searchExpanded) Icons.Outlined.LineClose else Icons.Outlined.LineSearch,
                    contentDescription = stringResource(CoreR.string.search),
                    modifier = Modifier.size(20.dp),
                )
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = searchExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                HubInlineSearchCapsule(
                    textState = searchState,
                    placeholder = stringResource(CoreR.string.hub_favorites_search_hint),
                    focusRequester = focusRequester,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 6.dp),
                )
            }

            FavoritesHubContent(
                component = component,
                hostMode = HubHostMode.STANDALONE_SCREEN,
                onExploreTools = { onNavigate(Screen.NewApp(HomeTabKey.APP)) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun HubInlineSearchCapsule(
    textState: androidx.compose.foundation.text.input.TextFieldState,
    placeholder: String,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    GlassSurface(
        modifier = modifier.height(44.dp),
        shape = ThemeCorners(22.dp),
        style = GlassStyle.Medium,
        color = scheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineSearch,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = scheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (textState.text.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    state = textState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                    cursorBrush = SolidColor(scheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }
            if (textState.text.isNotEmpty()) {
                GlassIconButton(
                    onClick = { textState.edit { replace(0, length, "") } },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineClear,
                        contentDescription = stringResource(CoreR.string.clear),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
