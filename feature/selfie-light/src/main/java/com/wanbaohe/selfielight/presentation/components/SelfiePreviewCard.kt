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

package com.wanbaohe.selfielight.presentation.components

import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraAlt
import com.wanbaohe.selfielight.R
import com.wanbaohe.selfielight.domain.SelfieLightUiState

/**
 * 居中圆角前置相机小窗预览（保留四周最大屏幕发光补光面积）。
 *
 * 未授予相机权限时优雅降级为轻提示卡片，允许一键授权，同时不阻断纯屏补光灯使用。
 */
@Composable
internal fun SelfiePreviewCard(
    state: SelfieLightUiState,
    contentColor: Color,
    isLightBackground: Boolean,
    isPermissionPermanentlyDenied: Boolean,
    onBindCamera: (LifecycleOwner, PreviewView) -> Unit,
    onUnbindCamera: () -> Unit,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardWidth by animateDpAsState(
        targetValue = if (state.settings.controlsExpanded) 172.dp else 212.dp,
        animationSpec = tween(durationMillis = 220),
        label = "selfiePreviewWidth",
    )
    val shape = RoundedCornerShape(22.dp)
    val cardBackground = when {
        state.hasCameraPermission -> Color(0xFF14151A)
        isLightBackground -> Color(0x141B1C22)
        else -> Color(0x22FFFFFF)
    }
    val borderWidth = if (state.hasCameraPermission) 1.5.dp else 1.dp
    val borderColor = when {
        state.hasCameraPermission && isLightBackground -> Color(0x22000000)
        state.hasCameraPermission -> Color.White.copy(alpha = 0.72f)
        isLightBackground -> Color(0x1F1B1C22)
        else -> Color.White.copy(alpha = 0.28f)
    }

    Box(
        modifier = modifier
            .width(cardWidth)
            .aspectRatio(3f / 4f)
            .shadow(
                elevation = if (state.hasCameraPermission) 6.dp else 0.dp,
                shape = shape,
                ambientColor = Color(0x28000000),
                spotColor = Color(0x28000000),
            )
            .clip(shape)
            .background(cardBackground)
            .border(width = borderWidth, color = borderColor, shape = shape),
        contentAlignment = Alignment.Center,
    ) {
        if (state.hasCameraPermission) {
            SelfieCameraPreviewSurface(
                mirrorEnabled = state.settings.mirrorEnabled,
                hasFrontCamera = state.hasFrontCamera,
                onBindCamera = onBindCamera,
                onUnbindCamera = onUnbindCamera,
                modifier = Modifier.fillMaxSize(),
            )

            // 倒计时居中数字覆盖层
            if (state.countdownSeconds > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x55000000)),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = state.countdownSeconds,
                        transitionSpec = {
                            (fadeIn(tween(150)) + scaleIn(initialScale = 1.28f, animationSpec = tween(220))) togetherWith
                                fadeOut(tween(120))
                        },
                        label = "selfieCountdown",
                    ) { count ->
                        Text(
                            text = count.toString(),
                            color = Color.White,
                            fontSize = 56.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        } else {
            PermissionFallbackCard(
                contentColor = contentColor,
                isLightBackground = isLightBackground,
                isPermissionPermanentlyDenied = isPermissionPermanentlyDenied,
                onRequestPermission = onRequestPermission,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun SelfieCameraPreviewSurface(
    mirrorEnabled: Boolean,
    hasFrontCamera: Boolean,
    onBindCamera: (LifecycleOwner, PreviewView) -> Unit,
    onUnbindCamera: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner, previewView) {
        onBindCamera(lifecycleOwner, previewView)
        onDispose {
            onUnbindCamera()
        }
    }

    // CameraX 前置预览默认镜像，因此 mirrorEnabled=false 时直接在 PreviewView 原生属性上水平翻转，
    // 避免 Compose graphicsLayer 与底层 TextureView 合成错帧引起切换瞬间画面撕裂
    val previewScaleX = if (hasFrontCamera && !mirrorEnabled) -1f else 1f

    AndroidView(
        factory = {
            previewView.apply {
                scaleX = previewScaleX
            }
        },
        update = { view ->
            if (view.scaleX != previewScaleX) {
                view.scaleX = previewScaleX
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun PermissionFallbackCard(
    contentColor: Color,
    isLightBackground: Boolean,
    isPermissionPermanentlyDenied: Boolean,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actionRes = if (isPermissionPermanentlyDenied) {
        com.shifenmiao.core.R.string.altitude_open_settings
    } else {
        R.string.selfie_light_enable_camera
    }

    Column(
        modifier = modifier
            .clickable(onClick = onRequestPermission)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (isLightBackground) Color(0x141B1C22) else Color(0x28FFFFFF)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineCameraAlt,
                contentDescription = stringResource(actionRes),
                tint = contentColor,
                modifier = Modifier.size(26.dp),
            )
        }
        Text(
            text = stringResource(actionRes),
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.selfie_light_camera_permission_hint),
            style = MaterialTheme.typography.bodySmall,
            color = contentColor.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
        )
    }
}
