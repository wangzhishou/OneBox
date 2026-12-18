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

package com.wanbaohe.decisionwheel.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowDropDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChangeCircle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.wanbaohe.com.color.ColorGenerator
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.BasicEnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.other.DecisionWheelCanvas
import com.wanbaohe.core.ui.widget.other.DecisionWheelItem
import com.wanbaohe.core.ui.widget.other.DecisionWheelPointer
import com.wanbaohe.core.ui.widget.other.DecisionWheelSpinButton
import com.wanbaohe.core.ui.widget.other.computeWheelSectorRanges
import com.wanbaohe.core.ui.widget.other.findWheelSectorIndex
import com.wanbaohe.core.ui.widget.system.OneBoxButtonIcon
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxPillButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.decisionwheel.R
import com.wanbaohe.decisionwheel.component.DecisionWheel
import com.wanbaohe.decisionwheel.component.DecisionWheelSpinComponent
import com.wanbaohe.decisionwheel.component.WheelOption
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2

@Composable
fun DecisionWheelSpinScreen(
    component: DecisionWheelSpinComponent
) {
    val uiState by component.uiState.collectAsState()
    val settings by component.settings.collectAsState()

    val wheel = uiState.currentWheel
    val options = wheel?.options.orEmpty()

    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val copiedMsg = stringResource(R.string.result_copied)

    val rotationAnim = remember { Animatable(component.rotationDeg) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var isAnimating by remember { mutableStateOf(false) }
    val displayRotation = rotationAnim.value + dragOffset

    var spinNonce by remember { mutableIntStateOf(0) }
    var spinVelocity by remember { mutableFloatStateOf(0f) }

    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    var showQuickSwitch by remember { mutableStateOf(false) }
    val segmentPulse = remember { Animatable(0f) }

    val wheelItems = remember(options) {
        options.map {
            DecisionWheelItem(
                label = it.name,
                color = it.color,
                enabled = it.enabled,
                weight = it.weight
            )
        }
    }
    val sectorRanges = remember(options) {
        computeWheelSectorRanges(options.map { it.weight })
    }

    DisposableEffect(Unit) {
        onDispose { component.cancelSpin() }
    }

    LaunchedEffect(spinNonce) {
        if (spinNonce == 0) return@LaunchedEffect

        val velocity = spinVelocity
        val plan = component.planSpin(rotationAnim.value + dragOffset) ?: return@LaunchedEffect

        rotationAnim.snapTo(rotationAnim.value + dragOffset)
        dragOffset = 0f

        val boost = (abs(velocity) / 1000f).coerceIn(0f, 2f)
        val extraTurns = (boost * 3).toInt()
        val targetRotation = plan.targetRotation + extraTurns * 360f
        val durationMillis = (plan.durationMillis * (1f + boost * 0.3f)).toInt()

        isAnimating = true
        selectedIndex = null
        component.startSpinning(durationMillis)

        rotationAnim.animateTo(
            targetValue = targetRotation,
            animationSpec = tween(
                durationMillis = durationMillis,
                easing = DecisionWheelSpinComponent.SPIN_EASING
            )
        )

        isAnimating = false
        component.setRotation(targetRotation)
        selectedIndex = plan.winnerIndex
        AppToastHost.showConfetti()
        component.onSpinSettled(plan.winnerIndex)
    }

    // ─── 按加权扇区边界触发过扇区 tick 触觉 ────────────────────────────────
    val hapticsEnabled = settings.hapticsEnabled
    val latestIsAnimating by rememberUpdatedState(isAnimating)
    val latestRanges by rememberUpdatedState(sectorRanges)
    LaunchedEffect(hapticsEnabled) {
        var lastSector = Int.MIN_VALUE
        snapshotFlow { rotationAnim.value }.collect { value ->
            val ranges = latestRanges
            if (!latestIsAnimating || !hapticsEnabled || ranges.isEmpty()) {
                lastSector = Int.MIN_VALUE
                return@collect
            }
            val pointerAngle = ((360f - (value % 360f)) + 360f) % 360f
            val idx = findWheelSectorIndex(ranges, pointerAngle)
            if (lastSector != Int.MIN_VALUE && idx != lastSector) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            lastSector = idx
        }
    }

    fun requestSpin(flingVelocity: Float = 0f) {
        if (isAnimating || uiState.isSpinning) return
        if (uiState.activeCount < 2) return
        spinVelocity = flingVelocity
        spinNonce++
    }

    val themePrimary = MaterialTheme.colorScheme.primaryContainer
    val firstItemColor = options.firstOrNull()?.color ?: themePrimary
    val (pointerColor, centerButtonColor) = remember(firstItemColor) {
        ColorGenerator.splitComplementaryPair(firstItemColor)
    }
    val pointerContentColor = remember(pointerColor) { ColorGenerator.contentColorFor(pointerColor) }
    val centerButtonContentColor = remember(centerButtonColor) { ColorGenerator.contentColorFor(centerButtonColor) }

    BaseScreen(
        title = stringResource(R.string.decision_wheel_title),
        onGoBack = component::goBack,
        actions = {
            GlassIconButton(onClick = component::openWheelList) {
                Icon(
                    imageVector = Icons.Outlined.LineChangeCircle,
                    contentDescription = stringResource(R.string.switch_wheel),
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = AppTheme.dimens.pageHorizontal)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // 可点标题胶囊：点一下秒切其他转盘，不必退回大厅
            GlassCard(
                onClick = { if (uiState.wheels.isNotEmpty()) showQuickSwitch = true },
                shape = OneBoxDesignSystem.chipShape,
                style = OneBoxDesignSystem.sectionGlassStyle,
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = wheel?.title?.ifBlank { null } ?: stringResource(R.string.my_wheels),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (uiState.wheels.size > 1) {
                        Icon(
                            imageVector = Icons.Outlined.LineArrowDropDown,
                            contentDescription = stringResource(R.string.switch_wheel),
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            if (options.size >= 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.82f)
                        .widthIn(max = 400.dp)
                        .aspectRatio(1f)
                        .wheelDrag(
                            enabled = !isAnimating && !uiState.isSpinning,
                            onDelta = { delta -> dragOffset += delta },
                            onDragEnd = { velocity ->
                                component.setRotation(rotationAnim.value + dragOffset)
                                if (abs(velocity) > 260f) requestSpin(velocity)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    DecisionWheelCanvas(
                        items = wheelItems,
                        rotation = displayRotation,
                        selectedIndex = selectedIndex,
                        highlightAlpha = if (selectedIndex != null) 0.18f else 0f,
                        pulse = segmentPulse.value,
                        onSegmentClick = { index ->
                            if (!isAnimating && !uiState.isSpinning) {
                                selectedIndex = index
                                scope.launch {
                                    segmentPulse.snapTo(0f)
                                    segmentPulse.animateTo(1f, spring(stiffness = Spring.StiffnessMediumLow))
                                    segmentPulse.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    DecisionWheelPointer(
                        color = pointerColor,
                        markerColor = pointerContentColor,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-8).dp)
                    )

                    if (!isAnimating && !uiState.isSpinning) {
                        DecisionWheelSpinButton(
                            onClick = { requestSpin() },
                            containerColor = centerButtonColor,
                            contentColor = centerButtonContentColor,
                            modifier = Modifier.size(80.dp)
                        )
                    }
                }
            } else {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    shape = OneBoxDesignSystem.sectionCardShape,
                    style = OneBoxDesignSystem.sectionGlassStyle,
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (wheel == null) R.string.no_wheels
                                else R.string.delete_option_min_two_tip
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OneSecondaryButton(
                    text = stringResource(R.string.edit_options),
                    onClick = component::openEditor,
                    enabled = wheel != null,
                    leadingIcon = Icons.Outlined.Edit,
                )
            }

            if (options.size >= 2 && uiState.activeCount < 2) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(
                        if (uiState.activeCount == 0) R.string.all_options_drawn
                        else R.string.not_enough_active_options
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center
                )
            }

            val removedCount = options.count { !it.enabled }
            if (removedCount > 0 && settings.removeOnSpin) {
                Spacer(modifier = Modifier.height(8.dp))
                RemovedOptionsBar(
                    removedCount = removedCount,
                    onRestoreAll = component::restoreRemovedOptions
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OptionsPreview(
                options = options,
                selectedIndex = selectedIndex,
                onOptionClick = { selectedIndex = it }
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    ResultDialog(
        option = uiState.settledIndex?.let { options.getOrNull(it) },
        visible = uiState.showResult,
        remaining = uiState.activeCount,
        removeOnSpin = settings.removeOnSpin,
        onDismiss = component::dismissResult,
        onCopy = { name ->
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("decision_wheel_result", name))
            AppToastHost.showToast(copiedMsg)
        },
        onSpinAgain = { requestSpin() },
        onRestoreAll = {
            component.restoreRemovedOptions()
            component.dismissResult()
        }
    )

    QuickSwitchWheelSheet(
        visible = showQuickSwitch,
        wheels = uiState.wheels,
        currentWheelId = wheel?.id,
        onDismiss = { showQuickSwitch = false },
        onSelect = { id ->
            component.switchWheel(id)
            showQuickSwitch = false
        },
        onManageAll = {
            showQuickSwitch = false
            component.openWheelList()
        }
    )
}

@Composable
private fun QuickSwitchWheelSheet(
    visible: Boolean,
    wheels: List<DecisionWheel>,
    currentWheelId: String?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onManageAll: () -> Unit
) {
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(R.string.switch_wheel),
        confirmButton = {
            GlassTextButton(onClick = onManageAll) {
                Text(stringResource(R.string.hub_manage_wheels))
            }
        },
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = OneBoxDesignSystem.screenPadding, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                wheels.forEach { item ->
                    val isCurrent = item.id == currentWheelId
                    GlassCard(
                        onClick = { onSelect(item.id) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = OneBoxDesignSystem.listRowShape,
                        style = OneBoxDesignSystem.sectionGlassStyle,
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.options_count, item.options.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isCurrent) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun ResultDialog(
    option: WheelOption?,
    visible: Boolean,
    remaining: Int,
    removeOnSpin: Boolean,
    onDismiss: () -> Unit,
    onCopy: (String) -> Unit,
    onSpinAgain: () -> Unit,
    onRestoreAll: () -> Unit
) {
    BasicEnhancedAlertDialog(
        visible = visible && option != null,
        onDismissRequest = onDismiss
    ) {
        if (option == null) return@BasicEnhancedAlertDialog
        val optionTextColor = remember(option.color) { ColorGenerator.contentColorFor(option.color) }
        val needsRestore = removeOnSpin && remaining < 2

        Surface(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .fillMaxWidth(),
            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
            color = AppTheme.colors.getContainerSurfaceColor(),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.result_is),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = ThemeCorners(16.dp),
                    color = option.color,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Text(
                        text = option.name,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = optionTextColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp)
                    )
                }

                if (removeOnSpin) {
                    Text(
                        text = if (needsRestore) {
                            stringResource(
                                if (remaining == 0) R.string.all_options_drawn
                                else R.string.not_enough_active_options
                            )
                        } else {
                            stringResource(R.string.remaining_options, remaining)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(onClick = { onCopy(option.name) }) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.copy_result),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    OneSecondaryButton(
                        text = stringResource(R.string.close),
                        leadingIcon = Icons.Outlined.LineClose,
                        onClick = onDismiss,
                    )

                    OneBoxPillButton(
                        text = stringResource(
                            if (needsRestore) R.string.restore_all_action
                            else R.string.spin_again_action
                        ),
                        onClick = if (needsRestore) onRestoreAll else onSpinAgain,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        leadingIcon = {
                            OneBoxButtonIcon(
                                imageVector = Icons.Outlined.Refresh,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RemovedOptionsBar(
    removedCount: Int,
    onRestoreAll: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.removed_options_count, removedCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        GlassTextButton(
            onClick = onRestoreAll,
            contentPadding = PaddingValues(horizontal = 10.dp)
        ) {
            Text(
                text = stringResource(R.string.restore_all_action),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

private fun Modifier.wheelDrag(
    enabled: Boolean,
    onDelta: (Float) -> Unit,
    onDragEnd: (Float) -> Unit
): Modifier = pointerInput(enabled) {
    if (!enabled) return@pointerInput

    val center = Offset(size.width / 2f, size.height / 2f)

    fun angleOf(point: Offset): Float =
        Math.toDegrees(
            atan2(
                (point.y - center.y).toDouble(),
                (point.x - center.x).toDouble()
            )
        ).toFloat()

    var lastAngle: Float? = null
    var lastTime = 0L
    var velocity = 0f

    detectDragGestures(
        onDragStart = { offset ->
            lastAngle = angleOf(offset)
            lastTime = System.currentTimeMillis()
            velocity = 0f
        },
        onDragEnd = {
            onDragEnd(velocity)
            lastAngle = null
        },
        onDragCancel = { lastAngle = null },
        onDrag = { change, _ ->
            val angle = angleOf(change.position)
            val previous = lastAngle
            if (previous != null) {
                var delta = angle - previous
                if (delta > 180f) delta -= 360f
                if (delta < -180f) delta += 360f

                val now = System.currentTimeMillis()
                val dt = (now - lastTime).coerceAtLeast(1)
                velocity = velocity * 0.6f + (delta / dt) * 1000f * 0.4f
                lastTime = now

                onDelta(delta)
            }
            lastAngle = angle
        }
    )
}

private val removedOptionColor = Color(0xFF9E9E9E)

@Composable
private fun OptionsPreview(
    options: List<WheelOption>,
    selectedIndex: Int?,
    onOptionClick: (Int) -> Unit
) {
    FlexBox(
        modifier = Modifier.fillMaxWidth(0.85f),
        config = {
            wrap(FlexWrap.Wrap)
            columnGap(8.dp)
            justifyContent(FlexJustifyContent.Center)
            rowGap(8.dp)
        },
    ) {
        options.forEachIndexed { index, option ->
            OptionChip(
                option = option,
                isSelected = selectedIndex == index,
                onClick = { onOptionClick(index) }
            )
        }
    }
}

@Composable
private fun OptionChip(
    option: WheelOption,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val baseColor = if (option.enabled) option.color else removedOptionColor
    val background by animateColorAsState(
        targetValue = if (isSelected) baseColor else baseColor.copy(alpha = 0.92f),
        animationSpec = tween(durationMillis = 200),
        label = "option_chip_bg"
    )
    val contentColor = ColorGenerator.contentColorFor(background)
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.06f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "option_chip_scale"
    )

    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                onClick = onClick,
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        color = background,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Text(
                text = option.name + if (option.weight != 1f) " ×${option.weight.trim()}" else "",
                color = contentColor.copy(alpha = if (option.enabled) 1f else 0.65f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                textDecoration = if (option.enabled) null else TextDecoration.LineThrough
            )
        }
    }
}

private fun Float.trim(): String =
    if (this % 1f == 0f) toInt().toString() else String.format(Locale.US, "%.1f", this)
