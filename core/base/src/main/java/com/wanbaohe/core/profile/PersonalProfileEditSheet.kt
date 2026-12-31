package com.wanbaohe.core.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccessTime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.wanbaohe.base.ui.picker.ChineseDatePickerDialog
import com.wanbaohe.base.ui.picker.ChineseTimePickerDialog
import com.wanbaohe.core.interfaces.profile.LocalPersonalProfile
import com.wanbaohe.core.interfaces.profile.LocalPersonalProfileStore
import com.wanbaohe.core.interfaces.profile.PersonalGender
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import dagger.hilt.android.EntryPointAccessors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun rememberLocalPersonalProfileStore(): LocalPersonalProfileStore {
    val appContext = LocalContext.current.applicationContext
    return remember(appContext) {
        EntryPointAccessors.fromApplication(
            appContext,
            LocalPersonalProfileEntryPoint::class.java,
        ).personalProfileStore()
    }
}

/**
 * 格式化本地档案摘要，供「我的」或用户资料卡片一行展示。
 */
fun formatLocalProfileSummary(
    profile: LocalPersonalProfile,
    notSetLabel: String,
    maleLabel: String,
    femaleLabel: String,
): String {
    val parts = buildList {
        when (profile.gender) {
            PersonalGender.MALE -> add(maleLabel)
            PersonalGender.FEMALE -> add(femaleLabel)
            PersonalGender.UNSET -> Unit
        }
        if (profile.hasBirthDate) {
            val base = "%04d-%02d-%02d".format(profile.birthYear, profile.birthMonth, profile.birthDay)
            val withHour = profile.birthHour?.let { "$base %02d:00".format(it) } ?: base
            add(withHour)
        }
        profile.heightCm?.let { add("${formatCleanNumber(it)}cm") }
        profile.weightKg?.let { add("${formatCleanNumber(it)}kg") }
        if (profile.note.isNotBlank() && size < 3) {
            add(profile.note)
        }
    }
    return if (parts.isEmpty()) notSetLabel else parts.joinToString(" · ")
}

fun formatCleanNumber(value: Float): String =
    if (value % 1f == 0f) value.toInt().toString() else value.toString()

/**
 * 统一的纯本地个人档案编辑弹窗：
 * 承载性别、出生日期/时辰、身高、体重与个人备注，供用户资料页与健康档案等共享编辑。
 */
@Composable
fun PersonalProfileEditSheet(
    visible: Boolean,
    initial: LocalPersonalProfile,
    onDismiss: () -> Unit,
    onSave: (LocalPersonalProfile) -> Unit,
) {
    var gender by remember(visible, initial) { mutableStateOf(initial.gender) }
    var birthYear by remember(visible, initial) { mutableStateOf(initial.birthYear) }
    var birthMonth by remember(visible, initial) { mutableStateOf(initial.birthMonth) }
    var birthDay by remember(visible, initial) { mutableStateOf(initial.birthDay) }
    var birthHour by remember(visible, initial) { mutableStateOf(initial.birthHour) }

    val heightState = rememberTextFieldState(
        initialText = initial.heightCm?.let(::formatCleanNumber).orEmpty(),
    )
    val weightState = rememberTextFieldState(
        initialText = initial.weightKg?.let(::formatCleanNumber).orEmpty(),
    )
    val noteState = rememberTextFieldState(initialText = initial.note)

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val colorScheme = MaterialTheme.colorScheme
    val invalidText = stringResource(CoreR.string.local_profile_invalid_metrics)
    val savedText = stringResource(CoreR.string.local_profile_saved)

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(CoreR.string.local_profile_title),
        confirmButton = {
            GlassButton(
                onClick = {
                    val hRaw = heightState.text.toString().trim()
                    val wRaw = weightState.text.toString().trim()
                    val parsedHeight = hRaw.takeIf { it.isNotEmpty() }?.toFloatOrNull()
                    val parsedWeight = wRaw.takeIf { it.isNotEmpty() }?.toFloatOrNull()
                    val valid = (hRaw.isEmpty() || (parsedHeight != null && parsedHeight in 50f..300f)) &&
                        (wRaw.isEmpty() || (parsedWeight != null && parsedWeight in 2f..500f))
                    if (!valid) {
                        AppToastHost.showToast(invalidText)
                        return@GlassButton
                    }
                    onSave(
                        LocalPersonalProfile(
                            gender = gender,
                            birthYear = birthYear,
                            birthMonth = birthMonth,
                            birthDay = birthDay,
                            birthHour = if (birthYear != null) birthHour else null,
                            ageOverride = if (birthYear != null) null else initial.ageOverride,
                            heightCm = parsedHeight,
                            weightKg = parsedWeight,
                            note = noteState.text.toString().trim(),
                        )
                    )
                    AppToastHost.showToast(savedText)
                    onDismiss()
                },
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineCheckCircleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(text = stringResource(CoreR.string.button_confirm))
            }
        },
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(CoreR.string.local_profile_privacy_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                )

                // 性别
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(CoreR.string.local_profile_gender),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                    )
                    GlassSegmentedButtonRow(
                        options = PersonalGender.entries,
                        selectedOption = gender,
                        onOptionSelected = { gender = it },
                        modifier = Modifier.fillMaxWidth(),
                        rowStyle = GlassStyle.Thin,
                        selectedStyle = GlassStyle.Thick,
                        rowBorderWidth = 0.dp,
                        buttonBorderWidth = 0.dp,
                        label = { g ->
                            val res = when (g) {
                                PersonalGender.UNSET -> CoreR.string.local_profile_gender_unset
                                PersonalGender.MALE -> CoreR.string.local_profile_gender_male
                                PersonalGender.FEMALE -> CoreR.string.local_profile_gender_female
                            }
                            Text(
                                text = stringResource(res),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }

                // 出生公历日期
                GlassCard(
                    onClick = { showDatePicker = true },
                    style = GlassStyle.Thin,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
                    borderWidth = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineCalendar,
                                contentDescription = null,
                                tint = colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text(
                                    text = stringResource(CoreR.string.local_profile_birth_date),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = if (birthYear != null && birthMonth != null && birthDay != null) {
                                        "%04d-%02d-%02d".format(birthYear, birthMonth, birthDay)
                                    } else {
                                        stringResource(CoreR.string.local_profile_not_set)
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onSurface,
                                )
                            }
                        }
                        if (birthYear != null) {
                            GlassIconButton(
                                onClick = {
                                    birthYear = null
                                    birthMonth = null
                                    birthDay = null
                                    birthHour = null
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineClose,
                                    contentDescription = stringResource(CoreR.string.local_profile_clear),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.LineKeyboardArrowRight,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                            )
                        }
                    }
                }

                // 出生时辰（选了出生日期后可选）
                if (birthYear != null) {
                    GlassCard(
                        onClick = { showTimePicker = true },
                        style = GlassStyle.Thin,
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
                        borderWidth = 0.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineAccessTime,
                                    contentDescription = null,
                                    tint = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column {
                                    Text(
                                        text = stringResource(CoreR.string.local_profile_birth_hour),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = birthHour?.let { "%02d:00".format(it) }
                                            ?: stringResource(CoreR.string.local_profile_not_set),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onSurface,
                                    )
                                }
                            }
                            if (birthHour != null) {
                                GlassIconButton(onClick = { birthHour = null }) {
                                    Icon(
                                        imageVector = Icons.Outlined.LineClose,
                                        contentDescription = stringResource(CoreR.string.local_profile_clear),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.LineKeyboardArrowRight,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                                )
                            }
                        }
                    }
                }

                // 身高 & 体重双列
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassOutlinedTextField(
                        state = heightState,
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(CoreR.string.local_profile_height)) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    GlassOutlinedTextField(
                        state = weightState,
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(CoreR.string.local_profile_weight)) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }

                // 个人备注（本地专用）
                GlassOutlinedTextField(
                    state = noteState,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(CoreR.string.local_profile_note)) },
                    placeholder = {
                        Text(
                            text = stringResource(CoreR.string.local_profile_note_placeholder),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 4),
                )
            }
        },
    )

    if (showDatePicker) {
        val initMillis = remember(birthYear, birthMonth, birthDay) {
            runCatching {
                LocalDate.of(
                    (birthYear ?: 1995).coerceIn(1900, 2100),
                    (birthMonth ?: 6).coerceIn(1, 12),
                    (birthDay ?: 15).coerceIn(1, 28),
                ).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.getOrNull()
        }
        ChineseDatePickerDialog(
            initialDateMillis = initMillis,
            onDateSelected = { millis ->
                val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                birthYear = date.year.coerceIn(1900, 2100)
                birthMonth = date.monthValue
                birthDay = date.dayOfMonth
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
            title = stringResource(CoreR.string.local_profile_birth_date),
        )
    }

    if (showTimePicker) {
        ChineseTimePickerDialog(
            initialHour = birthHour ?: 12,
            initialMinute = 0,
            title = stringResource(CoreR.string.local_profile_birth_hour),
            onTimeSelected = { selectedHour, _ ->
                birthHour = selectedHour.coerceIn(0, 23)
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }
}
