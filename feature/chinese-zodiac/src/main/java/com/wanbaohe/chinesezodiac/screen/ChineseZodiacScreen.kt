package com.wanbaohe.chinesezodiac.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults.topAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.chinesezodiac.R
import com.wanbaohe.chinesezodiac.component.ChineseZodiacComponent
import com.wanbaohe.chinesezodiac.ui.BirthZodiacPickerSheet
import com.wanbaohe.chinesezodiac.ui.BranchDial
import com.wanbaohe.chinesezodiac.ui.BranchDialLines
import com.wanbaohe.chinesezodiac.ui.SynastryZodiacPickerSheet
import com.wanbaohe.chinesezodiac.ui.ZodiacAiPanel
import com.wanbaohe.chinesezodiac.ui.ZodiacBottomDock
import com.wanbaohe.chinesezodiac.ui.ZodiacDetailSheet
import com.wanbaohe.chinesezodiac.ui.ZodiacStageHeader
import com.wanbaohe.chinesezodiac.ui.ZodiacThemeHarmony
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacStageMode
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.engine.android.surface.GameSurface
import kotlin.math.abs

/**
 * 3D 十二生肖页面：
 * - 透明 3D 画布只放生肖与接触阴影，透出 OneBox 主题壁纸
 * - 干支全部由 Compose 文字承载：年柱字牌、十二支方位盘、干支字尺
 * - 支持 360° 抛转、双指缩放、点击互动、双人合盘与 AI 反向控屏
 */
@Composable
fun ChineseZodiacScreen(
    component: ChineseZodiacComponent,
) {
    val state by component.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val immersiveState = rememberImmersiveModeState()
    val colorScheme = MaterialTheme.colorScheme
    val harmony = remember(colorScheme) { ZodiacThemeHarmony.fromColorScheme(colorScheme) }

    val directorLabels = mapOf(
        "focus" to stringResource(R.string.cz_director_focus),
        "mode" to stringResource(R.string.cz_director_mode),
        "burst" to stringResource(R.string.cz_director_burst),
        "spin" to stringResource(R.string.cz_director_spin),
        "relations" to stringResource(R.string.cz_director_relations),
        "cheer" to stringResource(R.string.cz_director_cheer),
    )

    // 主题色或深浅色变化时实时同步 MaterialTheme.colorScheme 全套色彩至 C++ 3D 着色器
    LaunchedEffect(harmony) {
        component.updateThemePayload(harmony.toNativePayload())
    }

    BackHandler {
        when {
            state.aiSheetVisible -> component.setAiSheetVisible(false)
            immersiveState.isImmersive -> immersiveState.exitImmersive()
            else -> component.onGoBack()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> component.setPaused(true)
                Lifecycle.Event.ON_RESUME -> component.setPaused(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BaseScreen(
        title = stringResource(com.shifenmiao.core.R.string.chinese_zodiac_title),
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        isBackHandler = false,
        immersiveModeState = immersiveState,
        colors = topAppBarColors().copy(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = colorScheme.onSurface,
            navigationIconContentColor = colorScheme.onSurface,
            actionIconContentColor = colorScheme.onSurface,
        ),
        actions = {
            GlassIconButton(onClick = { component.setBirthPickerVisible(true) }) {
                Icon(
                    imageVector = Icons.Outlined.LineCalendar,
                    contentDescription = stringResource(R.string.cz_birth_picker_title),
                    tint = colorScheme.onSurface,
                )
            }
            GlassIconButton(onClick = { component.setDetailSheetVisible(true) }) {
                Icon(
                    imageVector = Icons.Outlined.LineInfo,
                    contentDescription = stringResource(R.string.cz_detail_button),
                    tint = colorScheme.onSurface,
                )
            }
            GlassIconButton(onClick = component::toggleAudio) {
                Icon(
                    imageVector = if (state.audioEnabled) Icons.Outlined.LineVolumeUp else Icons.Outlined.LineVolumeOff,
                    contentDescription = stringResource(R.string.cz_toggle_audio),
                    tint = colorScheme.onSurface,
                )
            }
        },
        background = {
            Box(modifier = Modifier.fillMaxSize()) {
                val showDial = state.mode == ZodiacStageMode.RELATIONS
                AnimatedVisibility(visible = showDial, enter = fadeIn(), exit = fadeOut()) {
                    BranchDialLines(state = state)
                }

                GameSurface(
                    controller = component.engineController,
                    modifier = Modifier.fillMaxSize(),
                    onSnapshot = component::updateSnapshot,
                    translucent = true,
                    handleTouchInView = false,
                )

                ZodiacGestureLayer(
                    onOrbit = component::orbit3D,
                    onTapMascot = {
                        if (state.aiSheetVisible) {
                            component.setAiSheetVisible(false)
                        } else {
                            component.triggerMascotInteract()
                        }
                    },
                    onDoubleTap = {
                        component.resetCamera()
                        immersiveState.toggle()
                    },
                )

                AnimatedVisibility(visible = showDial, enter = fadeIn(), exit = fadeOut()) {
                    BranchDial(
                        state = state,
                        zodiacs = component.allZodiacs,
                        onSelect = component::selectZodiac,
                    )
                }
            }
        },
        foreground = {
            AnimatedVisibility(
                visible = !immersiveState.isImmersive,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 60.dp, start = AppTheme.dimens.pageHorizontal, end = AppTheme.dimens.pageHorizontal),
            ) {
                ZodiacStageHeader(
                    state = state,
                    onHeaderClick = {
                        if (state.mode == ZodiacStageMode.SYNASTRY) {
                            component.setSynastryPickerVisible(true)
                        } else {
                            component.setDetailSheetVisible(true)
                        }
                    },
                )
            }

            AnimatedVisibility(
                visible = !immersiveState.isImmersive,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 12.dp),
            ) {
                if (state.aiSheetVisible) {
                    ZodiacAiPanel(
                        state = state,
                        onAsk = { q -> component.askAiGuide(q, directorLabels) },
                        onClose = { component.setAiSheetVisible(false) },
                    )
                } else {
                    ZodiacBottomDock(
                        state = state,
                        allZodiacs = component.allZodiacs,
                        onSelectMode = component::setMode,
                        onSelectZodiac = component::selectZodiac,
                        onToggleRelationFlag = component::toggleRelationFlag,
                        onSelectYear = component::selectYear,
                        onOpenPartnerPicker = { component.setSynastryPickerVisible(true) },
                        onSwapSynastry = component::swapSynastryPair,
                        onOpenAiPanel = { component.setAiSheetVisible(true) },
                    )
                }
            }
        },
    )

    BirthZodiacPickerSheet(
        visible = state.birthPickerVisible,
        currentInfo = state.yearInfo,
        onDismiss = { component.setBirthPickerVisible(false) },
        onApply = component::applySolarBirthDate,
    )

    ZodiacDetailSheet(
        visible = state.detailSheetVisible,
        state = state,
        onDismiss = { component.setDetailSheetVisible(false) },
        onJumpToZodiac = component::selectZodiac,
        onJumpToYear = component::selectYear,
    )

    SynastryZodiacPickerSheet(
        visible = state.synastryPickerVisible,
        currentPartner = state.partnerZodiac,
        allZodiacs = component.allZodiacs,
        onDismiss = { component.setSynastryPickerVisible(false) },
        onSelectPartner = component::selectPartnerZodiac,
    )
}

@Composable
private fun ZodiacGestureLayer(
    onOrbit: (Float, Float, Float) -> Unit,
    onTapMascot: () -> Unit,
    onDoubleTap: () -> Unit,
) {
    val latestOrbit by rememberUpdatedState(onOrbit)
    val latestTap by rememberUpdatedState(onTapMascot)
    val latestDoubleTap by rememberUpdatedState(onDoubleTap)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var lastTapMs = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalMove = 0f
                    var multiTouch = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed >= 2) multiTouch = true
                        val pan = event.calculatePan()
                        val zoom = event.calculateZoom()
                        totalMove += abs(pan.x) + abs(pan.y)
                        if (abs(pan.x) > 0.3f || abs(pan.y) > 0.3f || abs(zoom - 1f) > 0.002f) {
                            latestOrbit(
                                pan.x * 0.0068f,
                                pan.y * 0.0046f,
                                if (multiTouch) zoom else 1f,
                            )
                            event.changes.forEach { it.consume() }
                        }
                        if (pressed == 0) break
                    }
                    if (!multiTouch && totalMove < 18f) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapMs < 290L) {
                            lastTapMs = 0L
                            latestDoubleTap()
                        } else {
                            lastTapMs = now
                            latestTap()
                        }
                    }
                    down.consume()
                }
            },
    )
}
