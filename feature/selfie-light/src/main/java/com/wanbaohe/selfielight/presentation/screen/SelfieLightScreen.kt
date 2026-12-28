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

package com.wanbaohe.selfielight.presentation.screen

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.shifenmiao.model.event.PermissionRequest
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.wanbaohe.core.ui.utils.helper.ContextUtils.requestPermissions
import com.wanbaohe.core.ui.utils.permission.PermissionStatus
import com.wanbaohe.core.ui.utils.permission.PermissionUtils.checkPermissions
import com.wanbaohe.selfielight.R
import com.wanbaohe.selfielight.domain.SelfieLightUiState
import com.wanbaohe.selfielight.domain.isLightFillBackground
import com.wanbaohe.selfielight.presentation.components.CollapseToggleButton
import com.wanbaohe.selfielight.presentation.components.SelfieBottomBar
import com.wanbaohe.selfielight.presentation.components.SelfieLightControlPanel
import com.wanbaohe.selfielight.presentation.components.SelfiePhotoPreviewDialog
import com.wanbaohe.selfielight.presentation.components.SelfiePreviewCard
import com.wanbaohe.selfielight.presentation.screenLogic.SelfieLightComponent
import kotlinx.coroutines.delay

/**
 * 自拍补光灯主页面：全屏柔和/氛围屏幕光源 + 前置小窗预览 + 可折叠调光与拍摄栏。
 */
@Composable
fun SelfieLightScreen(
    component: SelfieLightComponent,
) {
    val state by component.uiState.collectAsState()
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val activity = remember(context) { context.findActivity() }

    val targetLightColor = state.settings.lightColor
    val lightColor by animateColorAsState(
        targetValue = targetLightColor,
        animationSpec = tween(durationMillis = 90),
        label = "selfieLightBackgroundColor",
    )
    val isLightBackground = remember(targetLightColor) { targetLightColor.isLightFillBackground() }
    val contentColor by animateColorAsState(
        targetValue = if (isLightBackground) Color(0xFF1B1C22) else Color.White,
        animationSpec = tween(durationMillis = 160),
        label = "selfieContentColor",
    )

    // 拍照柔光闪动反馈
    val captureFlashAlpha = remember { Animatable(0f) }
    LaunchedEffect(state.captureFlashTick) {
        if (state.captureFlashTick > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            captureFlashAlpha.snapTo(0.45f)
            captureFlashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 220))
        }
    }

    // 进入及每次回到页面时静默检查相机权限，不主动弹窗；点击预览卡片或快门时再走全局流程申请
    var cameraPermanentlyDenied by remember {
        mutableStateOf(
            context.checkPermissions(listOf(Manifest.permission.CAMERA)).finalStatus ==
                PermissionStatus.DENIED_PERMANENTLY
        )
    }
    LifecycleResumeEffect(context) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            cameraPermanentlyDenied = false
        }
        component.updateCameraPermission(granted)
        onPauseOrDispose {}
    }

    val requestCameraPermissionOrOpenSettings: () -> Unit = {
        val host = activity
        if (cameraPermanentlyDenied) {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            )
            context.startActivity(intent)
        } else if (host != null) {
            host.requestPermissions(
                permissions = arrayOf(Manifest.permission.CAMERA),
                permissionRequest = PermissionRequest.CAMERA,
                onSuccess = {
                    cameraPermanentlyDenied = false
                    component.updateCameraPermission(true)
                },
                onFailed = {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA,
                    ) == PackageManager.PERMISSION_GRANTED
                    cameraPermanentlyDenied = context.checkPermissions(
                        listOf(Manifest.permission.CAMERA),
                    ).finalStatus == PermissionStatus.DENIED_PERMANENTLY
                    component.updateCameraPermission(granted)
                },
            )
        }
    }

    // 控制当前窗口亮度，退出页面时完整恢复系统亮度
    SelfieWindowBrightnessEffect(
        activity = activity,
        brightness = state.settings.brightness,
    )

    // 根据补光底色自动同步状态栏与导航栏图标明暗，离场恢复
    SelfieSystemBarsEffect(
        activity = activity,
        view = view,
        lightBars = isLightBackground,
    )

    // 返回键优先关闭预览弹窗或取消倒计时
    BackHandler {
        when {
            state.showPhotoPreview -> component.dismissPhotoPreview()
            state.countdownSeconds > 0 -> component.cancelCountdown()
            else -> component.onGoBack()
        }
    }

    // 轻提示自动消失
    LaunchedEffect(state.messageId, state.messageRes) {
        if (state.messageRes != null) {
            delay(2000L)
            component.consumeMessage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .keepScreenOn()
            .background(lightColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 顶部极简导航栏
            SelfieLightTopBar(
                contentColor = contentColor,
                onGoBack = {
                    if (state.countdownSeconds > 0) {
                        component.cancelCountdown()
                    }
                    component.onGoBack()
                },
            )

            // 中央舞台：前置小窗预览（纯补光模式下丝滑隐藏，释放 100% 发光面积）
            SelfiePreviewStage(
                state = state,
                contentColor = contentColor,
                isLightBackground = isLightBackground,
                isPermissionPermanentlyDenied = cameraPermanentlyDenied,
                onBindCamera = component::bindCamera,
                onUnbindCamera = component::unbindCamera,
                onRequestPermission = requestCameraPermissionOrOpenSettings,
                onToggleControls = component::toggleControlsExpanded,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )

            // 可折叠调光控制面板
            AnimatedVisibility(
                visible = state.settings.controlsExpanded,
                enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(150)),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SelfieLightControlPanel(
                        settings = state.settings,
                        contentColor = contentColor,
                        isLightBackground = isLightBackground,
                        onBrightnessChange = component::setBrightness,
                        onSoftnessChange = component::setSoftness,
                        onHueChange = component::setHue,
                        onPresetSelected = component::selectPreset,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            // 展开 / 折叠圆形按钮
            CollapseToggleButton(
                expanded = state.settings.controlsExpanded,
                isLightBackground = isLightBackground,
                onClick = component::toggleControlsExpanded,
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 底部拍摄栏
            SelfieBottomBar(
                state = state,
                contentColor = contentColor,
                isLightBackground = isLightBackground,
                onShutterClick = component::onShutterClick,
                onRequestPermission = requestCameraPermissionOrOpenSettings,
                onCycleTimer = component::cycleTimer,
                onToggleMirror = component::toggleMirror,
                onTogglePureLightMode = component::togglePureLightMode,
                onOpenPhotoPreview = component::openPhotoPreview,
            )

            Spacer(modifier = Modifier.height(8.dp))
        }

        // 拍照瞬间柔光闪烁反馈层
        if (captureFlashAlpha.value > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = captureFlashAlpha.value)),
            )
        }
    }

    // 成片快速查看弹窗
    val previewUri = state.lastCaptureUri
    if (state.showPhotoPreview && previewUri != null) {
        SelfiePhotoPreviewDialog(
            photoUri = previewUri,
            onShare = component::shareLastPhoto,
            onOpenGallery = component::openLastPhotoInGallery,
            onDismiss = component::dismissPhotoPreview,
        )
    }
}

@Composable
private fun SelfiePreviewStage(
    state: SelfieLightUiState,
    contentColor: Color,
    isLightBackground: Boolean,
    isPermissionPermanentlyDenied: Boolean,
    onBindCamera: (LifecycleOwner, PreviewView) -> Unit,
    onUnbindCamera: () -> Unit,
    onRequestPermission: () -> Unit,
    onToggleControls: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val blankClickSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier.clickable(
            interactionSource = blankClickSource,
            indication = null,
            onClick = onToggleControls,
        ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = !state.settings.pureLightMode,
            enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.92f, animationSpec = tween(220)),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.92f, animationSpec = tween(180)),
        ) {
            SelfiePreviewCard(
                state = state,
                contentColor = contentColor,
                isLightBackground = isLightBackground,
                isPermissionPermanentlyDenied = isPermissionPermanentlyDenied,
                onBindCamera = onBindCamera,
                onUnbindCamera = onUnbindCamera,
                onRequestPermission = onRequestPermission,
            )
        }

        // 居中底部浮现的轻量操作反馈胶囊（不遮挡补光区域）
        AnimatedVisibility(
            visible = state.messageRes != null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
        ) {
            val resId = state.messageRes
            if (resId != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isLightBackground) Color(0xCC1B1C22) else Color(0xAA000000),
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(resId),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun SelfieLightTopBar(
    contentColor: Color,
    onGoBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onGoBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineChevronLeft,
                contentDescription = stringResource(com.shifenmiao.core.R.string.back_button),
                tint = contentColor,
                modifier = Modifier.size(26.dp),
            )
        }

        Text(
            text = stringResource(com.shifenmiao.core.R.string.selfie_light),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
            color = contentColor,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.size(44.dp))
    }
}

@Composable
private fun SelfieWindowBrightnessEffect(
    activity: Activity?,
    brightness: Float,
) {
    val window = activity?.window ?: return
    val originalBrightness = remember(window) { window.attributes.screenBrightness }

    SideEffect {
        val params = window.attributes
        val target = brightness.coerceIn(0.15f, 1f)
        if (params.screenBrightness != target) {
            params.screenBrightness = target
            window.attributes = params
        }
    }

    DisposableEffect(window) {
        onDispose {
            val params = window.attributes
            params.screenBrightness = originalBrightness.takeIf { it >= 0f }
                ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = params
        }
    }
}

@Composable
private fun SelfieSystemBarsEffect(
    activity: Activity?,
    view: android.view.View,
    lightBars: Boolean,
) {
    val window = activity?.window ?: return
    val controller = remember(window, view) { WindowCompat.getInsetsController(window, view) }
    val originalLightStatus = remember(controller) { controller.isAppearanceLightStatusBars }
    val originalLightNav = remember(controller) { controller.isAppearanceLightNavigationBars }

    SideEffect {
        controller.isAppearanceLightStatusBars = lightBars
        controller.isAppearanceLightNavigationBars = lightBars
    }

    DisposableEffect(controller) {
        onDispose {
            controller.isAppearanceLightStatusBars = originalLightStatus
            controller.isAppearanceLightNavigationBars = originalLightNav
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
