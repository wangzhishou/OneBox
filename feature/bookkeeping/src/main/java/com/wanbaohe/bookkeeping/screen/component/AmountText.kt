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

package com.wanbaohe.bookkeeping.screen.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.shifenmiao.model.money.AppCurrency
import com.shifenmiao.model.money.MoneyFormat

/**
 * 金额双字阶排版组件（Hero 净结余 / 记一笔金额舞台）：
 * - 统一开启等宽数字 `tnum`
 * - 币种符号、正负号与小数位降一档字号与字重，让整数主体第一眼清晰突出
 */
@Composable
internal fun SplitAmountText(
    cents: Long,
    currency: AppCurrency,
    modifier: Modifier = Modifier,
    showNegativeSign: Boolean = true,
    integerFontSize: TextUnit = 32.sp,
    secondaryFontSize: TextUnit = 18.sp,
    color: Color = MaterialTheme.colorScheme.onSurface,
    secondaryColor: Color = color.copy(alpha = 0.72f),
    maxLines: Int = 1,
) {
    val isNegative = cents < 0L
    val absValue = MoneyFormat.value(kotlin.math.abs(cents), currency)
    val dotIndex = absValue.indexOf('.')
    val integerPart = if (dotIndex >= 0) absValue.substring(0, dotIndex) else absValue
    val fractionPart = if (dotIndex >= 0) absValue.substring(dotIndex) else ""

    val text = buildAnnotatedString {
        if (showNegativeSign && isNegative) {
            withStyle(SpanStyle(fontSize = secondaryFontSize, fontWeight = FontWeight.Medium, color = secondaryColor)) {
                append("-")
            }
        }
        withStyle(SpanStyle(fontSize = secondaryFontSize, fontWeight = FontWeight.Medium, color = secondaryColor)) {
            append(currency.symbol)
        }
        withStyle(SpanStyle(fontSize = integerFontSize, fontWeight = FontWeight.Bold, color = color)) {
            append(integerPart)
        }
        if (fractionPart.isNotEmpty()) {
            withStyle(SpanStyle(fontSize = secondaryFontSize, fontWeight = FontWeight.Medium, color = secondaryColor)) {
                append(fractionPart)
            }
        }
    }

    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium.copy(
            fontFeatureSettings = "tnum",
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}
