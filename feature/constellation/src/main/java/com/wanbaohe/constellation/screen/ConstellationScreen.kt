package com.wanbaohe.constellation.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults.topAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompass
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMoon
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.constellation.R
import com.wanbaohe.constellation.component.ConstellationComponent
import com.wanbaohe.constellation.model.ConstellationUiState
import com.wanbaohe.constellation.ui.BirthSkyPickerSheet
import com.wanbaohe.constellation.ui.CelestialStageHeader
import com.wanbaohe.constellation.ui.ConstellationAiOraclePanel
import com.wanbaohe.constellation.ui.GyroSkyReticleOverlay
import com.wanbaohe.constellation.ui.StarGlassPanel
import com.wanbaohe.constellation.ui.SynastryPartnerSheet
import com.wanbaohe.constellation.ui.fourSymbolLabelRes
import com.wanbaohe.constellation.ui.harmonicLabelRes
import com.wanbaohe.constellation.ui.zodiacLineIcon
import com.wanbaohe.constellation.ui.zodiacNameRes
import com.wanbaohe.core.interfaces.constellation.ConstellationStageMode
import com.wanbaohe.core.interfaces.constellation.MansionProfile
import com.wanbaohe.core.interfaces.constellation.SkySystem
import com.wanbaohe.core.interfaces.constellation.ZodiacProfile
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.engine.android.surface.GameSurface
import kotlin.math.abs

private val StageLightText = Color(0xFFF3F6FF)
private val StageSubtleText = Color(0xFFB8C6E8)
private val StageGold = Color(0xFFFFD882)

/**
 * 全屏 C++ 3D 星座查询与星象舞台：
 * - 真实 3D 光年纵深视差（拖动旋转破开二维投影）
 * - 360° 全息黄道十二宫星环与出生星历落位
 * - 双人引力合盘 3D 粒子共振桥
 * - 东方二十八星宿一键切换
 * - 陀螺仪免摄像头寻星
 * - AI 反向控屏联动
 */
@Composable
fun ConstellationScreen(
    component: ConstellationComponent,
) {
    val state by component.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val immersiveState = rememberImmersiveModeState()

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
        title = stringResource(R.string.constellation_title),
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        isBackHandler = false,
        immersiveModeState = immersiveState,
        colors = topAppBarColors().copy(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = StageLightText,
            navigationIconContentColor = StageLightText,
            actionIconContentColor = StageLightText,
        ),
        actions = {
            // 西方十二宫 <-> 东方二十八星宿切换
            GlassIconButton(onClick = component::toggleSkySystem) {
                Icon(
                    imageVector = if (state.skySystem == SkySystem.EASTERN_MANSIONS) {
                        Icons.Outlined.LineMoon
                    } else {
                        Icons.Outlined.LineStar
                    },
                    contentDescription = stringResource(R.string.constellation_toggle_sky_system),
                    tint = if (state.skySystem == SkySystem.EASTERN_MANSIONS) StageGold else StageLightText,
                )
            }
            // 出生时刻星图
            GlassIconButton(onClick = { component.setBirthSheetVisible(true) }) {
                Icon(
                    imageVector = Icons.Outlined.LineCalendar,
                    contentDescription = stringResource(R.string.constellation_birth_sky_title),
                    tint = StageLightText,
                )
            }
            // 星铃音效开关
            GlassIconButton(onClick = component::toggleAudio) {
                Icon(
                    imageVector = if (state.audioEnabled) Icons.Outlined.LineVolumeUp else Icons.Outlined.LineVolumeOff,
                    contentDescription = stringResource(R.string.constellation_toggle_audio),
                    tint = StageLightText,
                )
            }
        },
        background = {
            Box(modifier = Modifier.fillMaxSize()) {
                GameSurface(
                    controller = component.engineController,
                    modifier = Modifier.fillMaxSize(),
                    onSnapshot = component::updateSnapshot,
                    translucent = false,
                    handleTouchInView = false,
                )

                ConstellationGestureLayer(
                    enabled = state.mode != ConstellationStageMode.GYRO_SKY,
                    onOrbit = component::orbit3D,
                    onSingleTap = {
                        when {
                            state.aiSheetVisible -> component.setAiSheetVisible(false)
                            else -> immersiveState.toggle()
                        }
                    },
                    onDoubleTap = component::resetCamera,
                )
            }
        },
        foreground = {
            // 顶部悬浮星象信息与主星光年条
            AnimatedVisibility(
                visible = !immersiveState.isImmersive,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 60.dp, start = AppTheme.dimens.pageHorizontal, end = AppTheme.dimens.pageHorizontal),
            ) {
                CelestialStageHeader(
                    state = state,
                    onFocusStar = component::focusStarManually,
                )
            }

            // 陀螺仪寻星中心准星与实时锁星卡片
            if (state.mode == ConstellationStageMode.GYRO_SKY) {
                val lockedZodiac = component.allZodiacs[state.lockedSignIndex.coerceIn(0, 11)]
                val lockedMansion = component.allMansions[state.lockedMansionIndex.coerceIn(0, 27)]
                GyroSkyReticleOverlay(
                    skySystem = state.skySystem,
                    lockedZodiac = lockedZodiac,
                    lockedMansion = lockedMansion,
                    lockedAngleDeg = state.lockedAngleDeg,
                    onLockAndInspect = {
                        if (state.skySystem == SkySystem.WESTERN_ZODIAC) {
                            component.selectSign(lockedZodiac.index)
                        } else {
                            component.selectMansion(lockedMansion.index)
                        }
                        component.setMode(ConstellationStageMode.CONSTELLATION)
                    },
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            // 底部控制舱 或 半透明悬浮 AI 星语面板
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
                    ConstellationAiOraclePanel(
                        state = state,
                        onAsk = component::triggerAiReading,
                        onStop = component::stopAiReading,
                        onClose = { component.setAiSheetVisible(false) },
                    )
                } else {
                    ConstellationBottomDock(
                        state = state,
                        allZodiacs = component.allZodiacs,
                        allMansions = component.allMansions,
                        onSelectMode = component::setMode,
                        onSelectSign = component::selectSign,
                        onSelectMansion = component::selectMansion,
                        onDepthChange = component::setDepthFactor,
                        onOpenPartnerPicker = { component.setSynastryPickerVisible(true) },
                        onSwapSynastry = component::swapSynastrySigns,
                        onOpenAiOracle = { component.setAiSheetVisible(true) },
                    )
                }
            }
        },
    )

    BirthSkyPickerSheet(
        visible = state.birthSheetVisible,
        currentBirthSky = state.birthSky,
        onDismiss = { component.setBirthSheetVisible(false) },
        onApply = component::applyBirthDate,
    )

    SynastryPartnerSheet(
        visible = state.synastryPickerVisible,
        primarySign = state.activeSign,
        currentPartner = state.partnerSign,
        allZodiacs = component.allZodiacs,
        onDismiss = { component.setSynastryPickerVisible(false) },
        onSelectPartner = component::selectPartnerSign,
    )
}

@Composable
private fun ConstellationBottomDock(
    state: ConstellationUiState,
    allZodiacs: List<ZodiacProfile>,
    allMansions: List<MansionProfile>,
    onSelectMode: (ConstellationStageMode) -> Unit,
    onSelectSign: (Int) -> Unit,
    onSelectMansion: (Int) -> Unit,
    onDepthChange: (Float) -> Unit,
    onOpenPartnerPicker: () -> Unit,
    onSwapSynastry: () -> Unit,
    onOpenAiOracle: () -> Unit,
) {
    val availableModes = if (state.gyroAvailable) {
        ConstellationStageMode.entries
    } else {
        ConstellationStageMode.entries.filter { it != ConstellationStageMode.GYRO_SKY }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 上层动态上下文条：3D 纵深滑条 / 双人合盘卡片 / 黄道出生三巨头摘要
        when (state.mode) {
            ConstellationStageMode.CONSTELLATION -> {
                StarGlassPanel(
                    style = GlassStyle.Thin,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.constellation_depth_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = StageSubtleText,
                        )
                        GlassCustomSlider(
                            value = state.depthFactor,
                            onValueChange = onDepthChange,
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${(state.depthFactor * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = StageGold,
                        )
                    }
                }
            }

            ConstellationStageMode.SYNASTRY -> {
                SynastryDockCard(
                    state = state,
                    onPickPartner = onOpenPartnerPicker,
                    onSwap = onSwapSynastry,
                )
            }

            ConstellationStageMode.ZODIAC_RING -> {
                val sky = state.birthSky
                StarGlassPanel(
                    style = GlassStyle.Thin,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.constellation_birth_triad_fmt,
                                stringResource(zodiacNameRes(sky.sunSignIndex)),
                                stringResource(zodiacNameRes(sky.moonSignIndex)),
                                stringResource(zodiacNameRes(sky.risingSignIndex)),
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = StageLightText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${sky.year}.${sky.month}.${sky.day}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StageGold,
                        )
                    }
                }
            }

            ConstellationStageMode.GYRO_SKY -> Unit
        }

        // 十二宫或二十八星宿横向快速切换条
        if (state.mode != ConstellationStageMode.GYRO_SKY) {
            if (state.skySystem == SkySystem.EASTERN_MANSIONS && state.mode == ConstellationStageMode.CONSTELLATION) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(allMansions, key = { it.index }) { m ->
                        val selected = m.index == state.activeMansion.index
                        StarGlassPanel(
                            style = if (selected) GlassStyle.Thick else GlassStyle.Thin,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectMansion(m.index) },
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = m.charZh,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) StageGold else StageLightText,
                                )
                                Text(
                                    text = stringResource(fourSymbolLabelRes(m.symbol)).take(2),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StageSubtleText,
                                )
                            }
                        }
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(allZodiacs, key = { it.index }) { z ->
                        val selected = z.index == state.activeSign.index
                        StarGlassPanel(
                            style = if (selected) GlassStyle.Thick else GlassStyle.Thin,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectSign(z.index) },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = zodiacLineIcon(z.index),
                                    contentDescription = null,
                                    tint = if (selected) StageGold else StageLightText,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(zodiacNameRes(z.index)),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) StageGold else StageLightText,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 底部主模式切换 + AI 星语按钮
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassSegmentedButtonRow(
                options = availableModes,
                selectedOption = state.mode,
                onOptionSelected = onSelectMode,
                modifier = Modifier.weight(1f),
                rowStyle = GlassStyle.Thin,
                selectedStyle = GlassStyle.Thick,
                rowBorderWidth = 0.dp,
                buttonBorderWidth = 0.dp,
                label = { mode ->
                    val labelRes = when (mode) {
                        ConstellationStageMode.CONSTELLATION -> R.string.constellation_mode_stars
                        ConstellationStageMode.ZODIAC_RING -> R.string.constellation_mode_ring
                        ConstellationStageMode.SYNASTRY -> R.string.constellation_mode_synastry
                        ConstellationStageMode.GYRO_SKY -> R.string.constellation_mode_gyro
                    }
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        color = StageLightText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
            StarGlassPanel(
                style = GlassStyle.Thick,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onOpenAiOracle),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineAutoFix,
                        contentDescription = null,
                        tint = StageGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.constellation_ai_short),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = StageGold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SynastryDockCard(
    state: ConstellationUiState,
    onPickPartner: () -> Unit,
    onSwap: () -> Unit,
) {
    val report = state.synastry
    StarGlassPanel(
        style = GlassStyle.Medium,
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${stringResource(harmonicLabelRes(report.harmonicType))} · ${report.aspectDegrees}°",
                    style = MaterialTheme.typography.labelMedium,
                    color = StageGold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StarGlassPanel(
                        style = GlassStyle.Thin,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onPickPartner),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineFavorite,
                                contentDescription = null,
                                tint = StageGold,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(R.string.constellation_change_partner),
                                style = MaterialTheme.typography.labelSmall,
                                color = StageLightText,
                            )
                        }
                    }
                    GlassIconButton(onClick = onSwap) {
                        Icon(
                            imageVector = Icons.Outlined.LineSwapHoriz,
                            contentDescription = stringResource(R.string.constellation_swap_signs),
                            tint = StageLightText,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SynastryMetric(stringResource(R.string.constellation_metric_chemistry), report.chemistryScore)
                SynastryMetric(stringResource(R.string.constellation_metric_communication), report.communicationScore)
                SynastryMetric(stringResource(R.string.constellation_metric_emotional), report.emotionalScore)
            }
        }
    }
}

@Composable
private fun SynastryMetric(label: String, score: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = StageSubtleText,
        )
        Text(
            text = "$score",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = StageLightText,
        )
    }
}

@Composable
private fun ConstellationGestureLayer(
    enabled: Boolean,
    onOrbit: (deltaYaw: Float, deltaPitch: Float, zoomFactor: Float) -> Unit,
    onSingleTap: () -> Unit,
    onDoubleTap: () -> Unit,
) {
    val currentEnabled by rememberUpdatedState(enabled)
    val currentOrbit by rememberUpdatedState(onOrbit)
    val currentSingleTap by rememberUpdatedState(onSingleTap)
    val currentDoubleTap by rememberUpdatedState(onDoubleTap)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var lastTapTime = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var moved = false
                    var totalTravel = 0f
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.any { it.pressed }
                        val pan = event.calculatePan()
                        val zoom = event.calculateZoom()
                        totalTravel += abs(pan.x) + abs(pan.y)
                        if (totalTravel > 8f || abs(zoom - 1f) > 0.01f) {
                            moved = true
                            if (currentEnabled) {
                                currentOrbit(-pan.x * 0.0055f, pan.y * 0.0045f, zoom)
                            }
                            event.changes.forEach { it.consume() }
                        }
                    } while (pressed)

                    if (!moved && down.uptimeMillis > 0L) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapTime < 280L) {
                            lastTapTime = 0L
                            currentDoubleTap()
                        } else {
                            lastTapTime = now
                            currentSingleTap()
                        }
                    }
                }
            },
    )
}
