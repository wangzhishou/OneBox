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

package com.wanbaohe.app.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.feature.root.presentation.screenLogic.RootComponent
import com.wanbaohe.app.update.rememberUpdateAvailable
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassSelectedChrome
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
fun NavigationRailBar(
    rootComponent: RootComponent,
    screenList: List<Screen>,
    currentTabPageIndex: Int,
    modifier: Modifier,
    footer: @Composable (() -> Unit)? = null,
) {
    GlassSurface(
        modifier = modifier
            .navigationBarsPadding()
            .statusBarsPadding()
            .padding(start = 8.dp, top = 4.dp, bottom = 4.dp)
            .fillMaxHeight(),
        style = OneBoxDesignSystem.drawerGlassStyle,
        shape = ThemeCorners(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        NavigationRail(
            // 外层已处理 statusBars/navigationBars，这里置空 windowInsets 避免重复扣除 Start/Vertical 系统栏把内容挤窄。
            modifier = Modifier
                .width(104.dp)
                .padding(vertical = 4.dp),
            containerColor = Color.Transparent,
            windowInsets = WindowInsets(0, 0, 0, 0),
        ) {
            Spacer(modifier = Modifier.height(4.dp))
            val hasUpdateAvailable = rememberUpdateAvailable()
            screenList.forEachIndexed { index, screen ->
                val isSelected = index == currentTabPageIndex
                RailNavigationItem(
                    selected = isSelected,
                    icon = if (isSelected) screen.twoToneIcon else screen.icon,
                    label = stringResource(screen.title),
                    contentDescription = stringResource(screen.subtitle),
                    showBadge = hasUpdateAvailable && screen is Screen.Profile,
                    onClick = { rootComponent.navigateTo(screen) },
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            footer?.invoke()
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

/**
 * 与首页 Tab、竖屏底栏、以及横屏底栏工具项（新建/AI/设置）共用统一选择态与玻璃语法。
 */
@Composable
internal fun RailNavigationItem(
    selected: Boolean,
    icon: ImageVector?,
    label: String,
    contentDescription: String,
    showBadge: Boolean = false,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
    val selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
    val targetContentColor = if (selected) {
        TonalCardPaletteDefaults.tonedContent(selectedContainerColor)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val contentColor by animateColorAsState(
        targetValue = targetContentColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "rail_nav_content_color",
    )
    val labelStyle = (if (selected) {
        MaterialTheme.typography.labelMediumEmphasized
    } else {
        MaterialTheme.typography.labelMedium
    }).copy(hyphens = Hyphens.Auto, letterSpacing = 0.sp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 4.dp, vertical = if (compact) 1.dp else 2.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .semantics {
                role = Role.Tab
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (selected) {
                        Modifier.glassSelectedChrome(
                            shape = shape,
                            color = selectedContainerColor,
                        )
                    } else {
                        Modifier.clip(shape)
                    }
                )
                .indication(interactionSource, ripple(bounded = true))
                .padding(horizontal = 6.dp, vertical = if (compact) 4.dp else 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (icon != null) {
                BadgedBox(
                    badge = {
                        if (showBadge) {
                            Badge(containerColor = MaterialTheme.colorScheme.error)
                        }
                    }
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        modifier = Modifier.size(22.dp),
                        tint = contentColor,
                    )
                }
            }
            if (!compact) {
                Text(
                    text = label,
                    style = labelStyle,
                    color = contentColor,
                    maxLines = 2,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 10.sp,
                        maxFontSize = labelStyle.fontSize,
                        stepSize = 0.5.sp,
                    ),
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
