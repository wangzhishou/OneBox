/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.shifenmiao.app.watermarking.presentation.start

import com.t8rin.imagetoolbox.core.resources.icons.line.LineFilterFrames
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSingleEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoAwesomeMosaic
import androidx.compose.ui.text.style.TextAlign
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.app.watermarking.domain.model.WatermarkDocument
import com.shifenmiao.app.watermarking.domain.preset.BuiltinWatermarkPresets
import com.shifenmiao.app.watermarking.domain.preset.WatermarkPreset
import com.shifenmiao.app.watermarking.presentation.components.PresetSchematic
import com.shifenmiao.app.watermarking.presentation.components.presetTypeNames
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraWatermark
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.system.OneBoxBottomActionBar
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.watermark.template.domain.BuiltinTemplateId

/** 按摄影与实用场景起步；默认高亮经典底带，第一时间传达画廊级视觉气质。 */
enum class WatermarkStartTemplate(
    val presetId: String?,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
) {
    LEICA(BuiltinTemplateId.LEICA_CLASSIC.id, R.string.watermark_template_leica, R.string.watermark_template_leica_desc),
    MOUNT(
        BuiltinWatermarkPresets.PHOTO_MOUNT,
        R.string.watermark_photo_mount,
        R.string.watermark_photo_mount_desc,
    ),
    SIGNATURE(
        BuiltinWatermarkPresets.SIGNATURE,
        R.string.watermark_use_signature,
        R.string.watermark_signature_example,
    ),
    DOCUMENT(
        BuiltinWatermarkPresets.DOCUMENT_USE,
        R.string.watermark_use_document,
        R.string.watermark_use_example,
    ),
    REPEAT(BuiltinTemplateId.COPYRIGHT_TILE.id, R.string.watermark_template_repeat, R.string.watermark_template_repeat_desc),
    BLANK(null, R.string.watermark_template_blank, R.string.watermark_template_blank_desc),
    ;

    companion object {
        fun fromPresetId(id: String?): WatermarkStartTemplate =
            entries.firstOrNull { it.presetId == id } ?: LEICA
    }
}

/**
 * 策展画廊式「图片水印」入口页：
 * - 上方大画幅焦点样片台随选中模板平滑淡入，赋予第一眼实体银盐相纸的静谧氛围；
 * - 下方自适应模板矩阵 + 「我的模板」区，宽屏（>=600dp）切换左预览右选单双栏布局；
 * - 底部统一接入 [OneBoxBottomActionBar] 提供「水印相机直拍 ↔ 选择照片精修」双向联动。
 */
@Composable
fun WatermarkStartScreen(
    selectedPresetId: String?,
    onSelect: (String?) -> Unit,
    customPresets: List<WatermarkPreset>,
    lastSignature: String,
    onStart: (WatermarkPreset?) -> Unit,
    onOpenCamera: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedCustomPreset = customPresets.firstOrNull { it.id == selectedPresetId }
    val selectedBuiltin = remember(selectedPresetId, selectedCustomPreset) {
        if (selectedCustomPreset != null) null
        else WatermarkStartTemplate.fromPresetId(selectedPresetId)
    }
    val heroExample = selectedBuiltin?.let { stringResource(it.descriptionRes) }.orEmpty()
    val heroTitle = when {
        selectedCustomPreset != null -> if (selectedCustomPreset.nameRes != 0) {
            stringResource(selectedCustomPreset.nameRes)
        } else {
            selectedCustomPreset.name
        }
        selectedBuiltin != null -> stringResource(selectedBuiltin.titleRes)
        else -> ""
    }
    val heroSubtitle = when {
        selectedCustomPreset != null -> presetTypeNames(selectedCustomPreset)
        else -> heroExample
    }
    val heroPreset = remember(selectedCustomPreset, selectedBuiltin, heroExample, lastSignature) {
        selectedCustomPreset
            ?: selectedBuiltin?.makePreset(
                if (selectedBuiltin == WatermarkStartTemplate.SIGNATURE) {
                    lastSignature.ifBlank { heroExample }
                } else {
                    heroExample
                },
            )
            ?: WatermarkPreset(id = "start_blank", document = WatermarkDocument(elements = emptyList()))
    }
    val startWithSelected: () -> Unit = {
        val selected = WatermarkStartTemplate.fromPresetId(selectedPresetId)
        onStart(
            selectedCustomPreset ?: selected.makePreset(
                if (selected == WatermarkStartTemplate.SIGNATURE) lastSignature else "",
            ),
        )
    }

    val horizontalPadding = AppTheme.dimens.pageHorizontal
    val contentGap = AppTheme.dimens.contentGap.coerceAtMost(16.dp)

    Column(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val windowWidth = maxWidth
            val isWide = windowWidth >= 600.dp
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalPadding, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(contentGap),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center,
                    ) {
                        AtelierHeroStage(
                            preset = heroPreset,
                            title = heroTitle,
                            subtitle = heroSubtitle,
                            stageHeight = (windowWidth * 0.32f).coerceIn(200.dp, 380.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(contentGap, Alignment.CenterVertically),
                    ) {
                        TemplateGalleryGrid(
                            selectedPresetId = selectedPresetId,
                            onSelect = onSelect,
                            customPresets = customPresets,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = horizontalPadding, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(contentGap),
                ) {
                    AtelierHeroStage(
                        preset = heroPreset,
                        title = heroTitle,
                        subtitle = heroSubtitle,
                        stageHeight = (windowWidth * if (LocalDensity.current.fontScale > 1.15f) 0.53f else 0.64f)
                            .coerceIn(168.dp, 330.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TemplateGalleryGrid(
                        selectedPresetId = selectedPresetId,
                        onSelect = onSelect,
                        customPresets = customPresets,
                    )
                }
            }
        }

        OneBoxBottomActionBar(
            primaryText = stringResource(R.string.watermark_start_pick_photo),
            onPrimaryClick = startWithSelected,
            primaryIcon = Icons.Outlined.LineImage,
            secondaryText = stringResource(com.shifenmiao.core.R.string.camera_watermark),
            onSecondaryClick = onOpenCamera,
            secondaryIcon = Icons.Outlined.LineCameraWatermark,
            applyNavigationBarsPadding = true,
        )
    }
}

@Composable
private fun AtelierHeroStage(
    preset: WatermarkPreset,
    title: String,
    subtitle: String,
    stageHeight: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val stageShape = AutoCornersShape(OneBoxDesignSystem.largeRadius)
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AnimatedContent(
            targetState = preset,
            modifier = Modifier.fillMaxWidth().clip(stageShape),
            transitionSpec = { fadeIn(effectsSpec) togetherWith fadeOut(effectsSpec) },
            label = "watermark_hero_stage",
        ) { current ->
            PresetSchematic(preset = current, height = stageHeight, isHero = true)
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TemplateGalleryGrid(
    selectedPresetId: String?,
    onSelect: (String?) -> Unit,
    customPresets: List<WatermarkPreset>,
) {
    val gap = 10.dp

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = if (maxWidth < 330.dp || LocalDensity.current.fontScale > 1.15f) 2 else 3
        val cardWidth = with(LocalDensity.current) {
            ((maxWidth.roundToPx() - gap.roundToPx() * (columns - 1)) / columns).toDp()
        }
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                maxItemsInEachLine(columns)
                columnGap(gap)
                rowGap(gap)
            },
        ) {
            WatermarkStartTemplate.entries.forEach { item ->
                val selected = selectedPresetId == item.presetId
                val colors = MaterialTheme.colorScheme
                val icon = when (item) {
                    WatermarkStartTemplate.LEICA -> Icons.Outlined.LineCameraWatermark
                    WatermarkStartTemplate.MOUNT -> Icons.Outlined.LineFilterFrames
                    WatermarkStartTemplate.SIGNATURE -> Icons.Outlined.LineSingleEdit
                    WatermarkStartTemplate.DOCUMENT -> Icons.Outlined.LineText
                    WatermarkStartTemplate.REPEAT -> Icons.Outlined.LineAutoAwesomeMosaic
                    WatermarkStartTemplate.BLANK -> Icons.Outlined.LineAddCircleOutline
                }
                GlassCard(
                    onClick = { onSelect(item.presetId) },
                    modifier = Modifier.width(cardWidth).semantics { this.selected = selected },
                    shape = AutoCornersShape(OneBoxDesignSystem.mediumRadius),
                    style = if (selected) GlassStyle.Dense else GlassStyle.Thin,
                    colors = if (selected) tintedGlassCardColors(colors.primaryContainer)
                        .copy(contentColor = colors.onPrimaryContainer) else null,
                    borderWidth = 0.dp,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(if (selected) Icons.Outlined.LineCheckCircleOutline else icon, null, Modifier.size(22.dp))
                        Text(
                            text = stringResource(item.titleRes),
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                            minLines = if (columns == 3) 2 else 1,
                        )
                    }
                }
            }
        }
    }

    if (customPresets.isNotEmpty()) {
        Spacer(Modifier.height(4.dp))
        OneBoxSectionHeader(title = stringResource(R.string.watermark_my_templates))
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = if (maxWidth < 320.dp) 1 else 2
            val cardWidth = with(LocalDensity.current) {
                ((maxWidth.roundToPx() - gap.roundToPx() * (columns - 1)) / columns).toDp()
            }
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    maxItemsInEachLine(columns)
                    columnGap(gap)
                    rowGap(gap)
                },
            ) {
                customPresets.forEach { preset ->
                    WatermarkStartCard(
                        preset = preset,
                        title = if (preset.nameRes != 0) {
                            stringResource(preset.nameRes)
                        } else {
                            preset.name
                        },
                        description = presetTypeNames(preset),
                        selected = selectedPresetId == preset.id,
                        onClick = { onSelect(preset.id) },
                        modifier = Modifier.width(cardWidth),
                    )
                }
            }
        }
    }
}

@Composable
private fun WatermarkStartCard(
    preset: WatermarkPreset,
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    GlassCard(
        onClick = onClick,
        modifier = modifier.semantics { this.selected = selected },
        shape = OneBoxDesignSystem.sectionCardShape,
        style = if (selected) GlassStyle.Dense else GlassStyle.Thin,
        borderWidth = 0.dp,
        colors = if (selected) {
            tintedGlassCardColors(colors.primaryContainer)
                .copy(contentColor = colors.onPrimaryContainer)
        } else {
            null
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AutoCornersShape(OneBoxDesignSystem.mediumRadius)),
        ) {
            PresetSchematic(preset = preset, height = 94.dp)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Outlined.LineCheckCircleOutline,
                        contentDescription = stringResource(R.string.watermark_start_selected),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            if (description.isNotEmpty()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) {
                        colors.onPrimaryContainer.copy(alpha = 0.80f)
                    } else {
                        colors.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun WatermarkStartTemplate.makePreset(text: String): WatermarkPreset? = when (this) {
    WatermarkStartTemplate.DOCUMENT, WatermarkStartTemplate.SIGNATURE ->
        BuiltinWatermarkPresets.textPreset(requireNotNull(presetId), titleRes, text)

    else -> presetId?.let(BuiltinWatermarkPresets::findById)
}
