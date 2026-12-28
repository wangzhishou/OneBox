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

package com.wanbaohe.app.atelier

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.shifenmiao.base.utils.RateLimiter
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.robot.RobotController
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDrawerClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDrawerOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGrid4x4
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePill
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewColumn
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsManager
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.app.daily.data.DailyCalendarInfoProvider
import com.wanbaohe.base.ui.modifier.onGloballyPositionedDebounced
import com.wanbaohe.calendar.ui.rememberCalendarLocalizer
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 今日实时物语短句桥接：由 [com.wanbaohe.app.AppContent] 在后台加载 `DailyWhisperService` 后注入，
 * 供首页门厅副标题展示真实今日物语，避免在冷启动路径上重复请求。
 */
val LocalTodayWhisperLine = compositionLocalOf<String?> { null }

/**
 * 首页竖屏开放式情境门厅（AtelierHeroHeader）：
 * - 日常启动默认收起为 50dp 紧凑顶栏（左品牌+日期、右直接落位可拖拽机器人，无圆环与盒体）；
 * - 首次启动外观引导或点击标题/下拉时平滑展开 3 行问候门厅，机器人始终原地驻守右上角不飞来飞去；
 * - 随列表滚动（[collapsedFraction] `0f..1f`）连续线性插值高度与透明度，零硬切跳变。
 */
@Composable
fun AtelierHeroHeader(
    collapsedFraction: Float,
    whisperLine: String?,
    clockRefreshTick: Int,
    onDockSlotPositioned: ((LayoutCoordinates) -> Unit)?,
    onEyebrowClick: () -> Unit,
    onTitleClick: () -> Unit,
    onWhisperClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val datePill = rememberAtelierDateSummary(clockRefreshTick)
    val greeting = rememberTimeOfDayGreeting(clockRefreshTick)
    val subtitleText = whisperLine?.takeIf { it.isNotBlank() } ?: greeting

    val density = LocalDensity.current
    val heroTitleStyle = MaterialTheme.typography.headlineSmallEmphasized.copy(
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = brandTracking(),
    )
    val expandedContentHeight = with(density) {
        val typography = MaterialTheme.typography
        typography.labelSmall.lineHeight.toDp() + 2.dp +
            heroTitleStyle.lineHeight.toDp() +
            typography.bodySmall.lineHeight.toDp() + 2.dp +
            4.dp + 10.dp
    }
    val clamped = collapsedFraction.coerceIn(0f, 1f)
    val headerHeight = lerp(expandedContentHeight, 48.dp, clamped)
    val dockSlotSize = lerp(64.dp, 46.dp, clamped)
    val headerTopPad = lerp(4.dp, 2.dp, clamped)
    val expandedAlpha = (1f - clamped * 1.6f).coerceIn(0f, 1f)
    val compactAlpha = ((clamped - 0.45f) / 0.55f).coerceIn(0f, 1f)
    val compactDateText = rememberAtelierCompactDateSummary(clockRefreshTick)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(
                start = AppTheme.dimens.pageHorizontal,
                end = AppTheme.dimens.pageHorizontal,
                top = headerTopPad,
                bottom = 4.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(headerHeight)
                .clipToBounds(),
            contentAlignment = Alignment.TopStart,
        ) {
            // 展开开放式门厅层（随滚动连续淡出并轻微上移）
            if (expandedAlpha > 0.01f) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = expandedAlpha
                            translationY = -clamped * 14.dp.toPx()
                        },
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    // 1. 纯净编辑部风日期眉标（去圆点去灰胶囊，轻点直达「日常」Tab）
                    Text(
                        text = datePill,
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.2.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(ThemeCorners(6.dp))
                            .clickable(onClick = onEyebrowClick)
                            .padding(vertical = 1.dp),
                    )

                    // 2. 品牌视觉锚点（克制有力，点击可手动切换收起/展开门厅）
                    Text(
                        text = stringResource(CoreR.string.app_name),
                        style = heroTitleStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(ThemeCorners(10.dp))
                            .clickable(onClick = onTitleClick),
                    )

                    // 3. 今日物语 / 昼夜问候（克制低存在感，赋予第一眼人文温度；轻点直达物语）
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(ThemeCorners(8.dp))
                            .clickable(onClick = onWhisperClick)
                            .padding(vertical = 1.dp),
                    )
                }
            }

            // 折叠吸顶层（上滑后平滑收敛：品牌主标 + 纯净无壳短日期，绝不喧宾夺主）
            if (compactAlpha > 0.01f) {
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth()
                        .height(48.dp)
                        .graphicsLayer { alpha = compactAlpha },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(CoreR.string.app_name),
                        style = MaterialTheme.typography.titleLargeEmphasized.copy(
                            fontSize = 20.sp,
                            letterSpacing = brandTracking(compact = true),
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(ThemeCorners(10.dp))
                            .clickable(onClick = onTitleClick)
                            .padding(vertical = 4.dp),
                    )

                    Text(
                        text = compactDateText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.15.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(ThemeCorners(8.dp))
                            .clickable(onClick = onEyebrowClick)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // 右上角纯净透明机器人停靠锚点（无盒体、无圆圈，冷启直接落位）
        Box(
            modifier = Modifier
                .size(dockSlotSize)
                .onGloballyPositionedDebounced { coords ->
                    onDockSlotPositioned?.invoke(coords)
                },
        )
    }
}

/**
 * 手机竖屏「统一命令条（UnifiedCommandBar）」：
 * 轻透搜索入口胶囊 + 按 Tab 按需呈现的一键布局密度切换（卡片 / 宫格 / 胶囊）+ 侧边抽屉入口。
 */
@Composable
fun UnifiedCommandBar(
    appComponent: AppComponent,
    drawerOpen: Boolean,
    showDensityToggle: Boolean,
    modifier: Modifier = Modifier,
) {
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntSize>()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppTheme.dimens.pageHorizontal)
            .padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 搜索主胶囊：柔和全胶囊形态与下方矩形卡片拉开几何层次，同时同步 RobotController 锚点
        val searchShape = ThemeCorners(50)
        Row(
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .onGloballyPositionedDebounced { coords ->
                    if (coords.isAttached) {
                        val left = coords.positionInRoot().x
                        RobotController.updateSearchAnchor(left, left + coords.size.width)
                    }
                }
                .clip(searchShape)
                .glassBackground(
                    style = GlassStyle.Medium,
                    shape = searchShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    borderWidth = 0.dp,
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true),
                    role = Role.Button,
                ) {
                    appComponent.onNavigate(Screen.Search())
                }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineSearch,
                contentDescription = stringResource(CoreR.string.search),
                modifier = Modifier.size(17.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(CoreR.string.home_command_search_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // 布局密度一键切换（仅工具/智能体/提示词/网页列表页呈现，避免在日常/玩法页误改全局布局）
        AnimatedVisibility(
            visible = showDensityToggle,
            enter = fadeIn(effectsSpec) + expandHorizontally(spatialSpec),
            exit = fadeOut(effectsSpec) + shrinkHorizontally(spatialSpec),
        ) {
            HomeLayoutDensityButton(buttonSize = 42.dp)
        }

        // 抽屉开关按钮
        CommandBarIconButton(
            icon = if (drawerOpen) Icons.Outlined.LineDrawerClose else Icons.Outlined.LineDrawerOpen,
            contentDescription = stringResource(
                if (drawerOpen) CoreR.string.close else CoreR.string.open_menu
            ),
            buttonSize = 42.dp,
            onClick = {
                if (!RateLimiter.isFastClick()) {
                    appComponent.toggleDrawer()
                }
            },
        )
    }
}

/**
 * Pad 横屏专属单行融合顶栏（HorizontalAtelierHeader）：
 * 紧凑一行融合品牌 + 日期情境徽标 + 内嵌搜索胶囊 + 按需密度切 + 右上角透明机器人落位槽（无盒体无圆圈）；
 * 助手栏开关统一收口至左侧常驻导航轨与右侧栏顶部的 `>` 收起钮，彻底消除同屏双 Assistant 按钮。
 */
@Composable
fun HorizontalAtelierHeader(
    appComponent: AppComponent,
    clockRefreshTick: Int,
    showDensityToggle: Boolean,
    onDockSlotPositioned: ((LayoutCoordinates) -> Unit)?,
    onEyebrowClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val datePill = rememberAtelierDateSummary(clockRefreshTick)
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntSize>()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(
                start = AppTheme.dimens.pageHorizontal,
                end = AppTheme.dimens.pageHorizontal,
                top = 8.dp,
                bottom = 6.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(CoreR.string.app_name),
                style = MaterialTheme.typography.titleLargeEmphasized.copy(
                    fontSize = 20.sp,
                    letterSpacing = brandTracking(compact = true),
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = datePill,
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.15.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(ThemeCorners(8.dp))
                    .clickable(onClick = onEyebrowClick)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        // 紧凑横屏搜索胶囊
        val searchShape = ThemeCorners(50)
        Row(
            modifier = Modifier
                .widthIn(min = 160.dp, max = 280.dp)
                .height(42.dp)
                .onGloballyPositionedDebounced { coords ->
                    if (coords.isAttached) {
                        val left = coords.positionInRoot().x
                        RobotController.updateSearchAnchor(left, left + coords.size.width)
                    }
                }
                .clip(searchShape)
                .glassBackground(
                    style = GlassStyle.Medium,
                    shape = searchShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    borderWidth = 0.dp,
                )
                .clickable(role = Role.Button) {
                    appComponent.onNavigate(Screen.Search())
                }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineSearch,
                contentDescription = stringResource(CoreR.string.search),
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(CoreR.string.search),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        AnimatedVisibility(
            visible = showDensityToggle,
            enter = fadeIn(effectsSpec) + expandHorizontally(spatialSpec),
            exit = fadeOut(effectsSpec) + shrinkHorizontally(spatialSpec),
        ) {
            HomeLayoutDensityButton(buttonSize = 42.dp)
        }

        Spacer(modifier = Modifier.width(2.dp))

        // 右上角纯净透明机器人停靠锚点（无盒体、无圆圈）
        Box(
            modifier = Modifier
                .size(54.dp)
                .onGloballyPositionedDebounced { coords ->
                    onDockSlotPositioned?.invoke(coords)
                },
        )
    }
}

@Composable
private fun HomeLayoutDensityButton(
    buttonSize: Dp = 44.dp,
) {
    val currentStyle = LocalSettingsState.current.itemListStyle
    val settingsManager = LocalSettingsManager.current
    val scope = rememberCoroutineScope()

    val nextStyle = when (currentStyle) {
        ItemListStyle.Columns -> ItemListStyle.Grid
        ItemListStyle.Grid -> ItemListStyle.Capsule
        ItemListStyle.Capsule -> ItemListStyle.Columns
    }
    val icon = when (currentStyle) {
        ItemListStyle.Columns -> Icons.Outlined.LineViewColumn
        ItemListStyle.Grid -> Icons.Outlined.LineGrid4x4
        ItemListStyle.Capsule -> Icons.Outlined.LinePill
    }
    val shape = ThemeCorners(50)

    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(shape)
            .glassBackground(
                style = GlassStyle.Thin,
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
            )
            .clickable(role = Role.Button) {
                scope.launch {
                    settingsManager.setItemListStyle(nextStyle)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = icon,
            transitionSpec = {
                (fadeIn(effectsSpec) +
                    scaleIn(initialScale = 0.85f, animationSpec = spatialSpec))
                    .togetherWith(
                        fadeOut(effectsSpec) +
                            scaleOut(targetScale = 0.85f, animationSpec = effectsSpec)
                    )
            },
            label = "density_icon_crossfade",
        ) { targetIcon ->
            Icon(
                imageVector = targetIcon,
                contentDescription = stringResource(CoreR.string.home_switch_layout_density),
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CommandBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    buttonSize: Dp = 44.dp,
) {
    val shape = ThemeCorners(50)
    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(shape)
            .glassBackground(
                style = GlassStyle.Thin,
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
            )
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
        )
    }
}

@Composable
private fun brandTracking(compact: Boolean = false) =
    if (LocalConfiguration.current.locales[0]?.language == Locale.CHINESE.language) {
        if (compact) 0.4.sp else 1.sp
    } else if (compact) (-0.3).sp else (-0.4).sp

@Composable
private fun rememberAtelierDateSummary(refreshTick: Int): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val localizer = rememberCalendarLocalizer()
    val today = remember(refreshTick) { LocalDate.now() }
    val provider = remember { DailyCalendarInfoProvider() }
    val info = remember(today) { provider.getInfo(today) }
    val isChinese = locale.language == Locale.CHINESE.language
    val solarText = remember(today, locale, isChinese) {
        if (isChinese) {
            today.format(DateTimeFormatter.ofPattern("M月d日 · EEE", locale))
        } else {
            val pattern = runCatching {
                android.text.format.DateFormat.getBestDateTimePattern(locale, "MMMEd")
            }.getOrDefault("EEE, MMM d")
            today.format(DateTimeFormatter.ofPattern(pattern, locale))
        }
    }
    val festival = if (!info.festivalName.isNullOrBlank() && info.festivalType != null) {
        localizer.festivalName(info.festivalName, info.festivalType)
    } else {
        null
    }
    val lunar = if (isChinese) {
        localizer.lunarMonthDay(info.lunarMonth, info.lunarDay, info.isLeapMonth)
    } else {
        null
    }
    return listOfNotNull(solarText, festival ?: lunar).joinToString(" · ")
}

@Composable
private fun rememberAtelierCompactDateSummary(refreshTick: Int): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val localizer = rememberCalendarLocalizer()
    val today = remember(refreshTick) { LocalDate.now() }
    val provider = remember { DailyCalendarInfoProvider() }
    val info = remember(today) { provider.getInfo(today) }
    val isChinese = locale.language == Locale.CHINESE.language
    val solarText = remember(today, locale, isChinese) {
        if (isChinese) {
            today.format(DateTimeFormatter.ofPattern("M月d日", locale))
        } else {
            val pattern = runCatching {
                android.text.format.DateFormat.getBestDateTimePattern(locale, "MMMEd")
            }.getOrDefault("EEE, MMM d")
            today.format(DateTimeFormatter.ofPattern(pattern, locale))
        }
    }
    val festival = if (!info.festivalName.isNullOrBlank() && info.festivalType != null) {
        localizer.festivalName(info.festivalName, info.festivalType)
    } else {
        null
    }
    val lunar = if (isChinese) {
        localizer.lunarMonthDay(info.lunarMonth, info.lunarDay, info.isLeapMonth)
    } else {
        null
    }
    return listOfNotNull(solarText, festival ?: lunar).joinToString(" · ")
}

@Composable
private fun rememberTimeOfDayGreeting(refreshTick: Int): String {
    val hour = remember(refreshTick) { LocalTime.now().hour }
    val resId = when (hour) {
        in 5..10 -> CoreR.string.home_greeting_morning
        in 11..13 -> CoreR.string.home_greeting_noon
        in 14..17 -> CoreR.string.home_greeting_afternoon
        in 18..22 -> CoreR.string.home_greeting_evening
        else -> CoreR.string.home_greeting_night
    }
    return stringResource(resId)
}
