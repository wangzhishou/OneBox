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

package com.shifenmiao.common.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.base.ui.image.IconBox
import com.shifenmiao.base.utils.ColorBuilder
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground

@Composable
fun SearchMessageCard(
    id: Int,
    title: String,
    description: String,
    queryValue: String,
    tag: String,
    iconName: String? = null,
    onClick: (() -> Unit)? = null,
) {
    // Existing color calculations remain the same
    val colorTuple = ColorBuilder.getColorContainerById(id, null)
    val textColor = MaterialTheme.colorScheme.contentColorFor(colorTuple.primary)
    // 命中词高亮用主题强调色,不要用 errorContainer —— 红底读起来像报错。
    val highlightColor = MaterialTheme.colorScheme.onPrimaryContainer
    val highlightBackgroundColor = MaterialTheme.colorScheme.primaryContainer
    val (backgroundColor, tagContainerColor) = remember(id) {
        Triple(
            colorTuple.primary,
            textColor,
            colorTuple.primary
        )
    }

    val highlightedDescription = remember(description, queryValue) {
        StringUtils.getHighlightedDescription(
            description,
            queryValue,
            highlightColor,
            highlightBackgroundColor
        )
    }

    val highlightedTitle = remember(title, queryValue) {
        StringUtils.getHighlightedText(
            title,
            queryValue,
            highlightColor,
            highlightBackgroundColor
        )
    }

    val shape = MaterialTheme.shapes.medium

    Column(
        modifier = Modifier
            .clip(shape) // Apply clip before combinedClickable
            .glassBackground(
                style = GlassStyle.Regular,
                shape = shape,
                color = backgroundColor,
            )
            .combinedClickable(
                // No need to specify indication - using default Material3 ripple
                onClick = { onClick?.invoke() }
            )
            .fillMaxWidth()
            .padding(AppTheme.dimens.cardContentPadding)
    ) {
        // Rest of the component remains unchanged
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    bottom = 14.dp,
                    top = 0.dp
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.weight(1f))
            val firstCharacter = title.firstOrNull() ?: ' '
            IconBox(
                iconName = iconName,
                firstCharacter = firstCharacter.toString(),
                contentColor = textColor,
                containerColor = textColor.copy(0.1f)
            )
        }

        // Remaining component content...
        Text(
            text = highlightedTitle,
            minLines = 2,
            maxLines = 2,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                lineHeight = 20.sp,
            ),
            overflow = TextOverflow.Ellipsis,
            color = textColor,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = highlightedDescription,
            textAlign = TextAlign.Start,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
            color = textColor.copy(alpha = 0.78f),
            maxLines = 3,
            minLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(10.dp))
        TagLabel(
            text = tag,
            containerColor = tagContainerColor
        )
    }
}

@Composable
private fun TagLabel(text: String, containerColor: Color) {
    Text(
        modifier = Modifier
            .background(
                color = containerColor.copy(alpha = 0.1f),
                shape = RoundedCornerShape(AppTheme.dimens.cornerRadiusSmall)
            )
            .padding(
                horizontal = AppTheme.dimens.paddingSmall,
                vertical = 2.dp
            ),
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp
        ),
        color = containerColor
    )
}