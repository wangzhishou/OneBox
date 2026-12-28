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

package com.wanbaohe.app.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.robot.AssistantBubbleMessage
import com.shifenmiao.common.robot.AssistantTipContext
import com.shifenmiao.common.robot.AssistantTipProvider
import com.shifenmiao.common.robot.AssistantTipRegistry
import com.shifenmiao.common.robot.RobotMotion
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.storage.AppSharedStorage
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineApp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoorFront
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.floatingPanelTint
import com.wanbaohe.core.ui.widget.enhanced.isOverlayGlassAvailable
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.theme.ThemeModeSelector
import com.wanbaohe.core.ui.widget.theme.ThemePresetSelector
import com.wanbaohe.core.ui.widget.utils.FullscreenPopup
import com.wanbaohe.setting.display.screen.ItemListStyleSetting

private const val ONBOARDING_ROBOT_TIP_ID = "onboarding_robot_intro"
private const val ONBOARDING_ROBOT_TIP_PRIORITY = 1000
private const val ONBOARDING_ROBOT_TIP_DURATION_MS = 6500L

/**
 * 首次进入首页时的外观快速定制悬浮弹窗：
 * - 偏下悬浮圆角卡片 + 极浅遮罩且不模糊背景，让用户切换主题、日夜模式、列表样式时
 *   能直接看清背后首页的实时变化；
 * - 完成或跳过后持久化到已有 [AppSharedStorage] MMKV，并触发首页大标题展开露出机器人与一次性轻气泡介绍。
 */
@Composable
fun AppearanceOnboardingDialog(
    visible: Boolean,
    appComponent: AppComponent,
    onDismissed: () -> Unit,
    onExitAnimationFinished: () -> Unit,
) {
    val context = LocalContext.current
    val transitionState = remember { MutableTransitionState(false) }
    transitionState.targetState = visible

    LaunchedEffect(visible, transitionState.currentState, transitionState.isIdle) {
        if (!visible && !transitionState.currentState && transitionState.isIdle) {
            onExitAnimationFinished()
        }
    }

    if (!visible && !transitionState.currentState && transitionState.isIdle) {
        return
    }

    val completeOnboarding = remember(appComponent, context, onDismissed) {
        {
            AppSharedStorage.saveOnboardingAppearanceVersion()
            onDismissed()
            if (!appComponent.robotState.value.disabled &&
                !AppSharedStorage.hasOnboardingHintShown(AppSharedStorage.ONBOARDING_HINT_HOME_ROBOT_REVEAL)
            ) {
                val introText = context.getString(CoreR.string.onboarding_robot_intro_tip)
                registerOneShotRobotIntroTip(introText)
                appComponent.requestHomeHeaderReveal()
            }
        }
    }

    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spatialOffsetSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val cardShape = ThemeCorners(24.dp)
    val glass = isOverlayGlassAvailable()

    FullscreenPopup(onDismiss = completeOnboarding) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            // 轻遮罩不糊背景，保持背后首页列表清晰可见；
            // 仅静默拦截触摸防穿透，不响应点空白关闭，避免滑动首页时刚弹出就被误关。
            AnimatedVisibility(
                visibleState = transitionState,
                enter = fadeIn(effectsSpec),
                exit = fadeOut(effectsSpec),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.14f))
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent().changes.forEach { it.consume() }
                                }
                            }
                        },
                )
            }

            AnimatedVisibility(
                visibleState = transitionState,
                enter = slideInVertically(
                    animationSpec = spatialOffsetSpec,
                    initialOffsetY = { it / 3 },
                ) + fadeIn(effectsSpec),
                exit = slideOutVertically(
                    animationSpec = spatialOffsetSpec,
                    targetOffsetY = { it / 3 },
                ) + fadeOut(effectsSpec),
            ) {
                Column(
                    modifier = Modifier
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .clip(cardShape)
                        .then(
                            if (glass) {
                                Modifier.floatingPanelTint(cardShape, MaterialTheme.colorScheme.surfaceContainer)
                            } else {
                                Modifier.background(MaterialTheme.colorScheme.surfaceContainer, cardShape)
                            }
                        )
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    OnboardingDialogHeader()

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ThemePresetSelector(onNavigateToThemeSettings = null)
                        ThemeModeSelector()
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ItemListStyleSetting()
                            Text(
                                text = stringResource(CoreR.string.onboarding_card_long_press_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.padding(horizontal = 2.dp),
                            )
                        }
                        OnboardingStartEntrySetting()
                    }

                    FlexBox(
                        modifier = Modifier.fillMaxWidth(),
                        config = {
                            wrap(FlexWrap.Wrap)
                            justifyContent(FlexJustifyContent.End)
                            columnGap(OneBoxDesignSystem.compactSpacing)
                            rowGap(OneBoxDesignSystem.compactSpacing)
                        },
                    ) {
                        GlassTextButton(
                            onClick = completeOnboarding,
                            color = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ) {
                            Text(
                                text = stringResource(CoreR.string.onboarding_skip),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        GlassButton(onClick = completeOnboarding) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(CoreR.string.onboarding_start_using),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingDialogHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(ThemeCorners(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineTheme,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(CoreR.string.onboarding_appearance_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(CoreR.string.onboarding_appearance_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OnboardingStartEntrySetting() {
    val options = remember {
        listOf(
            Screen.NewApp(),
            Screen.AITabChatScreen(),
            Screen.BrowserTab,
        )
    }
    val selectedScreenId by AppSharedStorage.startEntryScreenId.collectAsState()
    val selectedOption = options.firstOrNull { it.id == selectedScreenId } ?: options.first()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineApp,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(CoreR.string.profile_start_entry),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        GlassSegmentedButtonRow(
            options = options,
            selectedOption = selectedOption,
            onOptionSelected = { screen ->
                if (screen.id != selectedScreenId) {
                    AppSharedStorage.saveStartEntryScreenId(screen.id)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { screen ->
                Text(
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    text = stringResource(screen.title),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(end = 2.dp),
                )
            },
            selectedIcon = {
                Icon(
                    imageVector = Icons.Outlined.LineDoorFront,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            },
            rowColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    }
}

private fun registerOneShotRobotIntroTip(message: String) {
    AssistantTipRegistry.register(
        object : AssistantTipProvider {
            override val id: String = ONBOARDING_ROBOT_TIP_ID
            override val priority: Int = ONBOARDING_ROBOT_TIP_PRIORITY

            override suspend fun produce(context: AssistantTipContext): AssistantBubbleMessage? {
                AssistantTipRegistry.unregister(ONBOARDING_ROBOT_TIP_ID)
                if (AppSharedStorage.hasOnboardingHintShown(AppSharedStorage.ONBOARDING_HINT_HOME_ROBOT_REVEAL)) {
                    return null
                }
                AppSharedStorage.markOnboardingHintShown(AppSharedStorage.ONBOARDING_HINT_HOME_ROBOT_REVEAL)
                return AssistantBubbleMessage(
                    text = message,
                    durationMillis = ONBOARDING_ROBOT_TIP_DURATION_MS,
                    motion = RobotMotion.HappyJump,
                )
            }
        }
    )
}
