/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * You may obtain a copy of the Apache License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.cipher.stage

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShieldKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShieldOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.t8rin.imagetoolbox.feature.cipher.presentation.screenLogic.CipherComponent
import com.wanbaohe.cipher.algorithms.CipherAlgorithmCatalog
import com.wanbaohe.core.ui.utils.helper.ImageUtils.rememberHumanFileSize
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private class CipherTiltState {
    val rotationX = mutableFloatStateOf(0f)
    val rotationY = mutableFloatStateOf(0f)
    val dialAngle = mutableFloatStateOf(0f)

    private var jobX: Job? = null
    private var jobY: Job? = null
    private var dialJob: Job? = null

    fun stopSprings() {
        jobX?.cancel()
        jobY?.cancel()
        jobX = null
        jobY = null
    }

    fun springBackTilt(scope: CoroutineScope) {
        stopSprings()
        val startX = rotationX.floatValue
        val startY = rotationY.floatValue
        if (abs(startX) < 0.01f && abs(startY) < 0.01f) {
            rotationX.floatValue = 0f
            rotationY.floatValue = 0f
            return
        }
        val spec = spring<Float>(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
            visibilityThreshold = 0.05f,
        )
        jobX = scope.launch {
            val anim = Animatable(startX, Float.VectorConverter)
            anim.animateTo(0f, spec) { rotationX.floatValue = value }
        }
        jobY = scope.launch {
            val anim = Animatable(startY, Float.VectorConverter)
            anim.animateTo(0f, spec) { rotationY.floatValue = value }
        }
    }

    fun settleDial(scope: CoroutineScope) {
        dialJob?.cancel()
        val start = dialAngle.floatValue
        val target = (start / 15f).roundToInt() * 15f
        if (abs(start - target) < 0.01f) {
            dialAngle.floatValue = target
            return
        }
        dialJob = scope.launch {
            val anim = Animatable(start, Float.VectorConverter)
            anim.animateTo(
                target,
                spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium, visibilityThreshold = 0.05f),
            ) { dialAngle.floatValue = value }
        }
    }
}

private class MatrixTransition {
    var from: IntArray = IntArray(0)
    var to: IntArray = IntArray(0)
}

private data class LockCoreBrushes(
    val halo: Brush,
    val coreGlow: Brush,
    val coreDisc: Brush,
)

@Immutable
private data class StageColors(
    val surfaceLow: Color,
    val surfaceHigh: Color,
    val surfaceLowest: Color,
    val primary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val secondary: Color,
    val tertiary: Color,
    val tertiaryContainer: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outlineVariant: Color,
)

private class MatrixColorTable(val argb: IntArray)

private fun matrixPalette(colors: StageColors): MatrixColorTable {
    val lowStart = lerp(colors.secondaryContainer, colors.primary, 0.22f)
    val argb = IntArray(256) { value ->
        val f = value / 255f
        val c = when {
            f < 0.48f -> lerp(lowStart, colors.primary, f / 0.48f)
            else -> lerp(colors.primary, colors.tertiary, (f - 0.48f) / 0.52f)
        }
        c.toArgb()
    }
    return MatrixColorTable(argb)
}

@Composable
fun CipherStage(
    component: CipherComponent,
    isImmersive: Boolean,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onPickFile: () -> Unit,
    onDialSettle: () -> Unit,
    onBackgroundTap: () -> Unit,
    modifier: Modifier = Modifier,
    padBottomInset: Boolean = false,
) {
    val context = LocalContext.current
    val uri = component.uri

    val sourceSample by produceState<CipherByteSample?>(initialValue = null, key1 = uri) {
        value = if (uri == null) null else readCipherByteSample(context.contentResolver, uri)
    }

    val outputBytes = component.byteArray
    val hasOutput = outputBytes != null

    val outputEntropy by produceState<Double?>(initialValue = null, key1 = outputBytes, key2 = component.operationCount) {
        value = if (outputBytes != null) computeSampleEntropy(outputBytes) else null
    }

    val stageColors = stageColors()
    val tiltState = remember { CipherTiltState() }
    val scope = rememberCoroutineScope()
    val tiltReset: () -> Unit = { tiltState.springBackTilt(scope) }

    val lifecycleOwner = LocalLifecycleOwner.current
    val avalancheProgress = remember { Animatable(1f, Float.VectorConverter) }
    val rippleProgress = remember { Animatable(1f, Float.VectorConverter) }
    val matrixRevision = remember { mutableIntStateOf(0) }
    val matrixTransition = remember { MatrixTransition() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                scope.launch {
                    avalancheProgress.snapTo(1f)
                    rippleProgress.snapTo(1f)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val stageCd = stringResource(CoreR.string.ui_cipher_stage_stage_cd)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(if (padBottomInset) Modifier.navigationBarsPadding() else Modifier)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onBackgroundTap,
                onDoubleClick = tiltReset,
            ),
    ) {
        val maxW = maxWidth
        val maxH = maxHeight
        val showBottomInfo = maxH >= 200.dp
        val showSecondaryInfo = maxH >= 280.dp
        val topReserve = if (isImmersive) 100.dp else 68.dp
        val bottomReserve = when {
            !showBottomInfo -> 14.dp
            showSecondaryInfo -> if (isImmersive) 112.dp else 84.dp
            else -> if (isImmersive) 86.dp else 58.dp
        }

        if (uri == null) {
            LockCoreEmptyStage(
                maxWidth = maxW,
                maxHeight = maxH,
                colors = stageColors,
                tiltState = tiltState,
                scope = scope,
                onDialSettle = onDialSettle,
                onPickFile = onPickFile,
            )
        } else {
            ByteMatrixStage(
                component = component,
                sourceSample = sourceSample,
                hasOutput = hasOutput,
                outputEntropy = outputEntropy,
                outputBytes = outputBytes,
                cols = (maxW.value / 22f).roundToInt().coerceIn(16, 32),
                rows = (maxH.value / 24f).roundToInt().coerceIn(8, 18),
                colors = stageColors,
                tiltState = tiltState,
                avalancheProgress = avalancheProgress,
                rippleProgress = rippleProgress,
                matrixRevision = matrixRevision,
                matrixTransition = matrixTransition,
                stageContentDescription = stageCd,
                isImmersive = isImmersive,
                showBottomInfo = showBottomInfo,
                showSecondaryInfo = showSecondaryInfo,
                topReserve = topReserve,
                bottomReserve = bottomReserve,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .then(if (isImmersive) Modifier.statusBarsPadding() else Modifier)
                .padding(horizontal = 16.dp, vertical = if (isImmersive) 8.dp else 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (uri != null) {
                    AlgorithmCapsule(
                        component = component,
                        colors = stageColors,
                    )
                }
            }
            MuteToggleButton(
                soundEnabled = soundEnabled,
                onToggle = onToggleSound,
            )
        }
    }
}

@Composable
private fun AlgorithmCapsule(
    component: CipherComponent,
    colors: StageColors,
) {
    GlassSurface(
        style = GlassStyle.Thin,
        color = colors.surfaceHigh,
        shape = CircleShape,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (component.isEncrypt) CoreIcons.Outlined.LineShieldKey else CoreIcons.Outlined.LineShieldOpen,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = CipherAlgorithmCatalog.sheetTitle(component.cipherType),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun stageColors(): StageColors {
    val cs = MaterialTheme.colorScheme
    return remember(cs) {
        StageColors(
            surfaceLow = cs.surfaceContainerLow,
            surfaceHigh = cs.surfaceContainerHigh,
            surfaceLowest = cs.surfaceContainerLowest,
            primary = cs.primary,
            primaryContainer = cs.primaryContainer,
            onPrimaryContainer = cs.onPrimaryContainer,
            secondaryContainer = cs.secondaryContainer,
            secondary = cs.secondary,
            tertiary = cs.tertiary,
            tertiaryContainer = cs.tertiaryContainer,
            onSurface = cs.onSurface,
            onSurfaceVariant = cs.onSurfaceVariant,
            outlineVariant = cs.outlineVariant,
        )
    }
}

@Composable
private fun MuteToggleButton(
    soundEnabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassIconButton(
        onClick = onToggle,
        modifier = modifier,
        style = GlassStyle.Medium,
    ) {
        Icon(
            imageVector = if (soundEnabled) CoreIcons.Outlined.LineVolumeUp else CoreIcons.Outlined.LineVolumeOff,
            contentDescription = stringResource(
                if (soundEnabled) CoreR.string.ui_cipher_stage_mute_sound
                else CoreR.string.ui_cipher_stage_unmute_sound
            ),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun LockCoreEmptyStage(
    maxWidth: Dp,
    maxHeight: Dp,
    colors: StageColors,
    tiltState: CipherTiltState,
    scope: CoroutineScope,
    onDialSettle: () -> Unit,
    onPickFile: () -> Unit,
) {
    val entrance = remember { Animatable(0.94f, Float.VectorConverter) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(durationMillis = 620, easing = FastOutSlowInEasing))
    }

    val metallicBrush = rememberMetallicBrush(colors)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var accumulatedNotch = 0f
                    detectDragGestures(
                        onDragStart = {
                            accumulatedNotch = 0f
                            tiltState.stopSprings()
                        },
                        onDragEnd = {
                            tiltState.settleDial(scope)
                            tiltState.springBackTilt(scope)
                            onDialSettle()
                        },
                        onDragCancel = {
                            tiltState.springBackTilt(scope)
                        },
                    ) { _, dragAmount ->
                        tiltState.rotationX.floatValue =
                            (tiltState.rotationX.floatValue - dragAmount.y * 0.08f).coerceIn(-20f, 20f)
                        tiltState.rotationY.floatValue =
                            (tiltState.rotationY.floatValue + dragAmount.x * 0.08f).coerceIn(-20f, 20f)
                        val deltaAngle = dragAmount.x * 0.42f
                        tiltState.dialAngle.floatValue += deltaAngle
                        accumulatedNotch += abs(deltaAngle)
                        if (accumulatedNotch >= 30f) {
                            accumulatedNotch = 0f
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val side = min(maxWidth.value, maxHeight.value * 0.84f).coerceAtLeast(120f)
            val sidePx = with(density) { side.dp.toPx() }
            val ringRadius = sidePx * 0.46f
            val centerPx = Offset(sidePx / 2f, sidePx / 2f)
            val emblemBrushes = remember(colors, sidePx) {
                LockCoreBrushes(
                    halo = Brush.radialGradient(
                        colors = listOf(colors.primaryContainer, colors.tertiaryContainer, Color.Transparent),
                        center = centerPx,
                        radius = ringRadius * 1.35f,
                    ),
                    coreGlow = Brush.radialGradient(
                        colors = listOf(colors.tertiaryContainer, Color.Transparent),
                        center = centerPx,
                        radius = ringRadius * 0.48f,
                    ),
                    coreDisc = Brush.verticalGradient(
                        colors = listOf(colors.surfaceLowest, colors.surfaceHigh),
                        startY = centerPx.y - ringRadius * 0.4f,
                        endY = centerPx.y + ringRadius * 0.4f,
                    ),
                )
            }
            Box(
                modifier = Modifier
                    .size(side.dp)
                    .graphicsLayer {
                        cameraDistance = 14f * density.density
                        rotationX = tiltState.rotationX.floatValue
                        rotationY = tiltState.rotationY.floatValue
                        scaleX = entrance.value
                        scaleY = entrance.value
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = size.minDimension * 0.46f
                    val center = this.center
                    drawCircle(
                        brush = emblemBrushes.halo,
                        radius = radius * 1.35f,
                        center = center,
                    )
                    drawCipherRings(
                        radius = radius,
                        center = center,
                        dialAngle = tiltState.dialAngle.floatValue,
                        colors = colors,
                        metallicBrush = metallicBrush,
                    )
                    drawLockCoreEmblem(
                        radius = radius,
                        center = center,
                        colors = colors,
                        brushes = emblemBrushes,
                    )
                }
            }
        }
        GlassButton(
            onClick = onPickFile,
            modifier = Modifier.padding(bottom = 18.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Icon(
                imageVector = CoreIcons.Outlined.LineFileOpen,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(CoreR.string.pick_file), maxLines = 1)
        }
    }
}

@Composable
private fun rememberMetallicBrush(colors: StageColors): Brush {
    val ringColors = remember(colors) {
        listOf(
            colors.outlineVariant,
            colors.surfaceLowest,
            colors.surfaceHigh,
            colors.surfaceLowest,
            colors.outlineVariant,
            colors.surfaceHigh,
            colors.outlineVariant,
        )
    }
    return remember(ringColors) { Brush.sweepGradient(colors = ringColors) }
}

private fun DrawScope.drawCipherRings(
    radius: Float,
    center: Offset,
    dialAngle: Float,
    colors: StageColors,
    metallicBrush: Brush,
) {
    val ringStroke = Stroke(width = radius * 0.105f)

    drawCircle(color = colors.surfaceHigh, radius = radius * 0.94f, center = center, style = ringStroke)
    drawCircle(brush = metallicBrush, radius = radius * 0.94f, center = center, style = ringStroke)
    drawCircle(
        color = colors.outlineVariant,
        radius = radius * 0.995f,
        center = center,
        style = Stroke(width = radius * 0.009f),
    )

    withTransform({
        rotate(degrees = dialAngle, pivot = center)
    }) {
        val outerR = radius * 0.94f
        for (i in 0 until 72) {
            val angle = (i * 5.0) * PI / 180.0
            val isMajor = i % 6 == 0
            val inner = outerR - if (isMajor) radius * 0.048f else radius * 0.028f
            val outer = outerR + radius * 0.042f
            drawLine(
                color = if (isMajor) colors.primary else colors.onSurfaceVariant,
                start = Offset(center.x + (cos(angle) * inner).toFloat(), center.y + (sin(angle) * inner).toFloat()),
                end = Offset(center.x + (cos(angle) * outer).toFloat(), center.y + (sin(angle) * outer).toFloat()),
                strokeWidth = if (isMajor) radius * 0.012f else radius * 0.007f,
                cap = StrokeCap.Round,
            )
        }
    }

    drawCircle(color = colors.secondaryContainer, radius = radius * 0.72f, center = center, style = Stroke(width = radius * 0.1f))
    drawCircle(brush = metallicBrush, radius = radius * 0.72f, center = center, style = Stroke(width = radius * 0.055f))
    withTransform({
        rotate(degrees = -dialAngle * 0.65f, pivot = center)
    }) {
        for (i in 0 until 12) {
            val angle = (i * 30.0) * PI / 180.0
            val r = radius * 0.72f
            drawCircle(
                color = if (i == 0) colors.primary else colors.onSurfaceVariant,
                radius = if (i == 0) radius * 0.022f else radius * 0.013f,
                center = Offset(center.x + (cos(angle) * r).toFloat(), center.y + (sin(angle) * r).toFloat()),
            )
        }
    }

    drawCircle(color = colors.tertiaryContainer, radius = radius * 0.53f, center = center, style = Stroke(width = radius * 0.085f))
    withTransform({
        rotate(degrees = dialAngle * 1.4f, pivot = center)
    }) {
        for (i in 0 until 24) {
            val angle = (i * 15.0) * PI / 180.0
            val inner = radius * 0.505f
            val outer = radius * 0.555f
            drawLine(
                color = colors.onSurfaceVariant,
                start = Offset(center.x + (cos(angle) * inner).toFloat(), center.y + (sin(angle) * inner).toFloat()),
                end = Offset(center.x + (cos(angle) * outer).toFloat(), center.y + (sin(angle) * outer).toFloat()),
                strokeWidth = radius * 0.009f,
                cap = StrokeCap.Round,
            )
        }
    }

    drawLine(
        color = colors.primary,
        start = Offset(center.x, center.y - radius * 1.09f),
        end = Offset(center.x, center.y - radius * 1.015f),
        strokeWidth = radius * 0.022f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawLockCoreEmblem(
    radius: Float,
    center: Offset,
    colors: StageColors,
    brushes: LockCoreBrushes,
) {
    drawCircle(brush = brushes.coreGlow, radius = radius * 0.48f, center = center)
    drawCircle(brush = brushes.coreDisc, radius = radius * 0.4f, center = center)

    val shackleRadius = radius * 0.14f
    val shackleTop = center.y - radius * 0.24f
    drawArc(
        color = colors.onSurfaceVariant,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(center.x - shackleRadius, shackleTop - shackleRadius),
        size = Size(shackleRadius * 2f, shackleRadius * 2f),
        style = Stroke(width = radius * 0.055f, cap = StrokeCap.Round),
    )

    val bodyW = radius * 0.42f
    val bodyH = radius * 0.32f
    val bodyLeft = center.x - bodyW / 2f
    val bodyTop = shackleTop + radius * 0.02f
    drawRoundRect(
        color = colors.primaryContainer,
        topLeft = Offset(bodyLeft, bodyTop),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(radius * 0.075f),
    )
    drawCircle(
        color = colors.primary,
        radius = radius * 0.045f,
        center = Offset(center.x, bodyTop + bodyH * 0.38f),
    )
    drawRoundRect(
        color = colors.onPrimaryContainer,
        topLeft = Offset(center.x - radius * 0.022f, bodyTop + bodyH * 0.40f),
        size = Size(radius * 0.044f, bodyH * 0.32f),
        cornerRadius = CornerRadius(radius * 0.02f),
    )
}

@Composable
private fun ByteMatrixStage(
    component: CipherComponent,
    sourceSample: CipherByteSample?,
    hasOutput: Boolean,
    outputEntropy: Double?,
    outputBytes: ByteArray?,
    cols: Int,
    rows: Int,
    colors: StageColors,
    tiltState: CipherTiltState,
    avalancheProgress: Animatable<Float, *>,
    rippleProgress: Animatable<Float, *>,
    matrixRevision: MutableIntState,
    matrixTransition: MatrixTransition,
    stageContentDescription: String,
    isImmersive: Boolean,
    showBottomInfo: Boolean,
    showSecondaryInfo: Boolean,
    topReserve: Dp,
    bottomReserve: Dp,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val cellCount = cols * rows
    val displayBytes = if (hasOutput) outputBytes else sourceSample?.bytes
    val targetValues = remember(displayBytes, cellCount) {
        IntArray(cellCount) { index ->
            val src = displayBytes
            if (src == null || src.isEmpty()) 0
            else src[(index.toLong() * src.size / cellCount).toInt().coerceIn(0, src.lastIndex)].toInt() and 0xFF
        }
    }

    val lastHandledOperation = remember { mutableLongStateOf(component.operationCount) }
    LaunchedEffect(targetValues, component.operationCount) {
        val isNewSuccess = component.operationCount != lastHandledOperation.longValue &&
            component.lastOperationSuccess == true
        lastHandledOperation.longValue = component.operationCount

        if (matrixTransition.to.isEmpty() || !isNewSuccess) {
            if (matrixTransition.to !== targetValues) {
                avalancheProgress.snapTo(1f)
                matrixTransition.from = targetValues
                matrixTransition.to = targetValues
                matrixRevision.intValue++
            }
        } else {
            if (matrixTransition.to !== targetValues) {
                matrixTransition.from = matrixTransition.to
                matrixTransition.to = targetValues
            }
            matrixRevision.intValue++
            avalancheProgress.snapTo(0f)
            avalancheProgress.animateTo(1f, tween(durationMillis = 450, easing = LinearEasing))
            matrixTransition.from = matrixTransition.to
        }
    }

    val initialCipher = remember { component.cipherType }
    LaunchedEffect(component.cipherType) {
        if (component.cipherType == initialCipher) return@LaunchedEffect
        rippleProgress.snapTo(0f)
        rippleProgress.animateTo(1f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
    }

    val colorTable = remember(colors) { matrixPalette(colors) }
    val density = LocalDensity.current

    val entropy = if (hasOutput) (outputEntropy ?: 0.0) else (sourceSample?.entropy ?: 0.0)
    val entropyText = remember(entropy) { String.format(Locale.getDefault(), "%.2f", entropy) }
    val sizeBytes = if (hasOutput) (outputBytes?.size?.toLong() ?: 0L) else sourceSample?.sizeBytes
    val humanSize = if (sizeBytes != null && sizeBytes > 0L) rememberHumanFileSize(sizeBytes) else null
    val entropyLabel = stringResource(CoreR.string.ui_cipher_stage_entropy)
    val bitUnit = stringResource(CoreR.string.ui_cipher_stage_bit_per_byte)
    val sourceLabel = stringResource(
        if (hasOutput) CoreR.string.ui_cipher_stage_result_bytes else CoreR.string.ui_cipher_stage_original_bytes
    )
    val capLabel = stringResource(CoreR.string.ui_cipher_stage_sample_cap)
    val ecbLabel = stringResource(CoreR.string.ui_cipher_stage_ecb_note)
    val showEcbInline = showSecondaryInfo && CipherAlgorithmCatalog.isEcb(component.cipherType)

    Box(modifier = modifier) {
        GlassSurface(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            shape = MaterialTheme.shapes.extraLarge,
            style = GlassStyle.Thin,
            color = colors.surfaceLow,
            borderWidth = 0.dp,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics(mergeDescendants = true) {
                        contentDescription = stageContentDescription
                    }
                    .graphicsLayer {
                        cameraDistance = 14f * density.density
                        rotationX = tiltState.rotationX.floatValue
                        rotationY = tiltState.rotationY.floatValue
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { tiltState.stopSprings() },
                            onDragEnd = { tiltState.springBackTilt(scope) },
                            onDragCancel = { tiltState.springBackTilt(scope) },
                        ) { _, dragAmount ->
                            tiltState.rotationX.floatValue =
                                (tiltState.rotationX.floatValue - dragAmount.y * 0.06f).coerceIn(-18f, 18f)
                            tiltState.rotationY.floatValue =
                                (tiltState.rotationY.floatValue + dragAmount.x * 0.06f).coerceIn(-18f, 18f)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp)
                        .padding(top = topReserve, bottom = bottomReserve),
                ) {
                    val gap = size.minDimension * 0.007f
                    val cellW = (size.width - (cols - 1) * gap) / cols
                    val cellH = (size.height - (rows - 1) * gap) / rows
                    val cellSide = min(cellW, cellH).coerceAtLeast(1f)
                    val gridW = cols * cellSide + (cols - 1) * gap
                    val gridH = rows * cellSide + (rows - 1) * gap
                    val startX = (size.width - gridW) / 2f
                    val startY = (size.height - gridH) / 2f
                    val corner = CornerRadius(cellSide * 0.3f)

                    val av = avalancheProgress.value
                    val rip = rippleProgress.value
                    @Suppress("UNUSED_VARIABLE")
                    val rev = matrixRevision.intValue
                    val fromArr = matrixTransition.from
                    val toArr = matrixTransition.to
                    val table = colorTable.argb

                    for (row in 0 until rows) {
                        for (col in 0 until cols) {
                            val index = row * cols + col
                            val toByte = if (index < toArr.size) toArr[index] else targetValues[index]
                            val fromByte = if (index < fromArr.size) fromArr[index] else toByte

                            val delay = ((col + row).toFloat() / (cols + rows)) * 0.45f
                            val localT = ((av - delay) / (1f - delay)).coerceIn(0f, 1f)
                            val eased = 1f - (1f - localT) * (1f - localT)

                            val baseColor = lerp(Color(table[fromByte]), Color(table[toByte]), eased)
                            val distance = kotlin.math.hypot(col - cols * 0.5f, row - rows * 0.5f)
                            val ringRadius = rip * (cols + rows) * 0.6f
                            val ringBand = (1f - abs(distance - ringRadius) / 5f).coerceIn(0f, 1f)
                            val rippleBoost = if (rip < 1f) ringBand * 0.65f else 0f

                            val valueFactor = 0.62f + 0.38f * (toByte / 255f)
                            val cellSize = cellSide * (valueFactor * (1f - 0.12f * sin(localT * PI.toFloat())) + 0.12f * rippleBoost)
                            val cx = startX + col * (cellSide + gap) + cellSide / 2f
                            val cy = startY + row * (cellSide + gap) + cellSide / 2f

                            val highlight = if (rippleBoost > 0f) lerp(baseColor, colors.primary, rippleBoost) else baseColor
                            drawRoundRect(
                                color = highlight,
                                topLeft = Offset(cx - cellSize / 2f, cy - cellSize / 2f),
                                size = Size(cellSize, cellSize),
                                cornerRadius = corner,
                            )
                        }
                    }
                }
            }
        }

        if (showBottomInfo) {
            GlassSurface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .then(if (isImmersive) Modifier.navigationBarsPadding() else Modifier)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                style = GlassStyle.Regular,
                color = colors.surfaceHigh,
                shape = MaterialTheme.shapes.large,
                borderWidth = 0.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "$entropyLabel $entropyText",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = bitUnit,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        if (humanSize != null) {
                            Text(
                                text = " · $humanSize",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (showSecondaryInfo) {
                        Text(
                            text = buildString {
                                append(sourceLabel)
                                append(" · ")
                                append(capLabel)
                                if (showEcbInline) {
                                    append(" · ")
                                    append(ecbLabel)
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (showEcbInline) colors.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
