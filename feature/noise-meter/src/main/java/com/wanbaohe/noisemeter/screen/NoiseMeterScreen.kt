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

package com.wanbaohe.noisemeter.screen

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.model.event.PermissionRequest
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.core.ui.utils.helper.ContextUtils.requestPermissions
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.noisemeter.component.NoiseMeterComponent
import com.wanbaohe.noisemeter.component.NoiseMeterEffect
import com.wanbaohe.noisemeter.ui.NoiseControlBar
import com.wanbaohe.noisemeter.ui.NoiseGaugeCard
import com.wanbaohe.noisemeter.ui.NoiseHistorySheet
import com.wanbaohe.noisemeter.ui.NoiseRealtimeWaveCard
import com.wanbaohe.noisemeter.ui.NoiseReferenceCard
import com.wanbaohe.noisemeter.ui.NoiseReportPreviewSheet
import com.wanbaohe.noisemeter.ui.NoiseSaveDialog
import com.wanbaohe.noisemeter.ui.NoiseSessionMetricsRow
import com.wanbaohe.noisemeter.ui.NoiseSettingsSheet
import com.shifenmiao.core.R as CoreR

/**
 * 噪音检测主屏幕 — 单页直达核心舞台 + 顶部轻量二级入口（历史记录 / 校准设置）。
 */
@Composable
fun NoiseMeterScreen(component: NoiseMeterComponent) {
    val state by component.uiState.collectAsState()
    val activity = LocalComponentActivity.current
    val haptic = LocalHapticFeedback.current

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            activity,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

    var isPermanentlyDenied by remember { mutableStateOf(false) }

    fun requestMicPermission() {
        activity.requestPermissions(
            permissions = arrayOf(Manifest.permission.RECORD_AUDIO),
            permissionRequest = PermissionRequest.MICROPHONE,
            onSuccess = {
                isPermanentlyDenied = false
                component.onPermissionStatusChanged(granted = true, autoStart = true)
            },
            onFailed = {
                component.onPermissionStatusChanged(granted = false, autoStart = false)
                isPermanentlyDenied = !ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.RECORD_AUDIO,
                )
            },
        )
    }

    // 前后台生命周期同步：前台自动恢复检测，退后台/锁屏立刻释放 AudioRecord
    LifecycleResumeEffect(Unit) {
        val granted = hasMicPermission()
        if (granted) isPermanentlyDenied = false
        component.onForegroundResumed(permissionGranted = granted)
        onPauseOrDispose {
            component.onBackgroundPaused()
        }
    }

    // 仅在持续监测且开启「保持屏幕常亮」时持有 FLAG_KEEP_SCREEN_ON
    val keepScreenOn = state.isMeasuring && state.settings.keepScreenOn
    DisposableEffect(activity, keepScreenOn) {
        if (keepScreenOn) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // 超标提醒轻微震动副作用
    LaunchedEffect(component) {
        component.effects.collect { effect ->
            when (effect) {
                NoiseMeterEffect.VibrateAlert -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
        }
    }

    BaseScreen(
        title = stringResource(CoreR.string.noise_meter),
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        supportGlassEffect = true,
        actions = {
            GlassIconButton(onClick = component::openHistory) {
                Icon(
                    imageVector = Icons.Outlined.LineHistory,
                    contentDescription = stringResource(CoreR.string.noise_meter_history_title),
                )
            }
            GlassIconButton(onClick = component::openSettings) {
                Icon(
                    imageVector = Icons.Outlined.LineTune,
                    contentDescription = stringResource(CoreR.string.noise_meter_settings_title),
                )
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val isWide = maxWidth >= 680.dp
                val horizontalPadding = AppTheme.dimens.pageHorizontal

                if (isWide) {
                    // 平板/横屏：左右两栏，左侧主仪表盘+三格统计，右侧波形流+参考等级
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = horizontalPadding, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            NoiseGaugeCard(
                                state = state,
                                isPermanentlyDenied = isPermanentlyDenied,
                                onRequestPermission = ::requestMicPermission,
                                onOpenAppSettings = { openAppDetailsSettings(activity) },
                            )
                            NoiseSessionMetricsRow(state = state)
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            NoiseRealtimeWaveCard(
                                bars = state.recentWaveBars,
                                thresholdDb = state.settings.alertThresholdDb,
                                exceedSeconds = state.exceedSeconds,
                            )
                            NoiseReferenceCard(
                                activeBand = if (state.currentDb != null) state.currentBand else null,
                            )
                        }
                    }
                } else {
                    // 手机竖屏：首屏一屏直达仪表盘 + 三格统计 + 实时波形流，下滑查看联动参考表
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = horizontalPadding, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        NoiseGaugeCard(
                            state = state,
                            isPermanentlyDenied = isPermanentlyDenied,
                            onRequestPermission = ::requestMicPermission,
                            onOpenAppSettings = { openAppDetailsSettings(activity) },
                        )
                        NoiseSessionMetricsRow(state = state)
                        NoiseRealtimeWaveCard(
                            bars = state.recentWaveBars,
                            thresholdDb = state.settings.alertThresholdDb,
                            exceedSeconds = state.exceedSeconds,
                        )
                        NoiseReferenceCard(
                            activeBand = if (state.currentDb != null) state.currentBand else null,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }

            NoiseControlBar(
                state = state,
                onReset = component::resetSession,
                onTogglePauseResume = component::togglePauseResume,
                onSave = component::openSaveDialog,
                onShareReport = component::openCurrentSessionReport,
            )
        }
    }

    // ── 二级弹窗与底部 Sheet ──────────────────────────────────────────────
    if (state.showSaveDialog) {
        NoiseSaveDialog(
            state = state,
            onConfirm = component::saveCurrentSession,
            onDismiss = component::dismissSaveDialog,
        )
    }

    NoiseSettingsSheet(
        visible = state.showSettingsSheet,
        settings = state.settings,
        onDismiss = component::dismissSettings,
        onCalibrationChange = component::setCalibrationOffset,
        onResetCalibration = component::resetCalibration,
        onWeightingChange = component::setWeightingMode,
        onResponseChange = component::setResponseMode,
        onThresholdChange = component::setAlertThreshold,
        onVibrateChange = component::setVibrateOnExceed,
        onKeepScreenOnChange = component::setKeepScreenOn,
    )

    NoiseHistorySheet(
        visible = state.showHistorySheet,
        records = state.history,
        onDismiss = component::dismissHistory,
        onOpenReport = component::openRecordReport,
        onDeleteRecord = component::requestDeleteRecord,
        onClearAll = component::showClearAllDialog,
    )

    NoiseReportPreviewSheet(
        record = state.reportPreviewRecord,
        isSaving = state.isSavingReport,
        onDismiss = component::dismissReportPreview,
        onSaveImage = component::saveReportBitmap,
        onShareImage = component::shareReportBitmap,
    )

    if (state.pendingDeleteId != null) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = component::dismissDeleteDialog,
            shape = ThemeCorners(20.dp),
            title = {
                Text(text = stringResource(CoreR.string.noise_meter_delete_confirm_title))
            },
            text = {
                Text(text = stringResource(CoreR.string.noise_meter_delete_confirm_desc))
            },
            confirmButton = {
                GlassButton(
                    onClick = component::confirmDeleteRecord,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ) {
                    Text(text = stringResource(CoreR.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = component::dismissDeleteDialog) {
                    Text(text = stringResource(CoreR.string.cancel))
                }
            },
        )
    }

    if (state.showClearAllDialog) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = component::dismissClearAllDialog,
            shape = ThemeCorners(20.dp),
            title = {
                Text(text = stringResource(CoreR.string.noise_meter_clear_all_title))
            },
            text = {
                Text(text = stringResource(CoreR.string.noise_meter_clear_all_desc))
            },
            confirmButton = {
                GlassButton(
                    onClick = component::confirmClearAll,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ) {
                    Text(text = stringResource(CoreR.string.noise_meter_clear_all))
                }
            },
            dismissButton = {
                TextButton(onClick = component::dismissClearAllDialog) {
                    Text(text = stringResource(CoreR.string.cancel))
                }
            },
        )
    }
}

private fun openAppDetailsSettings(activity: android.app.Activity) {
    activity.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", activity.packageName, null)
        }
    )
}
