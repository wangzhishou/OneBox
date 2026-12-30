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

package com.wanbaohe.core.ui.widget.enhanced

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TwoRowsTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.modifier.drawHorizontalStroke

@Composable
fun EnhancedTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    windowInsets: WindowInsets = EnhancedTopAppBarDefaults.windowInsets,
    colors: TopAppBarColors = EnhancedTopAppBarDefaults.colors(),
    scrollBehavior: TopAppBarScrollBehavior? = null,
    type: EnhancedTopAppBarType = EnhancedTopAppBarType.Normal,
    drawHorizontalStroke: Boolean = true,
    isGlassActive: Boolean = false,
    collapsedTitle: (@Composable () -> Unit)? = null,
) {
    // 解析 TopAppBar 的玻璃背景 Modifier
    val topBarGlassModifier = if (isGlassActive) {
        modifier.glassBackground(
            style = GlassStyle.Transparent,
            shape = ThemeCorners(0.dp, 0.dp, 0.dp, 0.dp),
            borderWidth = 0.dp,
        )
    } else {
        modifier
    }

    val resolvedColors = if (isGlassActive) {
        colors.copy(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent
        )
    } else {
        colors
    }
    val resolvedDrawHorizontalStroke = drawHorizontalStroke && !isGlassActive

    AnimatedContent(
        targetState = type,
        transitionSpec = { fadeIn() togetherWith fadeOut() }
    ) {
        when (it) {
            EnhancedTopAppBarType.Center -> {
                CenterAlignedTopAppBar(
                    title = { TopAppBarTitle(title) },
                    modifier = topBarGlassModifier.drawHorizontalStroke(
                        enabled = resolvedDrawHorizontalStroke
                    ),
                    navigationIcon = navigationIcon,
                    actions = actions,
                    windowInsets = windowInsets,
                    colors = resolvedColors,
                    scrollBehavior = scrollBehavior
                )
            }

            EnhancedTopAppBarType.Normal -> {
                TopAppBar(
                    title = { TopAppBarTitle(title) },
                    modifier = topBarGlassModifier.drawHorizontalStroke(
                        enabled = resolvedDrawHorizontalStroke
                    ),
                    navigationIcon = navigationIcon,
                    actions = actions,
                    windowInsets = windowInsets,
                    colors = resolvedColors,
                    scrollBehavior = scrollBehavior
                )
            }

            EnhancedTopAppBarType.Medium -> {
                val barModifier = topBarGlassModifier.drawHorizontalStroke(enabled = resolvedDrawHorizontalStroke)
                if (collapsedTitle == null) {
                    MediumTopAppBar(
                        title = { TopAppBarTitle(title) },
                        modifier = barModifier,
                        navigationIcon = navigationIcon,
                        actions = actions,
                        windowInsets = windowInsets,
                        colors = resolvedColors,
                        scrollBehavior = scrollBehavior,
                    )
                } else {
                    TwoRowsTopAppBar(
                        title = { expanded -> TopAppBarTitle(if (expanded) title else collapsedTitle) },
                        modifier = barModifier,
                        collapsedHeight = TopAppBarDefaults.MediumAppBarCollapsedHeight,
                        expandedHeight = TopAppBarDefaults.MediumAppBarExpandedHeight,
                        navigationIcon = navigationIcon,
                        actions = actions,
                        windowInsets = windowInsets,
                        colors = resolvedColors,
                        scrollBehavior = scrollBehavior,
                    )
                }
            }

            EnhancedTopAppBarType.Large -> {
                LargeTopAppBar(
                    title = { TopAppBarTitle(title) },
                    modifier = topBarGlassModifier.drawHorizontalStroke(
                        enabled = resolvedDrawHorizontalStroke
                    ),
                    navigationIcon = navigationIcon,
                    actions = actions,
                    windowInsets = windowInsets,
                    colors = resolvedColors,
                    scrollBehavior = scrollBehavior
                )
            }
        }
    }
}

@Composable
private fun TopAppBarTitle(title: @Composable () -> Unit) {
    ProvideTextStyle(MaterialTheme.typography.titleLargeEmphasized) {
        title()
    }
}

enum class EnhancedTopAppBarType {
    Center, Normal, Medium, Large
}

object EnhancedTopAppBarDefaults {

    val windowInsets: WindowInsets
        @Composable
        get() = WindowInsets.safeDrawing
            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)

    @Composable
    fun colors(
        containerColor: Color = MaterialTheme.colorScheme.surface,
        scrolledContainerColor: Color = MaterialTheme.colorScheme.surface,
        navigationIconContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
        titleContentColor: Color = MaterialTheme.colorScheme.onSurface,
        actionIconContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    ): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = containerColor,
        scrolledContainerColor = scrolledContainerColor,
        navigationIconContentColor = navigationIconContentColor,
        titleContentColor = titleContentColor,
        actionIconContentColor = actionIconContentColor
    )

}
