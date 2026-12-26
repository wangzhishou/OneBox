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

package com.shifenmiao.marquee.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.R as ResR
import com.shifenmiao.marquee.activity.MarqueeActivity
import com.shifenmiao.marquee.screen.components.MarqueeFormSectionLabel
import com.shifenmiao.marquee.screen.components.MarqueeFormSliderItem
import com.shifenmiao.marquee.screen.components.MarqueeFormSwitchItem
import com.shifenmiao.marquee.screen.components.ModeSettingsPanel
import com.shifenmiao.marquee.screen.components.PresentationModeSelector
import com.shifenmiao.marquee.screen.ui.MarqueeLampMaterial
import com.shifenmiao.marquee.screen.ui.MarqueeLampStage
import com.shifenmiao.marquee.screen.ui.label
import com.shifenmiao.marquee.screen.ui.rememberMarqueeMoodPalettes
import com.shifenmiao.marquee.screenLogic.MarqueeComponent
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePause
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.wanbaohe.core.ui.widget.color_picker.ColorSelectionRow
import com.wanbaohe.core.ui.widget.color_picker.ColorSelectionRowDefaults
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalIconButton
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible

@Composable
fun MarqueeScreen(
    onGoBack: () -> Unit,
    component: MarqueeComponent,
) {
    val settings by component.marqueeSettingsState.collectAsState()
    val marqueeHistory by component.marqueeHistory.collectAsState()
    val placeholderText = stringResource(id = R.string.app_slogan)
    val stageDesc = stringResource(id = ResR.string.ui_marquee_stage_desc)
    val pauseDesc = stringResource(id = ResR.string.ui_marquee_pause)
    val resumeDesc = stringResource(id = ResR.string.ui_marquee_resume)

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val palettes = rememberMarqueeMoodPalettes()

    var materialName by rememberSaveable { mutableStateOf(MarqueeLampMaterial.NEON.name) }
    val material = runCatching { MarqueeLampMaterial.valueOf(materialName) }
        .getOrDefault(MarqueeLampMaterial.NEON)
    var isPlaying by rememberSaveable { mutableStateOf(true) }
    var pureMode by rememberSaveable { mutableStateOf(false) }
    var selectedPaletteKey by rememberSaveable { mutableStateOf("aurora") }
    var foreground by remember { mutableStateOf(true) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> foreground = true
                Lifecycle.Event.ON_STOP -> foreground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        foreground = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        val defaultWhite = Color.White.toArgb()
        val defaultBlack = Color.Black.toArgb()
        if (settings.marqueeTextColor == defaultWhite && settings.marqueeBackgroundColor == defaultBlack) {
            component.onTextColorChange(palettes.first().textColor)
            component.onBackgroundColorChange(palettes.first().backgroundColor)
        }
    }

    fun togglePlay() {
        isPlaying = !isPlaying
    }

    fun launchClassicFullscreen() {
        focusManager.clearFocus()
        if (settings.marqueeText.isBlank()) {
            component.onTextContentChange(placeholderText)
        }
        component.saveState()
        context.startActivity(
            android.content.Intent(context, MarqueeActivity::class.java)
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BaseScreen(
            title = stringResource(id = R.string.marquee),
            onGoBack = onGoBack,
            isBackHandler = !pureMode,
            supportGlassEffect = true,
            consumeImeInsets = true,
            showNavigationBarsPadding = true,
            actions = {
                GlassIconButton(onClick = { launchClassicFullscreen() }) {
                    Icon(
                        imageVector = Icons.Outlined.LinePlay,
                        contentDescription = stringResource(id = R.string.marquee_preview),
                    )
                }
            },
            bottomBar = {
                if (!WindowInsets.isImeVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            style = GlassStyle.Regular,
                            shape = RoundedCornerShape(24.dp),
                            borderWidth = 0.dp,
                        ) {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val compactDock = maxWidth < 480.dp
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (!compactDock) {
                                        Text(
                                            text = stringResource(ResR.string.ui_marquee_gesture_hint),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }

                                    SoundEffectOnInteraction(enabled = false) {
                                        GlassTonalIconButton(onClick = { togglePlay() }) {
                                            Icon(
                                                imageVector = if (isPlaying) Icons.Outlined.LinePause else Icons.Outlined.LinePlay,
                                                contentDescription = if (isPlaying) pauseDesc else resumeDesc,
                                            )
                                        }

                                        GlassButton(
                                            onClick = {
                                                focusManager.clearFocus()
                                                pureMode = true
                                            },
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.LineFullscreen,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(ResR.string.ui_marquee_pure_mode),
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
            ) {
                val imeVisible = WindowInsets.isImeVisible
                val useSidePanel = maxWidth >= 640.dp && maxWidth > maxHeight
                val sidePanelWidth = if (maxWidth >= 960.dp) 332.dp else 284.dp
                val stageHeight = when {
                    useSidePanel -> maxHeight
                    else -> (maxHeight * 0.34f).coerceIn(160.dp, 340.dp)
                }

                val stageSlotModifier: Modifier
                val inputRowModifier: Modifier
                val formSlotModifier: Modifier
                val showStageInIme = imeVisible && (maxHeight >= 170.dp)

                when {
                    imeVisible -> {
                        inputRowModifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                        stageSlotModifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = 72.dp, bottom = 8.dp, start = 12.dp, end = 12.dp)
                            .fillMaxSize()
                        formSlotModifier = Modifier
                            .align(Alignment.TopStart)
                            .size(0.dp)
                    }

                    useSidePanel -> {
                        inputRowModifier = Modifier
                            .align(Alignment.TopEnd)
                            .width(sidePanelWidth)
                            .padding(start = 7.dp, end = 10.dp, top = 2.dp)
                        stageSlotModifier = Modifier
                            .align(Alignment.TopStart)
                            .width(maxWidth - sidePanelWidth)
                            .fillMaxHeight()
                            .padding(start = 10.dp, end = 7.dp, top = 2.dp, bottom = 8.dp)
                        formSlotModifier = Modifier
                            .align(Alignment.TopEnd)
                            .width(sidePanelWidth)
                            .fillMaxHeight()
                            .padding(top = 68.dp, bottom = 8.dp, start = 7.dp, end = 10.dp)
                    }

                    else -> {
                        inputRowModifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = stageHeight + 12.dp)
                        stageSlotModifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .height(stageHeight)
                        formSlotModifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = stageHeight + 78.dp, bottom = 8.dp, start = 12.dp, end = 12.dp)
                            .fillMaxSize()
                    }
                }

                val formScrollState = rememberScrollState()

                if (!imeVisible || showStageInIme) {
                    key("marquee_stage_slot") {
                        if (!imeVisible) {
                            Column(modifier = stageSlotModifier) {
                                SoundEffectOnInteraction(enabled = false) {
                                    GlassSegmentedButtonRow(
                                        options = MarqueeLampMaterial.entries,
                                        selectedOption = material,
                                        onOptionSelected = { next ->
                                            if (next != material) {
                                                materialName = next.name
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { option ->
                                            Text(
                                                text = option.label(),
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        buttonHeight = 38.dp,
                                        rowStyle = GlassStyle.Regular,
                                        selectedStyle = GlassStyle.Medium,
                                        rowBorderWidth = 0.dp,
                                        buttonBorderWidth = 0.dp,
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))

                                GlassSurface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    style = GlassStyle.Thin,
                                    borderWidth = 0.dp,
                                    shape = RoundedCornerShape(22.dp),
                                ) {
                                    MarqueeLampStage(
                                        settings = settings,
                                        material = material,
                                        fallbackText = placeholderText,
                                        isPlaying = isPlaying,
                                        active = foreground && !pureMode,
                                        primaryColor = primaryColor,
                                        stageContentDescription = stageDesc,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(22.dp)),
                                        onTapStage = { togglePlay() },
                                        onVelocityDelta = { dx ->
                                            val next = (settings.marqueeTextVelocity + dx * 0.75f)
                                                .coerceIn(500f, 2000f)
                                            component.onTextVelocityChange((next * 10).toInt() / 10f)
                                        },
                                        onPinchZoom = { zoom ->
                                            val next = (settings.marqueeTextSize * zoom).coerceIn(50f, 200f)
                                            component.onTextSizeChange((next * 10).toInt() / 10f)
                                        },
                                    )
                                }
                            }
                        } else {
                            GlassSurface(
                                modifier = stageSlotModifier,
                                style = GlassStyle.Thin,
                                borderWidth = 0.dp,
                                shape = RoundedCornerShape(20.dp),
                            ) {
                                MarqueeLampStage(
                                    settings = settings,
                                    material = material,
                                    fallbackText = placeholderText,
                                    isPlaying = isPlaying,
                                    active = foreground && !pureMode,
                                    primaryColor = primaryColor,
                                    stageContentDescription = stageDesc,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(20.dp)),
                                    onTapStage = { togglePlay() },
                                    onVelocityDelta = { dx ->
                                        val next = (settings.marqueeTextVelocity + dx * 0.75f).coerceIn(500f, 2000f)
                                        component.onTextVelocityChange((next * 10).toInt() / 10f)
                                    },
                                    onPinchZoom = { zoom ->
                                        val next = (settings.marqueeTextSize * zoom).coerceIn(50f, 200f)
                                        component.onTextSizeChange((next * 10).toInt() / 10f)
                                    },
                                )
                            }
                        }
                    }
                }

                key("marquee_input_row_slot") {
                    Row(
                        modifier = inputRowModifier,
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GlassOutlinedTextField(
                            value = settings.marqueeText,
                            onValueChange = { component.onTextContentChange(it) },
                            modifier = Modifier.weight(1f),
                            placeholder = {
                                Text(
                                    text = placeholderText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            trailingIcon = {
                                if (settings.marqueeText.isNotEmpty()) {
                                    GlassIconButton(
                                        onClick = { component.onTextContentChange("") },
                                        showBackground = false,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LineClose,
                                            contentDescription = stringResource(R.string.settings_close),
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                            singleLine = useSidePanel || imeVisible,
                            minLines = 1,
                            maxLines = if (useSidePanel || imeVisible) 1 else 3,
                            shape = RoundedCornerShape(16.dp),
                        )

                        if (imeVisible) {
                            SoundEffectOnInteraction(enabled = false) {
                                GlassButton(
                                    onClick = {
                                        focusManager.clearFocus()
                                        pureMode = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LineFullscreen,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(ResR.string.ui_marquee_pure_mode),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                if (!imeVisible) {
                    key("marquee_form_slot") {
                        GlassSurface(
                            modifier = formSlotModifier,
                            style = GlassStyle.Thin,
                            borderWidth = 0.dp,
                            shape = RoundedCornerShape(24.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(formScrollState)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (marqueeHistory.isNotEmpty()) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        contentPadding = PaddingValues(0.dp),
                                    ) {
                                        items(marqueeHistory.size, key = { marqueeHistory[it] }) { index ->
                                            val item = marqueeHistory[index]
                                            GlassFilterChip(
                                                selected = settings.marqueeText == item,
                                                onClick = { component.onTextContentChange(item) },
                                                label = {
                                                    Text(
                                                        text = item,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.widthIn(max = 132.dp),
                                                        style = MaterialTheme.typography.labelSmall,
                                                    )
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            )
                                        }
                                    }
                                }

                                MarqueeFormSectionLabel(
                                    text = stringResource(ResR.string.ui_marquee_mode_label),
                                )
                                PresentationModeSelector(
                                    selectedMode = settings.presentationMode,
                                    onModeSelected = { mode ->
                                        if (settings.presentationMode != mode) {
                                            component.onPresentationModeChange(mode)
                                        }
                                    },
                                )

                                ModeSettingsPanel(
                                    marqueeSettings = settings,
                                    onTextSpacingChange = { component.onTextSpacingChange(it) },
                                    onTextVelocityChange = { component.onTextVelocityChange(it) },
                                    onTypewriterCharsPerSecondChange = {
                                        component.onTypewriterCharsPerSecondChange(it)
                                    },
                                    onOneCharHoldMillisChange = { component.onOneCharHoldMillisChange(it) },
                                    onPagedAutoAdvanceEnabledChange = {
                                        component.onPagedAutoAdvanceEnabledChange(it)
                                    },
                                    onPagedIntervalMillisChange = { component.onPagedIntervalMillisChange(it) },
                                    onClockShowSecondsChange = { component.onClockShowSecondsChange(it) },
                                    onClockShowDateChange = { component.onClockShowDateChange(it) },
                                    onClockUse24HourChange = { component.onClockUse24HourChange(it) },
                                    onCountdownSecondsChange = { component.onCountdownSecondsChange(it) },
                                    onCountdownShowMillisChange = { component.onCountdownShowMillisChange(it) },
                                    onBouncingSpeedChange = { component.onBouncingSpeedChange(it) },
                                    saveState = { component.saveState() },
                                )

                                MarqueeFormSliderItem(
                                    label = stringResource(R.string.marquee_text_size),
                                    valueText = "${settings.marqueeTextSize.coerceIn(50f, 200f).toInt()} sp",
                                    value = settings.marqueeTextSize.coerceIn(50f, 200f),
                                    valueRange = 50f..200f,
                                    steps = 15,
                                    onValueChange = { component.onTextSizeChange((it * 10).toInt() / 10f) },
                                    onValueChangeFinished = { component.saveState() },
                                )
                                MarqueeFormSliderItem(
                                    label = stringResource(R.string.marquee_letter_spacing),
                                    valueText = String.format(
                                        java.util.Locale.getDefault(),
                                        "%.1f sp",
                                        settings.letterSpacing,
                                    ),
                                    value = settings.letterSpacing.coerceIn(0f, 20f),
                                    valueRange = 0f..20f,
                                    steps = 19,
                                    onValueChange = { component.onLetterSpacingChange((it * 10).toInt() / 10f) },
                                    onValueChangeFinished = { component.saveState() },
                                )

                                MarqueeFormSwitchItem(
                                    title = stringResource(R.string.marquee_bold),
                                    checked = settings.marqueeBoldEnabled,
                                    onCheckedChange = { component.onBoldEnabledChange(it) },
                                )
                                MarqueeFormSwitchItem(
                                    title = stringResource(R.string.marquee_mirror),
                                    subtitle = stringResource(R.string.marquee_mirror_hint),
                                    checked = settings.marqueeMirrorEnabled,
                                    onCheckedChange = { component.onMirrorEnabledChange(it) },
                                )
                                MarqueeFormSwitchItem(
                                    title = stringResource(R.string.marquee_blink),
                                    checked = settings.marqueeBlinkEnabled,
                                    onCheckedChange = { component.onBlinkEnabledChange(it) },
                                )
                                if (settings.marqueeBlinkEnabled) {
                                    MarqueeFormSliderItem(
                                        label = stringResource(R.string.marquee_blink_speed),
                                        valueText = String.format(
                                            java.util.Locale.getDefault(),
                                            "%.1f",
                                            settings.marqueeBlinkSpeed,
                                        ) + " " + stringResource(R.string.marquee_blink_speed_unit),
                                        value = settings.marqueeBlinkSpeed,
                                        valueRange = 0.5f..5f,
                                        steps = 9,
                                        onValueChange = { component.onBlinkSpeedChange((it * 10).toInt() / 10f) },
                                        onValueChangeFinished = { component.saveState() },
                                    )
                                }
                                MarqueeFormSwitchItem(
                                    title = stringResource(R.string.marquee_background_blink),
                                    checked = settings.backgroundBlinkEnabled,
                                    onCheckedChange = { component.onBackgroundBlinkEnabledChange(it) },
                                )
                                MarqueeFormSwitchItem(
                                    title = stringResource(R.string.marquee_fireworks_background),
                                    checked = settings.fireworksEnabled,
                                    onCheckedChange = { component.onFireworksEnabledChange(it) },
                                )

                                MarqueeFormSectionLabel(
                                    text = stringResource(ResR.string.ui_marquee_palette_label),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    palettes.forEach { palette ->
                                        PaletteSwatch(
                                            label = palette.label,
                                            textColor = palette.textColor,
                                            backgroundColor = palette.backgroundColor,
                                            selected = selectedPaletteKey == palette.key &&
                                                settings.marqueeTextColor == palette.textColor.toArgb(),
                                            onClick = {
                                                selectedPaletteKey = palette.key
                                                component.onTextColorChange(palette.textColor)
                                                component.onBackgroundColorChange(palette.backgroundColor)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                MarqueeFormSectionLabel(
                                    text = stringResource(ResR.string.ui_marquee_custom_colors),
                                )
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(ResR.string.ui_marquee_text_color_short),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    ColorSelectionRow(
                                        defaultColors = ColorSelectionRowDefaults.colorList.asReversed(),
                                        allowAlpha = true,
                                        contentPadding = PaddingValues(0.dp),
                                        value = Color(settings.marqueeTextColor),
                                        onValueChange = {
                                            selectedPaletteKey = "custom"
                                            component.onTextColorChange(it)
                                        },
                                    )
                                }
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(ResR.string.ui_marquee_bg_color_short),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    ColorSelectionRow(
                                        defaultColors = ColorSelectionRowDefaults.colorList.asReversed(),
                                        allowAlpha = true,
                                        contentPadding = PaddingValues(0.dp),
                                        value = Color(settings.marqueeBackgroundColor),
                                        onValueChange = {
                                            selectedPaletteKey = "custom"
                                            component.onBackgroundColorChange(it)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (pureMode) {
            PureMarqueeOverlay(
                settings = settings,
                material = material,
                fallbackText = placeholderText,
                isPlaying = isPlaying,
                foreground = foreground,
                primaryColor = primaryColor,
                onExit = { pureMode = false },
                onTogglePlay = { isPlaying = !isPlaying },
                onVelocityDelta = { dx ->
                    val next = (settings.marqueeTextVelocity + dx * 0.75f).coerceIn(500f, 2000f)
                    component.onTextVelocityChange((next * 10).toInt() / 10f)
                },
                onPinchZoom = { zoom ->
                    val next = (settings.marqueeTextSize * zoom).coerceIn(50f, 200f)
                    component.onTextSizeChange((next * 10).toInt() / 10f)
                },
            )
        }
    }
}

@Composable
private fun PaletteSwatch(
    label: String,
    textColor: Color,
    backgroundColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        onClick = onClick,
        modifier = modifier,
        style = if (selected) GlassStyle.Medium else GlassStyle.Regular,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Unspecified,
        shape = RoundedCornerShape(14.dp),
        borderWidth = 0.dp,
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.horizontalGradient(listOf(backgroundColor, textColor))),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        },
    )
}
