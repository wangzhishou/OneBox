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

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlip
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLightMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTimer
import com.wanbaohe.selfielight.R
import com.wanbaohe.selfielight.domain.SelfieLightTimer
import com.wanbaohe.selfielight.domain.SelfieLightUiState

/**
 * 底部拍摄控制栏：
 * - 自拍模式：五槽对称排布（成片缩略图 | 倒计时 | 居中大快门 | 水平镜像 | 纯补光模式切换）
 * - 纯补光模式：轻量胶囊按钮，最大化保留发光面积，一键切回自拍预览
 */
@Composable
internal fun SelfieBottomBar(
    state: SelfieLightUiState,
    contentColor: Color,
    isLightBackground: Boolean,
    onShutterClick: () -> Unit,
    onRequestPermission: () -> Unit,
    onCycleTimer: () -> Unit,
    onToggleMirror: () -> Unit,
    onTogglePureLightMode: () -> Unit,
    onOpenPhotoPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = state.settings.pureLightMode,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
        label = "selfieBottomBarMode",
        modifier = modifier.fillMaxWidth(),
    ) { isPureLight ->
        if (isPureLight) {
            PureLightBottomPill(
                contentColor = contentColor,
                isLightBackground = isLightBackground,
                lastCaptureUri = state.lastCaptureUri,
                onSwitchToSelfie = onTogglePureLightMode,
                onOpenPhotoPreview = onOpenPhotoPreview,
            )
        } else {
            SelfieCaptureControlsRow(
                state = state,
                contentColor = contentColor,
                isLightBackground = isLightBackground,
                onShutterClick = {
                    if (state.hasCameraPermission) onShutterClick() else onRequestPermission()
                },
                onCycleTimer = onCycleTimer,
                onToggleMirror = onToggleMirror,
                onTogglePureLightMode = onTogglePureLightMode,
                onOpenPhotoPreview = onOpenPhotoPreview,
            )
        }
    }
}

@Composable
private fun SelfieCaptureControlsRow(
    state: SelfieLightUiState,
    contentColor: Color,
    isLightBackground: Boolean,
    onShutterClick: () -> Unit,
    onCycleTimer: () -> Unit,
    onToggleMirror: () -> Unit,
    onTogglePureLightMode: () -> Unit,
    onOpenPhotoPreview: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 左外：最近成片圆形缩略图（无成片时保持等宽占位确保快门严格居中）
        if (state.lastCaptureUri != null) {
            LastPhotoThumbnailButton(
                uri = state.lastCaptureUri,
                borderColor = contentColor.copy(alpha = 0.72f),
                onClick = onOpenPhotoPreview,
            )
        } else {
            Spacer(modifier = Modifier.size(44.dp))
        }

        // 左内：倒计时切换按钮
        TimerToggleButton(
            timer = state.settings.timer,
            contentColor = contentColor,
            isLightBackground = isLightBackground,
            onClick = onCycleTimer,
        )

        // 居中：大圆形双环快门按钮（未授权时展示相机图标，明确提示点击先授权）
        SelfieShutterButton(
            hasCameraPermission = state.hasCameraPermission,
            isCountingDown = state.countdownSeconds > 0,
            isCapturing = state.isCapturing,
            enabled = !state.isCapturing && (!state.hasCameraPermission || state.isCameraReady),
            contentColor = contentColor,
            isLightBackground = isLightBackground,
            onClick = onShutterClick,
        )

        // 右内：水平镜像翻转开关
        MirrorToggleButton(
            mirrorEnabled = state.settings.mirrorEnabled,
            contentColor = contentColor,
            isLightBackground = isLightBackground,
            onClick = onToggleMirror,
        )

        // 右外：一键切纯补光灯模式
        PureLightIconButton(
            contentColor = contentColor,
            isLightBackground = isLightBackground,
            onClick = onTogglePureLightMode,
        )
    }
}

@Composable
private fun PureLightBottomPill(
    contentColor: Color,
    isLightBackground: Boolean,
    lastCaptureUri: Uri?,
    onSwitchToSelfie: () -> Unit,
    onOpenPhotoPreview: () -> Unit,
) {
    val pillBackground = if (isLightBackground) Color(0x16000000) else Color(0x28FFFFFF)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (lastCaptureUri != null) {
            LastPhotoThumbnailButton(
                uri = lastCaptureUri,
                borderColor = contentColor.copy(alpha = 0.72f),
                onClick = onOpenPhotoPreview,
            )
            Spacer(modifier = Modifier.width(14.dp))
        }
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(pillBackground)
                .border(1.dp, contentColor.copy(alpha = 0.16f), CircleShape)
                .clickable(role = Role.Button, onClick = onSwitchToSelfie)
                .padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineCameraAlt,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.selfie_light_show_preview),
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun SelfieShutterButton(
    hasCameraPermission: Boolean,
    isCountingDown: Boolean,
    isCapturing: Boolean,
    enabled: Boolean,
    contentColor: Color,
    isLightBackground: Boolean,
    onClick: () -> Unit,
) {
    val ringColor = if (isLightBackground) Color(0xFF1B1C22).copy(alpha = 0.28f) else Color.White.copy(alpha = 0.65f)
    val innerColor by animateColorAsState(
        targetValue = when {
            isCountingDown -> Color(0xFFE53935)
            !hasCameraPermission && isLightBackground -> Color(0x161B1C22)
            !hasCameraPermission -> Color(0x28FFFFFF)
            isCapturing -> contentColor.copy(alpha = 0.45f)
            isLightBackground -> Color(0xFF1B1C22).copy(alpha = 0.22f)
            else -> Color.White.copy(alpha = 0.48f)
        },
        animationSpec = tween(180),
        label = "shutterInnerColor",
    )
    val innerSize by animateDpAsState(
        targetValue = if (isCountingDown) 28.dp else 56.dp,
        animationSpec = tween(180),
        label = "shutterInnerSize",
    )
    val innerCorner by animateDpAsState(
        targetValue = if (isCountingDown) 8.dp else 28.dp,
        animationSpec = tween(180),
        label = "shutterInnerCorner",
    )

    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .border(width = 2.dp, color = ringColor, shape = CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(RoundedCornerShape(innerCorner))
                .background(innerColor),
            contentAlignment = Alignment.Center,
        ) {
            if (!hasCameraPermission && !isCountingDown) {
                Icon(
                    imageVector = Icons.Outlined.LineCameraAlt,
                    contentDescription = stringResource(R.string.selfie_light_enable_camera),
                    tint = contentColor,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun TimerToggleButton(
    timer: SelfieLightTimer,
    contentColor: Color,
    isLightBackground: Boolean,
    onClick: () -> Unit,
) {
    val active = timer != SelfieLightTimer.OFF
    val pillColor = if (active) {
        if (isLightBackground) Color(0x18000000) else Color(0x28FFFFFF)
    } else {
        Color.Transparent
    }

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(pillColor)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (active) {
            Text(
                text = stringResource(R.string.selfie_light_timer_seconds_short, timer.seconds),
                color = contentColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.LineTimer,
                contentDescription = stringResource(R.string.selfie_light_timer),
                tint = contentColor.copy(alpha = 0.86f),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun MirrorToggleButton(
    mirrorEnabled: Boolean,
    contentColor: Color,
    isLightBackground: Boolean,
    onClick: () -> Unit,
) {
    val pillColor = if (mirrorEnabled) {
        if (isLightBackground) Color(0x18000000) else Color(0x28FFFFFF)
    } else {
        Color.Transparent
    }

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(pillColor)
            .clickable(role = Role.Switch, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.LineFlip,
            contentDescription = stringResource(R.string.selfie_light_mirror),
            tint = if (mirrorEnabled) contentColor else contentColor.copy(alpha = 0.45f),
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun PureLightIconButton(
    contentColor: Color,
    isLightBackground: Boolean,
    onClick: () -> Unit,
) {
    val pillColor = if (isLightBackground) Color(0x10000000) else Color(0x1CFFFFFF)

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(pillColor)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.LineLightMode,
            contentDescription = stringResource(R.string.selfie_light_pure_mode),
            tint = contentColor.copy(alpha = 0.88f),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun LastPhotoThumbnailButton(
    uri: Uri,
    borderColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .border(1.5.dp, borderColor, CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        AsyncImage(
            model = uri,
            contentDescription = stringResource(R.string.selfie_light_view_last_photo),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
