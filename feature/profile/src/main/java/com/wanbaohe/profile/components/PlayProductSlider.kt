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

package com.wanbaohe.profile.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.model.pay.google.PlayProduct
import com.shifenmiao.model.pay.google.PlayProductTierMap
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.wanbaohe.core.ui.widget.glass.GlassBadge
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassLoadingIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.glass.tintedGlassContentColor
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.profile.components.modifier.pagerAnimation
import kotlinx.coroutines.launch


/**
 * Google Play Billing 商品选择器(google 渠道充值页用):
 * 展示后端商品目录的积分点数 + Play 本地化价格, 交互与国内渠道的人民币档位滑动选择一致
 */
@Composable
internal fun PlayProductSlider(
    modifier: Modifier = Modifier,
    pageSize: Dp,
    products: List<PlayProduct>,
    loadError: String? = null,
    onRetry: () -> Unit,
    onProductSelected: (PlayProduct) -> Unit,
) {
    if (products.isEmpty()) {
        // 加载中给转圈占位; 加载失败(含设备不支持结算)展示失败原因, 避免一直转圈
        Column(
            modifier = modifier.height(200.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (loadError != null) {
                Text(
                    text = loadError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = AppTheme.dimens.paddingNormal),
                )
                OneSecondaryButton(text = stringResource(R.string.button_retry), onClick = onRetry)
            } else {
                GlassLoadingIndicator(modifier = Modifier.size(32.dp))
            }
        }
        return
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        initialPageOffsetFraction = 0f,
        pageCount = { products.size },
    )
    val coroutineScope = rememberCoroutineScope()
    var currentPageIndex by remember { mutableIntStateOf(0) }
    val hapticFeedback = LocalHapticFeedback.current

    LaunchedEffect(Unit) {
        onProductSelected(products[0])
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { currentPage ->
            if (currentPageIndex != currentPage) {
                hapticFeedback.performHapticFeedback(
                    hapticFeedbackType = HapticFeedbackType.LongPress,
                )
                currentPageIndex = currentPage
                if (currentPage in products.indices) {
                    onProductSelected(products[currentPage])
                }
            }
        }
    }

    val recommendedIndex = remember(products.size) {
        if (products.size >= 2) 1 else -1
    }

    HorizontalPager(
        modifier = modifier.height(200.dp),
        state = pagerState,
        contentPadding = PaddingValues(horizontal = pageSize),
        verticalAlignment = Alignment.CenterVertically,
    ) { thisPageIndex ->
        PlayProductCard(
            modifier = Modifier.pagerAnimation(
                pagerState = pagerState,
                thisPageIndex = thisPageIndex,
            ),
            product = products[thisPageIndex],
            isRecommended = thisPageIndex == recommendedIndex,
        )
    }
    Spacer(modifier = Modifier.height(AppTheme.dimens.paddingLarge))

    SecondaryScrollableTabRow(
        selectedTabIndex = currentPageIndex,
        indicator = {},
        containerColor = Color.Transparent,
        contentColor = Color.Unspecified,
        divider = {},
        edgePadding = 16.dp
    ) {
        products.forEachIndexed { index, product ->
            Tab(
                selected = pagerState.currentPage == index,
                onClick = {
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(index)
                    }
                },
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .glassRegular(
                        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                        color = if (pagerState.currentPage == index) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    ),
                text = {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        if (pagerState.currentPage == index) {
                            Icon(
                                modifier = Modifier.size(16.dp),
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = product.displayPrice,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (pagerState.currentPage == index) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun PlayProductCard(
    modifier: Modifier = Modifier,
    product: PlayProduct,
    isRecommended: Boolean = false,
) {
    // 与国内档位一致的打赏形象(俏皮文案 + 图标); 未知档位回退展示 Play 商品名
    val tier = PlayProductTierMap[product.productId]
    GlassCard(
        modifier = modifier,
        colors = tintedGlassCardColors(MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = AppTheme.dimens.paddingNormal)
                    .fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                Text(
                    text = product.displayPrice,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                val smallLabelStyle = MaterialTheme.typography.labelSmall
                if (tier != null) {
                    Text(
                        text = stringResource(id = tier.name),
                        style = smallLabelStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 9.sp,
                            maxFontSize = smallLabelStyle.fontSize,
                            stepSize = 0.5.sp,
                        ),
                    )
                    Icon(
                        modifier = Modifier.size(48.dp),
                        imageVector = tier.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                } else {
                    Text(
                        text = product.title,
                        style = smallLabelStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 9.sp,
                            maxFontSize = smallLabelStyle.fontSize,
                            stepSize = 0.5.sp,
                        ),
                    )
                }
                Text(
                    text = pluralStringResource(
                        R.plurals.play_points_count,
                        product.points.coerceAtLeast(0),
                        product.points,
                    ),
                    style = smallLabelStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 9.sp,
                        maxFontSize = smallLabelStyle.fontSize,
                        stepSize = 0.5.sp,
                    ),
                )
            }
            if (isRecommended) {
                GlassBadge(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = tintedGlassContentColor(MaterialTheme.colorScheme.primaryContainer),
                    style = GlassStyle.Medium,
                    borderWidth = 0.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                ) {
                    Text(
                        text = stringResource(id = R.string.points_tier_recommended),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}
