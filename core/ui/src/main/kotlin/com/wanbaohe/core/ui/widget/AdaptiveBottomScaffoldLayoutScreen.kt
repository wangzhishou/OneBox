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

package com.wanbaohe.core.ui.widget

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.BottomSheetScaffoldState
import androidx.compose.material3.Icon
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.animation.fancySlideTransition
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.utils.provider.LocalScreenSize
import com.wanbaohe.core.ui.utils.provider.ProvideContainerDefaults
import com.wanbaohe.core.ui.widget.dialogs.ExitBackHandler
import com.wanbaohe.core.ui.widget.enhanced.EnhancedBottomSheetDefaults
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTopAppBar
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTopAppBarDefaults
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTopAppBarType
import com.wanbaohe.core.ui.widget.modifier.clearFocusOnTap
import com.wanbaohe.core.ui.widget.modifier.container
import com.wanbaohe.core.ui.widget.modifier.onSwipeDown
import kotlinx.coroutines.launch
import com.t8rin.imagetoolbox.core.resources.icons.ArrowBack
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft

@Composable
fun AdaptiveBottomScaffoldLayoutScreen(
    title: @Composable () -> Unit,
    onGoBack: () -> Unit,
    shouldDisableBackHandler: Boolean,
    actions: @Composable RowScope.(BottomSheetScaffoldState) -> Unit,
    modifier: Modifier = Modifier,
    topAppBarPersistentActions: @Composable RowScope.(BottomSheetScaffoldState) -> Unit = {},
    mainContent: @Composable () -> Unit,
    mainContentWeight: Float = 0.5f,
    controls: @Composable ColumnScope.(BottomSheetScaffoldState) -> Unit,
    buttons: @Composable (actions: @Composable RowScope.() -> Unit) -> Unit,
    noDataControls: @Composable () -> Unit = {},
    canShowScreenData: Boolean,
    showActionsInTopAppBar: Boolean = true,
    autoClearFocus: Boolean = true,
    enableNoDataScroll: Boolean = true
) {
    val isPortrait by isPortraitOrientationAsState()
    val screenWidthPx = LocalScreenSize.current.widthPx

    val settingsState = LocalSettingsState.current

    val scaffoldState = rememberBottomSheetScaffoldState(
        bottomSheetState = rememberStandardBottomSheetState(
            confirmValueChange = {
                when (it) {
                    SheetValue.Hidden -> false
                    else -> true
                }
            }
        )
    )

    val focus = LocalFocusManager.current

    LaunchedEffect(scaffoldState.bottomSheetState.currentValue) {
        if (scaffoldState.bottomSheetState.currentValue != SheetValue.Expanded) {
            focus.clearFocus()
        }
    }

    val content: @Composable (PaddingValues) -> Unit = { paddingValues ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val isGlassActive = settingsState.isGlassAlphaEnabled
                val resolvedTopBarColors = if (isGlassActive) {
                    EnhancedTopAppBarDefaults.colors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    )
                } else EnhancedTopAppBarDefaults.colors()

                EnhancedTopAppBar(
                    type = EnhancedTopAppBarType.Center,
                    colors = resolvedTopBarColors,
                    drawHorizontalStroke = !isGlassActive,
                    title = title,
                    navigationIcon = {
                        EnhancedIconButton(
                            onClick = onGoBack
                        ) {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronLeft,
                                contentDescription = stringResource(R.string.exit)
                            )
                        }
                    },
                    actions = {
                        if (!isPortrait && canShowScreenData && showActionsInTopAppBar) actions(
                            scaffoldState
                        )
                        topAppBarPersistentActions(scaffoldState)
                    },
                )

                AnimatedContent(
                    targetState = canShowScreenData,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    transitionSpec = {
                        fancySlideTransition(
                            isForward = targetState,
                            screenWidthPx = screenWidthPx
                        )
                    }
                ) { canShowScreenData ->
                    if (canShowScreenData) {
                        if (isPortrait) {
                            mainContent()
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .zIndex(-100f)
                                        .container(shape = RectangleShape, resultPadding = 0.dp)
                                        .weight(0.8f)
                                ) {
                                    mainContent()
                                }
                                val scrollState = rememberScrollState()
                                Column(
                                    Modifier
                                        .weight(mainContentWeight)
                                        .verticalScroll(scrollState)
                                ) {
                                    controls(scaffoldState)
                                }
                                buttons {
                                    actions(scaffoldState)
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .then(
                                    if (enableNoDataScroll) {
                                        val scrollState = rememberScrollState()
                                        Modifier
                                            .fillMaxSize()
                                            .verticalScroll(scrollState)
                                            .padding(
                                                bottom = 88.dp,
                                                top = 20.dp,
                                                start = 20.dp,
                                                end = 20.dp
                                            )
                                            .windowInsetsPadding(
                                                WindowInsets.navigationBars.union(
                                                    WindowInsets.displayCutout.only(
                                                        WindowInsetsSides.Horizontal
                                                    )
                                                )
                                            )
                                    } else Modifier
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            noDataControls()
                        }
                    }
                }
            }

            if (!canShowScreenData) {
                Box(
                    modifier = Modifier.align(settingsState.fabAlignment)
                ) {
                    buttons {
                        actions(scaffoldState)
                    }
                }
            }
        }
    }

    // 这一层**不能**铺不透明底色: 底层是全局 MeshGradientBackground(自定义背景图 / 渐变 /
    // surface 色), BaseScreen 系页面都是直接透出它, 所以标题栏(surface)与页面同色。
    // 此前非玻璃态铺 `colorScheme.background`, 底色与 surface 一深一浅的配色下(如动态取色
    // 或自定义主题)标题栏与页面会出现一条明显的分界线, 整页比其它页面暗一档。
    // 一律透出底层, 两种状态都与 BaseScreen 对齐。
    Box(
        modifier = modifier.clearFocusOnTap(autoClearFocus)
    ) {
        AnimatedContent(
            targetState = isPortrait && canShowScreenData,
            transitionSpec = {
                fancySlideTransition(
                    isForward = targetState,
                    screenWidthPx = screenWidthPx
                )
            },
            modifier = Modifier.fillMaxSize()
        ) { useScaffold ->
            if (useScaffold) {
                val screenHeight = LocalScreenSize.current.height
                val sheetSwipeEnabled =
                    scaffoldState.bottomSheetState.currentValue == SheetValue.PartiallyExpanded
                            && !scaffoldState.bottomSheetState.isAnimationRunning

                BottomSheetScaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    sheetContainerColor = EnhancedBottomSheetDefaults.contentContainerColor,
                    scaffoldState = scaffoldState,
                    sheetPeekHeight = 80.dp + WindowInsets.navigationBars.asPaddingValues()
                        .calculateBottomPadding(),
                    sheetDragHandle = null,
                    sheetShape = RectangleShape,
                    sheetSwipeEnabled = sheetSwipeEnabled,
                    sheetContent = {
                        Column(
                            Modifier
                                .heightIn(max = screenHeight * 0.7f)
                                .clearFocusOnTap()
                        ) {
                            val scope = rememberCoroutineScope()
                            Box(
                                modifier = Modifier.onSwipeDown(!sheetSwipeEnabled) {
                                    scope.launch {
                                        scaffoldState.bottomSheetState.partialExpand()
                                    }
                                }
                            ) {
                                buttons {
                                    actions(scaffoldState)
                                }
                            }
                            ProvideContainerDefaults(
                                color = EnhancedBottomSheetDefaults.contentContainerColor
                            ) {
                                val scrollState = rememberScrollState()
                                Column(Modifier.verticalScroll(scrollState)) {
                                    controls(scaffoldState)
                                }
                            }
                        }
                    },
                    content = content
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize()
                ) {
                    content(PaddingValues())
                }
            }
        }
    }

    ExitBackHandler(
        enabled = !shouldDisableBackHandler,
        onBack = onGoBack
    )
}