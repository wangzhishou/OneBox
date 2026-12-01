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

package com.wanbaohe.recordcenter.screen.tab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.components.sectionGradient
import com.shifenmiao.common.components.sectionIconColor
import com.shifenmiao.common.components.sectionIconContainerColor
import com.shifenmiao.common.components.sectionThemeForIndex
import com.shifenmiao.database.recordcenter.entity.HealthRecordEntity
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.tintedGlassContentColor
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.recordcenter.R
import com.wanbaohe.recordcenter.registry.RecordTypeDefinition
import com.wanbaohe.recordcenter.screen.util.formatRecordValueParts
import com.wanbaohe.recordcenter.screen.util.formatRelativeDate
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/**
 * 记录 tab:每种记录类型一张彩色宫格卡片(配色循环复用 FeaturedGrid 的 SectionTheme),
 * 展示最新一条记录的大数字,点击进入该类型列表页。
 */
@Composable
fun RecordsTab(
    recordTypes: List<RecordTypeDefinition>,
    latestByType: Map<String, HealthRecordEntity>,
    gridState: LazyGridState,
    onTypeClick: (String) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 160.dp),
        state = gridState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(
            items = recordTypes,
            key = { _, definition -> definition.key },
        ) { index, definition ->
            RecordTypeGridCard(
                themeIndex = index,
                definition = definition,
                latest = latestByType[definition.key],
                onClick = { onTypeClick(definition.key) },
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

@Composable
private fun RecordTypeGridCard(
    themeIndex: Int,
    definition: RecordTypeDefinition,
    latest: HealthRecordEntity?,
    onClick: () -> Unit,
) {
    val theme = sectionThemeForIndex(themeIndex)
    val containerColor = sectionGradient(theme)
    // 与 FeaturedCard 一致:内容色按混合后的有效底色自动选深/浅,保证任意主题下可读
    val contentColor = tintedGlassContentColor(containerColor)
    val iconBgColor = sectionIconContainerColor(theme)
    val iconTint = sectionIconColor(theme)

    val valueParts = remember(latest) {
        latest?.let { formatRecordValueParts(definition, it.fieldsJson) }
    }
    val dateLabel = latest?.let { formatRelativeDate(it.happenedAt) }

    GlassCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RECORD_CARD_HEIGHT),
        shape = ThemeCorners(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 16.dp, end = 40.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // 软色圆角图标容器
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                        .background(iconBgColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = definition.icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(24.dp),
                    )
                }
                val titleStyle = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    // 钉住宽度后先降字号，最小仍放不下再省略。始终一行，数值和「无记录」才能同行对齐。
                    modifier = Modifier.fillMaxWidth(),
                    text = stringResource(definition.titleRes),
                    style = titleStyle,
                    color = contentColor,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 12.sp,
                        maxFontSize = titleStyle.fontSize,
                        stepSize = 0.5.sp,
                    ),
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (valueParts != null && valueParts.first.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = valueParts.first,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = contentColor,
                            modifier = Modifier.weight(1f),
                        )
                        valueParts.second?.let { unit ->
                            Text(
                                text = unit,
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.7f),
                                maxLines = 1,
                            )
                        }
                    }
                    Text(
                        text = dateLabel.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.7f),
                        maxLines = 1,
                    )
                } else {
                    Text(
                        text = "--",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = contentColor.copy(alpha = 0.7f),
                    )
                    Text(
                        text = stringResource(R.string.record_center_no_record),
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.7f),
                        maxLines = 1,
                    )
                }
            }
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronRight,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp)
                    .size(20.dp),
            )
        }
    }
}

/** 宫格卡片最小高度。标题固定一行，同行数值对齐；大字体仍可撑高。 */
private val RECORD_CARD_HEIGHT = 176.dp
