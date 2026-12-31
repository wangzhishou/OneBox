package com.wanbaohe.profile.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccessTime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBarChart
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompass
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineProfile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSingleEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.wanbaohe.core.interfaces.profile.LocalPersonalProfile
import com.wanbaohe.core.interfaces.profile.PersonalGender
import com.wanbaohe.core.profile.PersonalProfileEditSheet
import com.wanbaohe.core.profile.formatCleanNumber
import com.wanbaohe.core.profile.rememberLocalPersonalProfileStore
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import java.util.Locale

private data class LinkedFeatureChipSpec(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

/**
 * 本地个人档案独立页：
 * - 纯本地存储（不上传云端），集中管理生辰、性别/身高/体重与个人备注；
 * - 每个维度卡片下方提供可点击的功能 Chip，清楚展示数据用途并支持一键直达对应模块。
 */
@Composable
fun LocalPersonalProfileScreen(
    onGoBack: () -> Unit,
    onNavigate: (Screen) -> Unit,
) {
    val profileStore = rememberLocalPersonalProfileStore()
    val profile by profileStore.profile.collectAsState()
    var showEditSheet by remember { mutableStateOf(false) }

    val notSet = stringResource(R.string.local_profile_not_set)
    val genderLabel = when (profile.gender) {
        PersonalGender.MALE -> stringResource(R.string.local_profile_gender_male)
        PersonalGender.FEMALE -> stringResource(R.string.local_profile_gender_female)
        PersonalGender.UNSET -> notSet
    }
    val birthDateText = if (profile.hasBirthDate) {
        "%04d-%02d-%02d".format(profile.birthYear, profile.birthMonth, profile.birthDay)
    } else {
        notSet
    }
    val birthHourText = profile.birthHour?.let { "%02d:00".format(it) } ?: notSet
    val heightText = profile.heightCm?.let { "${formatCleanNumber(it)} cm" } ?: notSet
    val weightText = profile.weightKg?.let { "${formatCleanNumber(it)} kg" } ?: notSet
    val bmiValue = remember(profile.heightCm, profile.weightKg) {
        val h = profile.heightCm
        val w = profile.weightKg
        if (h != null && w != null && h > 50f && w > 2f) {
            val hm = h / 100f
            w / (hm * hm)
        } else {
            null
        }
    }

    val birthChips = listOf(
        LinkedFeatureChipSpec(
            label = stringResource(R.string.chinese_zodiac_title),
            icon = Icons.Outlined.LineCompass,
            onClick = { onNavigate(Screen.ChineseZodiac(year = profile.birthYear)) },
        ),
        LinkedFeatureChipSpec(
            label = stringResource(R.string.constellation_title),
            icon = Icons.Outlined.LineStar,
            onClick = {
                val signKey = if (profile.hasBirthDate) {
                    solarSignKey(profile.birthMonth!!, profile.birthDay!!)
                } else {
                    null
                }
                onNavigate(
                    Screen.Constellation(
                        signKey = signKey,
                        modeKey = if (profile.hasBirthDate) "ring" else null,
                    )
                )
            },
        ),
        LinkedFeatureChipSpec(
            label = stringResource(R.string.bazi),
            icon = Icons.Outlined.LineMagic,
            onClick = {
                onNavigate(
                    Screen.Calendar(
                        type = Screen.Calendar.Type.BaZi(
                            year = profile.birthYear ?: -1,
                            month = profile.birthMonth ?: -1,
                            day = profile.birthDay ?: -1,
                            hour = profile.birthHour ?: -1,
                        )
                    )
                )
            },
        ),
        LinkedFeatureChipSpec(
            label = stringResource(R.string.lifetime),
            icon = Icons.Outlined.LineAccessTime,
            onClick = { onNavigate(Screen.LifeTime) },
        ),
    )

    val healthChips = listOf(
        LinkedFeatureChipSpec(
            label = stringResource(R.string.record_center),
            icon = Icons.Outlined.LineBarChart,
            onClick = { onNavigate(Screen.RecordCenter()) },
        ),
    )

    val noteChips = listOf(
        LinkedFeatureChipSpec(
            label = stringResource(R.string.record_center),
            icon = Icons.Outlined.LineBarChart,
            onClick = { onNavigate(Screen.RecordCenter()) },
        ),
        LinkedFeatureChipSpec(
            label = stringResource(R.string.profile_item_daily_whisper),
            icon = Icons.Outlined.LineAutoFix,
            onClick = { onNavigate(Screen.DailyWhisper) },
        ),
        LinkedFeatureChipSpec(
            label = stringResource(R.string.ai_chat_title),
            icon = Icons.Outlined.LineAiChat,
            onClick = { onNavigate(Screen.AiChatScreen()) },
        ),
    )

    BaseScreen(
        title = stringResource(R.string.local_profile_title),
        onGoBack = onGoBack,
        supportGlassEffect = true,
        actions = {
            GlassIconButton(onClick = { showEditSheet = true }) {
                Icon(
                    imageVector = Icons.Outlined.LineSingleEdit,
                    contentDescription = stringResource(R.string.edit),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                horizontal = AppTheme.dimens.pageHorizontal,
                vertical = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Hero 概览卡
            item(key = "hero", contentType = "hero") {
                ProfileHeroCard(
                    profile = profile,
                    genderLabel = genderLabel,
                    bmiValue = bmiValue,
                    onEdit = { showEditSheet = true },
                )
            }

            // 2. 生辰档案卡片
            item(key = "birth_section", contentType = "section") {
                ProfileSectionCard(
                    title = stringResource(R.string.local_profile_section_birth),
                    icon = Icons.Outlined.LineCalendar,
                    chips = birthChips,
                    onEdit = { showEditSheet = true },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricTile(
                            label = stringResource(R.string.local_profile_birth_date),
                            value = birthDateText,
                            isSet = profile.hasBirthDate,
                            modifier = Modifier.weight(1.3f),
                        )
                        MetricTile(
                            label = stringResource(R.string.local_profile_birth_hour),
                            value = birthHourText,
                            isSet = profile.birthHour != null,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 3. 身体与健康档案卡片
            item(key = "health_section", contentType = "section") {
                ProfileSectionCard(
                    title = stringResource(R.string.local_profile_section_health),
                    icon = Icons.Outlined.LineBarChart,
                    chips = healthChips,
                    onEdit = { showEditSheet = true },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MetricTile(
                                label = stringResource(R.string.local_profile_gender),
                                value = genderLabel,
                                isSet = profile.gender != PersonalGender.UNSET,
                                modifier = Modifier.weight(1f),
                            )
                            MetricTile(
                                label = stringResource(R.string.local_profile_height),
                                value = heightText,
                                isSet = profile.heightCm != null,
                                modifier = Modifier.weight(1f),
                            )
                            MetricTile(
                                label = stringResource(R.string.local_profile_weight),
                                value = weightText,
                                isSet = profile.weightKg != null,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (bmiValue != null) {
                            BmiHighlightBar(bmi = bmiValue)
                        }
                    }
                }
            }

            // 4. 个人备注卡片
            item(key = "note_section", contentType = "section") {
                ProfileSectionCard(
                    title = stringResource(R.string.local_profile_section_note),
                    icon = Icons.Outlined.LineNote,
                    chips = noteChips,
                    onEdit = { showEditSheet = true },
                ) {
                    GlassSurface(
                        style = GlassStyle.Thin,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        borderWidth = 0.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = profile.note.ifBlank { stringResource(R.string.local_profile_note_placeholder) },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (profile.note.isNotBlank()) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }
                }
            }

            item(key = "bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    PersonalProfileEditSheet(
        visible = showEditSheet,
        initial = profile,
        onDismiss = { showEditSheet = false },
        onSave = profileStore::save,
    )
}

@Composable
private fun ProfileHeroCard(
    profile: LocalPersonalProfile,
    genderLabel: String,
    bmiValue: Float?,
    onEdit: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val age = profile.effectiveAge
    val badges = buildList {
        if (profile.gender != PersonalGender.UNSET) add(genderLabel)
        if (age != null) add(stringResource(R.string.local_profile_age_fmt, age))
        if (bmiValue != null) add("${stringResource(R.string.local_profile_bmi_label)} ${String.format(Locale.US, "%.1f", bmiValue)}")
    }

    GlassCard(
        onClick = onEdit,
        style = GlassStyle.Medium,
        shape = RoundedCornerShape(26.dp),
        borderWidth = 0.dp,
        colors = tintedGlassCardColors(colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colorScheme.surface.copy(alpha = 0.36f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineProfile,
                        contentDescription = null,
                        tint = colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = if (profile.isSet) {
                            stringResource(R.string.local_profile_title)
                        } else {
                            stringResource(R.string.local_profile_empty_hero)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineLock,
                            contentDescription = null,
                            tint = colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(R.string.local_profile_only_local_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }
                GlassSurface(
                    style = GlassStyle.Thin,
                    shape = CircleShape,
                    color = colorScheme.surface,
                    borderWidth = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineSingleEdit,
                            contentDescription = null,
                            tint = colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.edit),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            if (badges.isNotEmpty()) {
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        justifyContent(FlexJustifyContent.Start)
                        columnGap(8.dp)
                        rowGap(6.dp)
                    },
                ) {
                    badges.forEach { badge ->
                        GlassSurface(
                            style = GlassStyle.Thin,
                            shape = CircleShape,
                            color = colorScheme.surface,
                            borderWidth = 0.dp,
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.local_profile_privacy_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun ProfileSectionCard(
    title: String,
    icon: ImageVector,
    chips: List<LinkedFeatureChipSpec>,
    onEdit: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    GlassCard(
        onClick = onEdit,
        style = GlassStyle.Regular,
        shape = RoundedCornerShape(24.dp),
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                    )
                }
                Text(
                    text = stringResource(R.string.local_profile_tap_to_edit),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onPrimaryContainer,
                )
            }

            content()

            // 已联动功能 Chip 区
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.local_profile_used_in),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                )
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        justifyContent(FlexJustifyContent.Start)
                        columnGap(8.dp)
                        rowGap(8.dp)
                    },
                ) {
                    chips.forEach { chip ->
                        LinkedFeatureChip(spec = chip)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    isSet: Boolean,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    GlassSurface(
        style = GlassStyle.Thin,
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surfaceContainerLow,
        borderWidth = 0.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isSet) FontWeight.Bold else FontWeight.Normal,
                color = if (isSet) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BmiHighlightBar(bmi: Float) {
    val colorScheme = MaterialTheme.colorScheme
    val (statusRes, container, content) = when {
        bmi < 18.5f -> Triple(R.string.local_profile_bmi_underweight, colorScheme.secondaryContainer, colorScheme.onSecondaryContainer)
        bmi < 24.0f -> Triple(R.string.local_profile_bmi_normal, colorScheme.primaryContainer, colorScheme.onPrimaryContainer)
        bmi < 28.0f -> Triple(R.string.local_profile_bmi_overweight, colorScheme.tertiaryContainer, colorScheme.onTertiaryContainer)
        else -> Triple(R.string.local_profile_bmi_obese, colorScheme.errorContainer, colorScheme.onErrorContainer)
    }
    GlassSurface(
        style = GlassStyle.Thin,
        shape = RoundedCornerShape(14.dp),
        color = container,
        borderWidth = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.local_profile_bmi_label),
                style = MaterialTheme.typography.labelMedium,
                color = content,
            )
            Text(
                text = "${String.format(Locale.US, "%.1f", bmi)} · ${stringResource(statusRes)}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = content,
            )
        }
    }
}

@Composable
private fun LinkedFeatureChip(spec: LinkedFeatureChipSpec) {
    val colorScheme = MaterialTheme.colorScheme
    GlassSurface(
        style = GlassStyle.Thin,
        shape = CircleShape,
        color = colorScheme.secondaryContainer,
        borderWidth = 0.dp,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = spec.onClick),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = spec.icon,
                contentDescription = null,
                tint = colorScheme.onSecondaryContainer,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = spec.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Outlined.LineKeyboardArrowRight,
                contentDescription = null,
                tint = colorScheme.onSecondaryContainer.copy(alpha = 0.72f),
                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
            )
        }
    }
}

private fun solarSignKey(month: Int, day: Int): String = when {
    (month == 3 && day >= 21) || (month == 4 && day <= 19) -> "aries"
    (month == 4 && day >= 20) || (month == 5 && day <= 20) -> "taurus"
    (month == 5 && day >= 21) || (month == 6 && day <= 21) -> "gemini"
    (month == 6 && day >= 22) || (month == 7 && day <= 22) -> "cancer"
    (month == 7 && day >= 23) || (month == 8 && day <= 22) -> "leo"
    (month == 8 && day >= 23) || (month == 9 && day <= 22) -> "virgo"
    (month == 9 && day >= 23) || (month == 10 && day <= 23) -> "libra"
    (month == 10 && day >= 24) || (month == 11 && day <= 22) -> "scorpio"
    (month == 11 && day >= 23) || (month == 12 && day <= 21) -> "sagittarius"
    (month == 12 && day >= 22) || (month == 1 && day <= 19) -> "capricorn"
    (month == 1 && day >= 20) || (month == 2 && day <= 18) -> "aquarius"
    else -> "pisces"
}
