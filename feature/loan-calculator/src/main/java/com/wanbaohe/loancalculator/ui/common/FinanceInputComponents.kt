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

package com.wanbaohe.loancalculator.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.model.money.AppCurrency
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.loancalculator.R
import java.util.Calendar
import java.util.Locale

/**
 * 十进制数值输入过滤（仅允许数字与单个小数点，限制小数位数与总长度）
 */
class DecimalInputTransformation(
    private val maxFractionDigits: Int = 2,
    private val maxLength: Int = 14,
) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val text = asCharSequence()
        if (text.length > maxLength) {
            revertAllChanges()
            return
        }
        var dotCount = 0
        var dotIndex = -1
        for (i in text.indices) {
            val c = text[i]
            when {
                c in '0'..'9' -> Unit
                c == '.' && maxFractionDigits > 0 -> {
                    dotCount++
                    dotIndex = i
                    if (dotCount > 1) {
                        revertAllChanges()
                        return
                    }
                }
                else -> {
                    revertAllChanges()
                    return
                }
            }
        }
        if (dotIndex >= 0 && text.length - dotIndex - 1 > maxFractionDigits) {
            revertAllChanges()
        }
    }
}

/**
 * 正整数输入过滤（用于期数月数）
 */
class IntegerInputTransformation(
    private val maxLength: Int = 4,
) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val text = asCharSequence()
        if (text.length > maxLength) {
            revertAllChanges()
            return
        }
        for (i in text.indices) {
            if (text[i] !in '0'..'9') {
                revertAllChanges()
                return
            }
        }
    }
}

/**
 * 金额输入框（自动跟随当前币种前缀与小数位限制）
 */
@Composable
fun FinanceAmountField(
    label: String,
    state: TextFieldState,
    currency: AppCurrency,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        FieldLabel(label = label, icon = leadingIcon)
        Spacer(Modifier.height(6.dp))
        GlassOutlinedTextField(
            state = state,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            prefix = {
                Text(
                    text = currency.symbol,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            textStyle = MaterialTheme.typography.bodyLarge,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (currency.fractionDigits > 0) KeyboardType.Decimal else KeyboardType.Number,
            ),
            inputTransformation = DecimalInputTransformation(maxFractionDigits = currency.fractionDigits),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

/**
 * 百分比利率/收益率输入框
 */
@Composable
fun FinancePercentField(
    label: String,
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    labelTrailing: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FieldLabel(label = label, icon = leadingIcon)
            labelTrailing?.invoke()
        }
        Spacer(Modifier.height(6.dp))
        GlassOutlinedTextField(
            state = state,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            suffix = {
                Text(
                    text = "%",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            textStyle = MaterialTheme.typography.bodyLarge,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            inputTransformation = DecimalInputTransformation(maxFractionDigits = 3, maxLength = 7),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

/**
 * 期数输入（月数输入框 + 快捷期数筹码）
 */
@Composable
fun FinanceTermField(
    label: String,
    state: TextFieldState,
    quickMonths: List<Int>,
    onSelectMonths: (Int) -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    val currentMonths = state.text.toString().trim().toIntOrNull() ?: 0
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FieldLabel(label = label, icon = leadingIcon)
            if (currentMonths > 0) {
                Text(
                    text = formatTermMonths(currentMonths),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        GlassOutlinedTextField(
            state = state,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = stringResource(R.string.finance_term_months_hint),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            suffix = {
                Text(
                    text = stringResource(R.string.finance_unit_months),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            textStyle = MaterialTheme.typography.bodyLarge,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            inputTransformation = IntegerInputTransformation(maxLength = 4),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        )
        Spacer(Modifier.height(8.dp))
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(6.dp)
                rowGap(6.dp)
            },
        ) {
            quickMonths.forEach { months ->
                GlassFilterChip(
                    selected = currentMonths == months,
                    onClick = { onSelectMonths(months) },
                    label = {
                        Text(
                            text = formatShortTermChip(months),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                    style = GlassStyle.Thin,
                )
            }
        }
    }
}

/**
 * 带标题与开关的设置行
 */
@Composable
fun FinanceToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        GlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun FieldLabel(
    label: String,
    icon: ImageVector?,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * 构成占比条数据段
 */
@Immutable
data class BreakdownSegment(
    val label: String,
    val value: Long,
    val color: Color,
    val formattedValue: String,
)

/**
 * 轻量圆角堆叠构成条 + 图例（纯 Canvas 绘制，零第三方图表开销）
 */
@Composable
fun BreakdownBar(
    segments: List<BreakdownSegment>,
    modifier: Modifier = Modifier,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
    secondaryLabelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val positiveSegments = segments.filter { it.value > 0L }
    val total = positiveSegments.sumOf { it.value }.coerceAtLeast(1L)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp),
        ) {
            val gapPx = if (positiveSegments.size > 1) 3.dp.toPx() else 0f
            val totalGap = gapPx * (positiveSegments.size - 1).coerceAtLeast(0)
            val usableWidth = (size.width - totalGap).coerceAtLeast(1f)
            val radius = CornerRadius(size.height / 2f, size.height / 2f)

            var currentX = 0f
            positiveSegments.forEachIndexed { index, segment ->
                val rawWidth = usableWidth * (segment.value.toFloat() / total.toFloat())
                val segWidth = if (index == positiveSegments.lastIndex) {
                    (size.width - currentX).coerceAtLeast(0f)
                } else {
                    rawWidth.coerceAtLeast(4.dp.toPx())
                }
                drawRoundRect(
                    color = segment.color,
                    topLeft = Offset(currentX, 0f),
                    size = Size(segWidth, size.height),
                    cornerRadius = radius,
                )
                currentX += segWidth + gapPx
            }
        }

        Spacer(Modifier.height(10.dp))

        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(14.dp)
                rowGap(6.dp)
            },
        ) {
            segments.forEach { segment ->
                val pct = (segment.value.toDouble() / total.toDouble() * 100.0)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(modifier = Modifier.size(8.dp)) {
                        drawCircle(color = segment.color)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${segment.label} ${segment.formattedValue}",
                        style = MaterialTheme.typography.labelSmall,
                        color = labelColor,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = String.format(Locale.getDefault(), "%.0f%%", pct),
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryLabelColor,
                    )
                }
            }
        }
    }
}

/**
 * 摘要卡片内的次要指标项
 */
@Composable
fun SummaryMetricCell(
    label: String,
    value: String,
    contentColor: Color,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor.copy(alpha = 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 格式化完整期数描述（如 "20 年（240 个月）"、"1 年 6 个月"） */
@Composable
fun formatTermMonths(months: Int): String {
    if (months <= 0) return ""
    val years = months / 12
    val remain = months % 12
    if (years <= 0) {
        return pluralStringResource(R.plurals.loan_term_months, months, months)
    }
    val yearsLabel = pluralStringResource(R.plurals.loan_term_years_count, years, years)
    val monthsLabel = pluralStringResource(
        R.plurals.loan_term_months,
        if (remain == 0) months else remain,
        if (remain == 0) months else remain,
    )
    return if (remain == 0) {
        stringResource(R.string.loan_term_years, yearsLabel, monthsLabel)
    } else {
        stringResource(R.string.loan_term_years_months, yearsLabel, monthsLabel)
    }
}

/** 快捷期数芯片短文案（如 "6 个月"、"10 年"） */
@Composable
fun formatShortTermChip(months: Int): String {
    val years = months / 12
    val remain = months % 12
    return if (years > 0 && remain == 0) {
        pluralStringResource(R.plurals.loan_term_years_count, years, years)
    } else {
        pluralStringResource(R.plurals.loan_term_months, months, months)
    }
}

/** 格式化百分比（保留两位小数） */
fun formatPercent(pct: Double, locale: Locale = Locale.getDefault()): String =
    String.format(locale, "%.2f%%", pct)

/** 计算距今 N 个月后的预计年月（YYYY-MM） */
fun formatTargetYearMonth(monthsFromNow: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.MONTH, monthsFromNow.coerceAtLeast(0))
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1
    return String.format(Locale.US, "%04d-%02d", year, month)
}
