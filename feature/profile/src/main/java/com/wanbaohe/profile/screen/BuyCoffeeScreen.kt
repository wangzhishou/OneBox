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

package com.wanbaohe.profile.screen

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.LoginUtils
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.model.pay.PrePayResponse
import com.shifenmiao.model.pay.alipay.PayPrice
import com.shifenmiao.model.pay.google.PlayProduct
import com.shifenmiao.model.remote.AiEngineConfig
import com.shifenmiao.pay.PaymentMethod
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSlideshow
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.provider.LocalScreenSize
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxLeadingIconBadge
import com.wanbaohe.profile.components.AnimatedViewPager
import com.wanbaohe.profile.components.AppTextInfo
import com.wanbaohe.profile.components.PlayProductSlider
import com.wanbaohe.profile.viewmodel.PayComponent
import kotlinx.coroutines.launch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWorkspacePremium
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShoppingCheckout
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


@Composable
fun BuyCoffeeScreen(
    appComponent: AppComponent,
    loginComponent: LoginComponent,
    payComponent: PayComponent,
    onGoBack: () -> Unit = {},
    onNavigateToVipLevel: () -> Unit = {},
    onNavigateToAdWatch: () -> Unit = {},
    onNavigateToAddEngine: () -> Unit = {},
) {
    BuyCoffeeContainer(
        loginComponent = loginComponent,
        payComponent = payComponent,
        onGoBack = onGoBack,
        onNavigateToVipLevel = onNavigateToVipLevel,
        onNavigateToAdWatch = onNavigateToAdWatch,
        onNavigateToAddEngine = onNavigateToAddEngine,
    )
    BackHandler {
        appComponent.onGoBack()
    }
}

@Composable
fun BuyCoffeeContainer(
    loginComponent: LoginComponent,
    payComponent: PayComponent,
    onGoBack: () -> Unit,
    onNavigateToVipLevel: () -> Unit = {},
    onNavigateToAdWatch: () -> Unit = {},
    onNavigateToAddEngine: () -> Unit = {},
) {
    BaseScreen(
        title = stringResource(id = R.string.buy_coffee_title),
        onGoBack = onGoBack,
        supportGlassEffect = true,
        isBackHandler = false,
    ) {
        BuyCoffeeBody(
            loginComponent = loginComponent,
            payComponent = payComponent,
            onNavigateToVipLevel = onNavigateToVipLevel,
            onNavigateToAdWatch = onNavigateToAdWatch,
            onNavigateToAddEngine = onNavigateToAddEngine,
        )
    }
}

@Composable
fun ColumnScope.BuyCoffeeBody(
    modifier: Modifier = Modifier,
    loginComponent: LoginComponent,
    payComponent: PayComponent,
    onNavigateToVipLevel: () -> Unit = {},
    onNavigateToAdWatch: () -> Unit = {},
    onNavigateToAddEngine: () -> Unit = {},
    topContent: @Composable LazyItemScope.() -> Unit = {
        AppTextInfo()
    }
) {
    val context = LocalContext.current
    val payPriceState = remember { mutableStateOf<PayPrice>(PayPrice.WuMaoPrice) }
    val playProducts by payComponent.playProducts.collectAsState()
    val playProductsError by payComponent.playProductsError.collectAsState()
    val selectedPlayProduct = remember { mutableStateOf<PlayProduct?>(null) }
    val selectedPayment = payComponent.selectedPayment
    val coroutineScope = rememberCoroutineScope()
    val loginState = LocalLoginState.current
    val payInfoError by payComponent.errorState.collectAsState()
    LaunchedEffect(payInfoError) {
        if (payInfoError.isNotEmpty()) {
            payInfoError.forEach { tips ->
                coroutineScope.launch {
                    AppToastHost.showToast(tips)
                }
            }
            payComponent.clearErrors()
        }
    }
    val isLoading = payComponent.loadingState
    LazyColumn(
        modifier
            .weight(1f)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Spacer(modifier = Modifier.height(AppTheme.dimens.paddingNormal))
            if (loginState.isLogin) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = AppTheme.dimens.paddingNormal,
                            end = AppTheme.dimens.paddingNormal,
                            bottom = AppTheme.dimens.paddingSmall
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(id = R.string.current_points, StringUtils.formatNumber(loginState.points)),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    VipLevelBadge(
                        vipLevel = loginState.vipLevel,
                        modifier = Modifier.clickable { onNavigateToVipLevel() },
                    )
                }
            } else {
                Text(
                    modifier = Modifier.padding(
                        start = AppTheme.dimens.paddingNormal,
                        end = AppTheme.dimens.paddingNormal,
                        bottom = AppTheme.dimens.paddingSmall
                    ),
                    text = stringResource(id = R.string.current_points, StringUtils.formatNumber(loginState.points)),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        item {
            topContent()
        }
        // 免费双列:「看广告赚积分」(google=AdMob/国内=穿山甲, foss 无广告)
        // + 「自带 API Key」(BYOK 直连不扣积分, 仅渠道能力放开或管理员可见), 各半宽卡片
        val canAddEngine = AiEngineConfig.getCapabilities().canAddEngine || LoginUtils.isAdmin()
        if (payComponent.rewardedAdEnabled || canAddEngine) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(horizontal = AppTheme.dimens.paddingNormal),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (payComponent.rewardedAdEnabled) {
                        FreePathCard(
                            modifier = Modifier.weight(1f),
                            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSlideshow,
                            title = stringResource(id = R.string.ad_watch_earn_entry),
                            subtitle = stringResource(id = R.string.ad_watch_earn_subtitle),
                            onClick = onNavigateToAdWatch,
                        )
                    }
                    if (canAddEngine) {
                        FreePathCard(
                            modifier = Modifier.weight(1f),
                            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKey,
                            title = stringResource(id = R.string.byok_entry_title),
                            subtitle = stringResource(id = R.string.byok_entry_subtitle),
                            onClick = onNavigateToAddEngine,
                        )
                    }
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(AppTheme.dimens.paddingNormal))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppTheme.dimens.paddingNormal),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(id = R.string.donate_earn_points),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(AppTheme.dimens.paddingLarge))
            if (payComponent.playBillingEnabled) {
                // google 渠道: Play 商品(本地化价格 + 积分), 替换人民币硬编码档位
                val screenWidth = LocalScreenSize.current.width
                val pageWidth = remember(screenWidth) {
                    if (screenWidth > 0.dp) screenWidth / 3f else 100.dp
                }
                PlayProductSlider(
                    modifier = Modifier.fillMaxWidth(),
                    pageSize = pageWidth,
                    products = playProducts,
                    loadError = playProductsError,
                    onRetry = payComponent::retryPlayProducts,
                    onProductSelected = { product ->
                        selectedPlayProduct.value = product
                    },
                )
            } else {
                BuildLoginSlider(
                    modifier = Modifier.fillMaxWidth(),
                    onPayPriceSelected = { payPrice ->
                        payPriceState.value = payPrice
                    },
                )
            }
            Spacer(modifier = Modifier.height(AppTheme.dimens.paddingNormal))
        }
        item {
            // 支付方式选择(国内 微信/支付宝, google 渠道仅 Google Play), 不带分组标题
            Row(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                PaymentMethodSelector(payComponent)
            }
        }
        item {
            Spacer(modifier = Modifier.height(AppTheme.dimens.paddingLarge))
            Row(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                GlassButton(
                    onClick = {
                        val handlePayment = {
                            if (payComponent.playBillingEnabled) {
                                selectedPlayProduct.value?.let { product ->
                                    payComponent.payPlayProduct(
                                        context = context,
                                        product = product,
                                        loginComponent = loginComponent,
                                    )
                                }
                            } else {
                                payPriceState.value.userId = loginState.userId
                                payComponent.prePayInfo(
                                    context,
                                    selectedPayment,
                                    payPriceState.value,
                                    loginComponent,
                                )
                            }
                        }
                        if (loginState.isLogin) {
                            handlePayment.invoke()
                        } else {
                            ActionUtils.showLogin(
                                source = "BuyCoffeeScreen",
                                onSuccess = {
                                    handlePayment.invoke()
                                },
                            )
                        }
                    },
                    enabled = !isLoading &&
                            (!payComponent.playBillingEnabled || selectedPlayProduct.value != null),
                    modifier = Modifier
                        .requiredHeight(AppTheme.dimens.normalButtonHeight)
                        .padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp))
                    } else {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShoppingCheckout,
                            contentDescription = null,
                        )
                    }
                    Text(
                        text = stringResource(id = R.string.donate_confirm),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

/** 免费路径卡片: 半宽竖向卡片, 图标徽章 + 主/副标题, 玻璃质感, 留白宽松 */
@Composable
private fun FreePathCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .glassRegular(
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OneBoxLeadingIconBadge(icon = icon)
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            minLines = 2,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PaymentMethodSelector(
    payComponent: PayComponent
) {
    val context = LocalContext.current
    if (context is Activity) {
        PaymentOptionsSelector(payComponent.getPaymentList()) { paymentMethod ->
            payComponent.setPaymentMethod(paymentMethod)
        }
    }
}

@Composable
fun PaymentOptionsSelector(
    paymentOptions: List<PaymentMethod<PrePayResponse>>,
    onOptionSelected: (PaymentMethod<PrePayResponse>) -> Unit
) {
    var selectedPayment by remember { mutableStateOf(paymentOptions.firstOrNull()) }
    val current = selectedPayment ?: return
    Row(
        Modifier
            .selectableGroup()
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        paymentOptions.forEach { option ->
            val selected = current.id == option.id
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                    .selectable(
                        selected = selected,
                        onClick = {
                            selectedPayment = option
                            onOptionSelected(option)
                        },
                        role = Role.RadioButton,
                    )
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected, onClick = null)
                if (option.iconIncludesLabel) {
                    // 支付宝/微信徽标自带底板+图标+文案, 徽标本身就是选项内容:
                    // 不再重复渲染 displayName, 只按 120x52 原比例展示, 选中与否由 radio 表达
                    Image(
                        painter = painterResource(id = option.getIcon()),
                        contentDescription = option.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .widthIn(max = 120.dp)
                            .aspectRatio(PAY_BADGE_ASPECT_RATIO),
                    )
                } else {
                    Spacer(modifier = Modifier.width(10.dp))
                    Icon(
                        painter = painterResource(id = option.getIcon()),
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = option.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
        }
    }
}

/** 支付宝/微信品牌徽标的宽高比(向量资源 120x52) */
private const val PAY_BADGE_ASPECT_RATIO = 120f / 52f

@Composable
fun BuildLoginSlider(
    modifier: Modifier = Modifier,
    onPayPriceSelected: (PayPrice) -> Unit,
) {
    val screenWidth = LocalScreenSize.current.width
    val priceList = PayPrice.priceEntries.toMutableList()

    val pageWidth = remember(screenWidth) {
        if (screenWidth > 0.dp) {
            screenWidth / 3f
        } else {
            100.dp
        }
    }

    if (priceList.isNotEmpty() && pageWidth > 0.dp) {
        AnimatedViewPager(
            modifier = modifier,
            pageSize = pageWidth,
            priceList = priceList,
            onPayPriceSelected = onPayPriceSelected,
        )
    }
}

@Composable
fun VipLevelBadge(
    vipLevel: Int,
    modifier: Modifier = Modifier,
) {
    val levelInfo = vipLevelList.getOrNull(vipLevel) ?: vipLevelList[0]
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWorkspacePremium,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
            text = "VIP $vipLevel · ${stringResource(levelInfo.nameRes)}",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}
