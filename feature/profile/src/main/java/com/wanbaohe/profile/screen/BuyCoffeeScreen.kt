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
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.model.pay.PrePayResponse
import com.shifenmiao.model.pay.alipay.PayPrice
import com.shifenmiao.model.pay.google.PlayProduct
import com.shifenmiao.model.remote.AiEngineConfig
import com.shifenmiao.model.remote.ExternalDonateChannel
import com.shifenmiao.model.remote.defaultFossDonateChannels
import com.shifenmiao.pay.PaymentMethod
import com.shifenmiao.pay.wechat.WechatPay
import com.shifenmiao.storage.RemoteConfigStorage
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.PersonAdd
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGomoku
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMysteryBox
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOpenInBrowser
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePinball
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSnakeGame
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShoppingCheckout
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSlideshow
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSurvive30s
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWorkspacePremium
import com.t8rin.imagetoolbox.core.resources.icons.line.LineXiangqi
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.utils.provider.LocalScreenSize
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.widget.glass.GlassBadge
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.glassMedium
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.glass.tintedGlassContentColor
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxBottomActionBar
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxLeadingIconBadge
import com.wanbaohe.profile.components.AnimatedViewPager
import com.wanbaohe.profile.components.AppTextInfo
import com.wanbaohe.profile.components.PlayProductSlider
import com.wanbaohe.profile.components.ShowInvitationCodeDialog
import com.wanbaohe.profile.viewmodel.PayComponent
import kotlinx.coroutines.launch


@Composable
fun BuyCoffeeScreen(
    appComponent: AppComponent,
    loginComponent: LoginComponent,
    payComponent: PayComponent,
    onGoBack: () -> Unit = {},
    onNavigateToVipLevel: () -> Unit = {},
    onNavigateToAdWatch: () -> Unit = {},
    onNavigateToPlayGame: () -> Unit = {},
    onNavigateToPinball: () -> Unit = {},
    onNavigateToSnake: () -> Unit = {},
    onNavigateToXiangqi: () -> Unit = {},
    onNavigateToChess: () -> Unit = {},
    onNavigateToGomoku: () -> Unit = {},
    onNavigateToMysteryBox: () -> Unit = {},
    onNavigateToAddEngine: () -> Unit = {},
) {
    BuyCoffeeContainer(
        loginComponent = loginComponent,
        payComponent = payComponent,
        onGoBack = onGoBack,
        onNavigateToVipLevel = onNavigateToVipLevel,
        onNavigateToAdWatch = onNavigateToAdWatch,
        onNavigateToPlayGame = onNavigateToPlayGame,
        onNavigateToPinball = onNavigateToPinball,
        onNavigateToSnake = onNavigateToSnake,
        onNavigateToXiangqi = onNavigateToXiangqi,
        onNavigateToChess = onNavigateToChess,
        onNavigateToGomoku = onNavigateToGomoku,
        onNavigateToMysteryBox = onNavigateToMysteryBox,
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
    onNavigateToPlayGame: () -> Unit = {},
    onNavigateToPinball: () -> Unit = {},
    onNavigateToSnake: () -> Unit = {},
    onNavigateToXiangqi: () -> Unit = {},
    onNavigateToChess: () -> Unit = {},
    onNavigateToGomoku: () -> Unit = {},
    onNavigateToMysteryBox: () -> Unit = {},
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
            onNavigateToPlayGame = onNavigateToPlayGame,
            onNavigateToPinball = onNavigateToPinball,
            onNavigateToSnake = onNavigateToSnake,
            onNavigateToXiangqi = onNavigateToXiangqi,
            onNavigateToChess = onNavigateToChess,
            onNavigateToGomoku = onNavigateToGomoku,
            onNavigateToMysteryBox = onNavigateToMysteryBox,
            onNavigateToAddEngine = onNavigateToAddEngine,
        )
    }
}

@Immutable
private data class FreePathEntry(
    val key: String,
    val icon: ImageVector,
    val titleRes: Int,
    val subtitleRes: Int,
    val rewardTagRes: Int,
    val rewardAmount: Int? = null,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ColumnScope.BuyCoffeeBody(
    modifier: Modifier = Modifier,
    loginComponent: LoginComponent,
    payComponent: PayComponent,
    onNavigateToVipLevel: () -> Unit = {},
    onNavigateToAdWatch: () -> Unit = {},
    onNavigateToPlayGame: () -> Unit = {},
    onNavigateToPinball: () -> Unit = {},
    onNavigateToSnake: () -> Unit = {},
    onNavigateToXiangqi: () -> Unit = {},
    onNavigateToChess: () -> Unit = {},
    onNavigateToGomoku: () -> Unit = {},
    onNavigateToMysteryBox: () -> Unit = {},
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
    val showInviteDialog = remember { mutableStateOf(false) }
    // 自带 API / 本地模型是海外 BYOK 引导。国内走网关积分，积分页不展示这条入口。
    val showByokEntry = remember {
        AiEngineConfig.getCapabilities().canAddEngine
    }
    // 量化收益直接读取后台 RemoteConfig 字段, 保持与游戏/激励广告实际发奖一致
    val remoteConfig = remember { RemoteConfigStorage.getRemoteConfig() }
    val survive30sWinPoints = remoteConfig.survive30sWinPoints ?: DEFAULT_SURVIVE30S_WIN_POINTS
    val adWatchRewardPoints = remoteConfig.adWatchRewardPoints ?: DEFAULT_AD_WATCH_REWARD_POINTS
    val boardGameWinRewardPoints = remoteConfig.boardGameWinRewardPoints ?: DEFAULT_BOARD_GAME_WIN_REWARD_POINTS
    val inviteRewardPoints = remoteConfig.inviteRewardPoints ?: DEFAULT_INVITE_REWARD_POINTS
    val mysteryBoxConfig = remoteConfig.mysteryBox
    val showMysteryBoxEntry = (mysteryBoxConfig?.enabled != false) && (mysteryBoxConfig?.entryVisibleInEarnCenter != false)
    val mysteryBoxMaxPoints = mysteryBoxConfig?.maxPoints ?: DEFAULT_MYSTERY_BOX_MAX_POINTS
    val freeEntries = remember(
        payComponent.rewardedAdEnabled,
        showByokEntry,
        showMysteryBoxEntry,
        mysteryBoxMaxPoints,
        survive30sWinPoints,
        adWatchRewardPoints,
        boardGameWinRewardPoints,
        inviteRewardPoints,
        onNavigateToPlayGame,
        onNavigateToPinball,
        onNavigateToSnake,
        onNavigateToXiangqi,
        onNavigateToChess,
        onNavigateToGomoku,
        onNavigateToMysteryBox,
        onNavigateToAdWatch,
        onNavigateToAddEngine,
    ) {
        buildList {
            if (showMysteryBoxEntry) {
                add(
                    FreePathEntry(
                        key = "mystery_box",
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMysteryBox,
                        titleRes = R.string.mystery_box_earn_entry_title,
                        subtitleRes = R.string.mystery_box_earn_entry_subtitle,
                        rewardTagRes = R.string.mystery_box_earn_entry_badge,
                        rewardAmount = mysteryBoxMaxPoints,
                        onClick = onNavigateToMysteryBox,
                    )
                )
            }
            if (showByokEntry) {
                add(
                    FreePathEntry(
                        key = "byok",
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKey,
                        titleRes = R.string.byok_entry_title,
                        subtitleRes = R.string.byok_entry_subtitle,
                        rewardTagRes = R.string.points_reward_byok_tag,
                        onClick = onNavigateToAddEngine,
                    )
                )
            }
            if (payComponent.rewardedAdEnabled) {
                add(
                    FreePathEntry(
                        key = "watch_ads",
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSlideshow,
                        titleRes = R.string.ad_watch_earn_entry,
                        subtitleRes = R.string.ad_watch_earn_subtitle,
                        rewardTagRes = R.string.points_reward_ad_tag,
                        rewardAmount = adWatchRewardPoints,
                        onClick = onNavigateToAdWatch,
                    )
                )
            }
            if (inviteRewardPoints > 0) {
                add(
                    FreePathEntry(
                        key = "invite_code",
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.PersonAdd,
                        titleRes = R.string.invite_earn_entry,
                        subtitleRes = R.string.invite_earn_subtitle,
                        rewardTagRes = R.string.points_reward_invite_tag,
                        rewardAmount = inviteRewardPoints,
                        onClick = {
                            ActionUtils.showLogin(source = "points_card_invite") {
                                showInviteDialog.value = true
                            }
                        },
                    )
                )
            }
            add(
                FreePathEntry(
                    key = "play_game",
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSurvive30s,
                    titleRes = R.string.profile_stats_points_play_hint,
                    subtitleRes = R.string.play_game_earn_subtitle,
                    rewardTagRes = R.string.points_reward_game_tag,
                    rewardAmount = survive30sWinPoints,
                    onClick = onNavigateToPlayGame,
                )
            )
            if (boardGameWinRewardPoints > 0) {
                add(
                    FreePathEntry(
                        key = "play_pinball",
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePinball,
                        titleRes = R.string.pinball_screen_title,
                        subtitleRes = R.string.pinball_earn_subtitle,
                        rewardTagRes = R.string.points_reward_game_tag,
                        rewardAmount = boardGameWinRewardPoints,
                        onClick = onNavigateToPinball,
                    )
                )
                add(
                    FreePathEntry(
                        key = "play_snake",
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSnakeGame,
                        titleRes = R.string.snake_screen_title,
                        subtitleRes = R.string.snake_earn_subtitle,
                        rewardTagRes = R.string.points_reward_game_tag,
                        rewardAmount = boardGameWinRewardPoints,
                        onClick = onNavigateToSnake,
                    )
                )
                add(
                    FreePathEntry(
                        key = "play_xiangqi",
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineXiangqi,
                        titleRes = R.string.xiangqi_title,
                        subtitleRes = R.string.boardgame_earn_subtitle,
                        rewardTagRes = R.string.points_reward_boardgame_tag,
                        rewardAmount = boardGameWinRewardPoints,
                        onClick = onNavigateToXiangqi,
                    )
                )
                add(
                    FreePathEntry(
                        key = "play_chess",
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChess,
                        titleRes = R.string.chess_title,
                        subtitleRes = R.string.boardgame_earn_subtitle,
                        rewardTagRes = R.string.points_reward_boardgame_tag,
                        rewardAmount = boardGameWinRewardPoints,
                        onClick = onNavigateToChess,
                    )
                )
                add(
                    FreePathEntry(
                        key = "play_gomoku",
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGomoku,
                        titleRes = R.string.gomoku_title,
                        subtitleRes = R.string.boardgame_earn_subtitle,
                        rewardTagRes = R.string.points_reward_boardgame_tag,
                        rewardAmount = boardGameWinRewardPoints,
                        onClick = onNavigateToGomoku,
                    )
                )
            }
        }
    }
    val hasPaymentOptions = payComponent.playBillingEnabled || payComponent.getPaymentList().isNotEmpty()
    val priceList = remember(selectedPayment) {
        val entries = PayPrice.priceEntries
        // 微信支付单笔最低 1 元, 直接隐藏低于 1 元的档位避免选后再报错
        if (selectedPayment is WechatPay) entries.filter { it.price >= 1f } else entries
    }
    val donateChannels = remember(remoteConfig.fossDonateChannels) {
        remoteConfig.fossDonateChannels
            ?.filter { it.title.isNotBlank() && it.url.isNotBlank() }
            ?.takeIf { it.isNotEmpty() }
            ?: defaultFossDonateChannels()
    }
    val freeRowCacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }

    LazyColumn(
        modifier
            .weight(1f)
            .fillMaxWidth(),
        contentPadding = PaddingValues(bottom = AppTheme.dimens.paddingNormal),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "points_header", contentType = "header") {
            Spacer(modifier = Modifier.height(AppTheme.dimens.paddingNormal))
            if (loginState.isLogin) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = AppTheme.dimens.pageHorizontal,
                            end = AppTheme.dimens.pageHorizontal,
                            bottom = AppTheme.dimens.paddingSmall
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(id = R.string.current_points, StringUtils.formatNumber(loginState.points)),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    VipLevelBadge(
                        vipLevel = loginState.vipLevel,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(ThemeCorners(12.dp))
                            .clickable { onNavigateToVipLevel() }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            } else {
                Text(
                    modifier = Modifier.padding(
                        start = AppTheme.dimens.pageHorizontal,
                        end = AppTheme.dimens.pageHorizontal,
                        bottom = AppTheme.dimens.paddingSmall
                    ),
                    text = stringResource(id = R.string.current_points, StringUtils.formatNumber(loginState.points)),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        item(key = "top_info", contentType = "info") {
            if (FlavorType.fromName() == FlavorType.FOSS) {
                FossCloudQuotaCard(
                    dailyGamePoints = survive30sWinPoints.coerceAtLeast(0),
                    onNavigateToAddEngine = onNavigateToAddEngine,
                    modifier = Modifier.padding(horizontal = AppTheme.dimens.pageHorizontal),
                )
            } else {
                topContent()
            }
        }
        // 免费获取区域: 横向滚动卡片(自带 API Key / 看广告赚积分 / 玩游戏赚积分)
        // 用 tertiaryContainer 徽章 + 轻薄 glassRegular 卡片与下方付费区明显区分
        if (freeEntries.isNotEmpty()) {
            item(key = "free_section", contentType = "free_section") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val freeBadgeContainer = TonalCardPaletteDefaults.tonedContainer(
                        MaterialTheme.colorScheme.tertiaryContainer
                    )
                    PointsSectionHeader(
                        title = stringResource(id = R.string.points_free_section_title),
                        badgeText = stringResource(id = R.string.points_free_badge),
                        badgeContainerColor = freeBadgeContainer,
                        badgeContentColor = tintedGlassContentColor(freeBadgeContainer),
                        modifier = Modifier.padding(horizontal = AppTheme.dimens.pageHorizontal),
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = AppTheme.dimens.pageHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        cacheWindow = freeRowCacheWindow,
                    ) {
                        items(
                            items = freeEntries,
                            key = { it.key },
                            contentType = { "free_path_card" },
                        ) { entry ->
                            val rewardTag = if (entry.rewardAmount != null) {
                                stringResource(id = entry.rewardTagRes, entry.rewardAmount)
                            } else {
                                stringResource(id = entry.rewardTagRes)
                            }
                            FreePathCard(
                                icon = entry.icon,
                                title = stringResource(id = entry.titleRes),
                                subtitle = stringResource(id = entry.subtitleRes),
                                rewardTag = rewardTag,
                                onClick = entry.onClick,
                            )
                        }
                    }
                }
            }
        }
        // 付费支持区域: 独立 glassMedium 整块容器 + primaryContainer「即时到账 · VIP」徽章 + VIP 升级进度,
        // 从视觉层级、色彩语义与专属权益上与上方免费区醒目分开
        if (hasPaymentOptions) {
            item(key = "paid_section", contentType = "paid_section") {
                Spacer(modifier = Modifier.height(OneBoxDesignSystem.itemSpacing))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppTheme.dimens.pageHorizontal)
                        .glassMedium(
                            shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        )
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    PointsSectionHeader(
                        title = stringResource(id = R.string.donate_earn_points),
                        badgeText = stringResource(id = R.string.points_paid_badge),
                        badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        badgeContentColor = tintedGlassContentColor(MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppTheme.dimens.paddingNormal),
                    )
                    if (loginState.vipLevel == 0) {
                        Spacer(modifier = Modifier.height(12.dp))
                        VipAdFreeMemberBanner(
                            onClick = onNavigateToVipLevel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppTheme.dimens.paddingNormal),
                        )
                    } else if (loginState.isLogin && loginState.vipLevel < vipLevelList.last().level) {
                        Spacer(modifier = Modifier.height(12.dp))
                        PaidVipProgressBar(
                            currentLevel = loginState.vipLevel,
                            totalRecharged = loginState.totalRechargeAmount,
                            onClick = onNavigateToVipLevel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppTheme.dimens.paddingNormal),
                        )
                    }
                    // 居中打赏卡片经 pagerAnimation 放大 1.2x 会向上溢出约 18–20dp，预留 paddingExtraLarge(32dp) 保证顶部留白
                    Spacer(modifier = Modifier.height(AppTheme.dimens.paddingExtraLarge))
                    if (payComponent.playBillingEnabled) {
                        // google 渠道: Play 商品(本地化价格 + 积分), 替换人民币硬编码档位
                        val screenWidth = LocalScreenSize.current.width
                        val pageWidth = remember(screenWidth) {
                            if (screenWidth > 0.dp) (screenWidth - 32.dp) / 3f else 100.dp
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
                            priceList = priceList,
                            selectedPrice = payPriceState.value,
                            onPayPriceSelected = { payPrice ->
                                payPriceState.value = payPrice
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(AppTheme.dimens.paddingNormal))
                    // 支付方式选择(国内 微信/支付宝, google 渠道仅 Google Play)
                    PaymentMethodSelector(payComponent)
                }
            }
        } else if (FlavorType.fromName() == FlavorType.FOSS) {
            item(key = "foss_donate_section", contentType = "paid_section") {
                Spacer(modifier = Modifier.height(OneBoxDesignSystem.itemSpacing))
                FossExternalDonateSection(
                    channels = donateChannels,
                    isLogin = loginState.isLogin,
                    userId = loginState.userId,
                    vipLevel = loginState.vipLevel,
                    totalRecharged = loginState.totalRechargeAmount,
                    onNavigateToVipLevel = onNavigateToVipLevel,
                    onCopyMemberId = { memberId ->
                        copyMemberIdToClipboard(context, memberId)
                        coroutineScope.launch {
                            AppToastHost.showToast(
                                context.getString(R.string.foss_donate_id_copied_toast)
                            )
                        }
                    },
                    onOpenChannel = { channel, memberId ->
                        if (memberId != null) {
                            copyMemberIdToClipboard(context, memberId)
                            coroutineScope.launch {
                                AppToastHost.showToast(
                                    context.getString(R.string.foss_donate_id_copied_toast)
                                )
                            }
                        }
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, channel.url.toUri())
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    onRequestLogin = {
                        ActionUtils.showLogin(source = "foss_donate_member_id") {}
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppTheme.dimens.pageHorizontal),
                )
            }
        }
    }

    if (hasPaymentOptions) {
        OneBoxBottomActionBar(
            primaryText = stringResource(id = R.string.donate_confirm),
            onPrimaryClick = {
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
            primaryEnabled = !isLoading &&
                    (!payComponent.playBillingEnabled || selectedPlayProduct.value != null),
            primaryIcon = if (isLoading) null else
                com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShoppingCheckout,
            extraActions = {
                val amountText = if (payComponent.playBillingEnabled) {
                    selectedPlayProduct.value?.displayPrice.orEmpty()
                } else {
                    val price = payPriceState.value.price
                    context.getString(
                        R.string.pay_price,
                        if (price % 1f == 0f) price.toInt().toString() else price.toString(),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(id = R.string.donate_prices),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(
                        text = amountText.ifBlank { "--" },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                    )
                }
                if (isLoading) {
                    GlassCircularProgressIndicator(modifier = Modifier.size(16.dp))
                }
            },
        )
    }

    if (showInviteDialog.value) {
        ShowInvitationCodeDialog(
            isVisible = showInviteDialog,
            onConfirmHandle = { invitationCode ->
                val trimmed = invitationCode.trim()
                if (trimmed == loginState.invitationCode) {
                    coroutineScope.launch {
                        AppToastHost.showToast(context.getString(R.string.profile_invitation_code_same))
                    }
                } else if (StringUtils.validateInvitationCode(trimmed)) {
                    loginComponent.applyInvitationCode(
                        invitationCode = trimmed,
                        onSuccess = { showInviteDialog.value = false },
                        onFail = { tips ->
                            coroutineScope.launch { AppToastHost.showToast(tips) }
                        }
                    )
                } else {
                    coroutineScope.launch {
                        AppToastHost.showToast(context.getString(R.string.profile_invitation_code_invalid))
                    }
                }
            },
        )
    }
}

/** 分区标题 + 语义徽章: 用容器色徽章一目了然区分免费与付费通道 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PointsSectionHeader(
    title: String,
    badgeText: String,
    badgeContainerColor: Color,
    badgeContentColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GlassBadge(
            containerColor = badgeContainerColor,
            contentColor = badgeContentColor,
            style = GlassStyle.Regular,
            borderWidth = 0.dp,
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmallEmphasized,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

/** 国内/Google 付费区顶部的会员免广告引导条: VIP0(含未登录)可见, 说明任意充值即永久免广告 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VipAdFreeMemberBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .glassRegular(
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                color = MaterialTheme.colorScheme.primaryContainer,
            )
            .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .glassBackground(
                    style = GlassStyle.Medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    borderWidth = 0.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWorkspacePremium,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(id = com.wanbaohe.profile.R.string.vip_level_ad_free_banner_title),
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(id = com.wanbaohe.profile.R.string.vip_level_ad_free_banner_desc),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 付费区顶部的紧凑 VIP 升级进度提示条: 强化付费独有的 VIP 升级价值 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PaidVipProgressBar(
    currentLevel: Int,
    totalRecharged: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nextLevel = currentLevel + 1
    val nextRequired = vipLevelList.getOrNull(nextLevel)?.requiredAmount ?: return
    val progress = vipProgressFraction(currentLevel, totalRecharged)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "paid_vip_progress",
    )
    val remaining = (nextRequired - totalRecharged).coerceAtLeast(0.0)
    val barShape = ThemeCorners(OneBoxDesignSystem.mediumRadius)

    Column(
        modifier = modifier
            .glassRegular(
                shape = barShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .clip(barShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "VIP $currentLevel → VIP $nextLevel",
                style = MaterialTheme.typography.labelMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = if (currentLevel == 0) {
                stringResource(id = com.wanbaohe.profile.R.string.vip_level_any_recharge_progress)
            } else {
                stringResource(
                    id = R.string.vip_level_next_level_progress,
                    formatVipRechargeAmount(remaining),
                )
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        GlassLinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(ThemeCorners(OneBoxDesignSystem.pillRadius)),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            trackColor = MaterialTheme.colorScheme.surfaceContainer,
            strokeCap = StrokeCap.Round,
        )
    }
}

/** 免费路径卡片: 固定宽度的横向滚动卡(宽 176dp 让右侧露边提示可滑动, 顶部右侧标注后台配置的量化收益) */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FreePathCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    rewardTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
    Column(
        modifier = modifier
            .width(176.dp)
            .heightIn(min = 176.dp)
            .glassRegular(
                shape = cardShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .clip(cardShape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val accentContainer = TonalCardPaletteDefaults.tonedContainer(
            MaterialTheme.colorScheme.tertiaryContainer
        )
        val accentContent = tintedGlassContentColor(accentContainer)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OneBoxLeadingIconBadge(
                icon = icon,
                containerColor = accentContainer,
                iconTint = accentContent,
            )
            GlassBadge(
                containerColor = accentContainer,
                contentColor = accentContent,
                style = GlassStyle.Thin,
                borderWidth = 0.dp,
            ) {
                Text(
                    text = rewardTag,
                    style = MaterialTheme.typography.labelSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            minLines = 3,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** FOSS 渠道外部浏览器打赏区: 独立 glassMedium 容器 + 会员号一键复制 + 多渠道外部跳转 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FossExternalDonateSection(
    channels: List<ExternalDonateChannel>,
    isLogin: Boolean,
    userId: Int,
    vipLevel: Int,
    totalRecharged: Double,
    onNavigateToVipLevel: () -> Unit,
    onCopyMemberId: (String) -> Unit,
    onOpenChannel: (ExternalDonateChannel, String?) -> Unit,
    onRequestLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val memberId = if (isLogin && userId > 0) userId.toString() else null
    val rowShape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
    Column(
        modifier = modifier
            .glassMedium(
                shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .padding(AppTheme.dimens.paddingNormal),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PointsSectionHeader(
            title = stringResource(id = R.string.donate_earn_points),
            badgeText = stringResource(id = R.string.foss_donate_external_badge),
            badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
            badgeContentColor = tintedGlassContentColor(MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth(),
        )
        if (isLogin && vipLevel < vipLevelList.last().level) {
            PaidVipProgressBar(
                currentLevel = vipLevel,
                totalRecharged = totalRecharged,
                onClick = onNavigateToVipLevel,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text(
            text = stringResource(id = R.string.foss_donate_member_id_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (memberId != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassRegular(
                        shape = rowShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    )
                    .clip(rowShape)
                    .clickable { onCopyMemberId(memberId) }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(id = R.string.foss_donate_member_id_label, memberId),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = stringResource(id = R.string.copy),
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassRegular(
                        shape = rowShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    )
                    .clip(rowShape)
                    .clickable(onClick = onRequestLogin)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(id = R.string.foss_donate_login_to_view_id),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            channels.forEachIndexed { index, channel ->
                val isPrimary = index == 0
                val containerColor = if (isPrimary) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
                val contentColor = if (isPrimary) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
                val subtitleColor = if (isPrimary) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassRegular(
                            shape = rowShape,
                            color = containerColor,
                        )
                        .clip(rowShape)
                        .clickable { onOpenChannel(channel, memberId) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = channel.title,
                            style = MaterialTheme.typography.titleSmallEmphasized,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        channel.subtitle?.takeIf { it.isNotBlank() }?.let { subtitle ->
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = subtitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineOpenInBrowser,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = contentColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun FossCloudQuotaCard(
    dailyGamePoints: Int,
    onNavigateToAddEngine: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassMedium(
                shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .padding(AppTheme.dimens.paddingNormal),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(id = R.string.foss_cloud_quota_title),
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
            text = stringResource(id = R.string.foss_cloud_quota_desc, dailyGamePoints),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.End)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            GlassTonalButton(
                onClick = onNavigateToAddEngine,
                borderWidth = 0.dp,
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKey,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(id = R.string.foss_cloud_quota_byok_action),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            GlassButton(
                onClick = { openGooglePlayStorePage(context) },
                borderWidth = 0.dp,
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineOpenInBrowser,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(id = R.string.foss_cloud_quota_play_action),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

private fun openGooglePlayStorePage(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=com.shifenmiao.app".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        AppToastHost.showToast(R.string.open_url_failed)
    }
}

private fun copyMemberIdToClipboard(context: Context, memberId: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("OneBox Member ID", memberId))
}

private const val DEFAULT_SURVIVE30S_WIN_POINTS = 100
private const val DEFAULT_AD_WATCH_REWARD_POINTS = 15
private const val DEFAULT_BOARD_GAME_WIN_REWARD_POINTS = 100
private const val DEFAULT_INVITE_REWARD_POINTS = 500
private const val DEFAULT_MYSTERY_BOX_MAX_POINTS = 100

@Composable
fun PaymentMethodSelector(
    payComponent: PayComponent
) {
    val context = LocalContext.current
    if (context is Activity) {
        PaymentOptionsSelector(
            paymentOptions = payComponent.getPaymentList(),
            selectedPayment = payComponent.selectedPayment,
            onOptionSelected = { paymentMethod ->
                payComponent.setPaymentMethod(paymentMethod)
            },
        )
    }
}

@Composable
fun PaymentOptionsSelector(
    paymentOptions: List<PaymentMethod<PrePayResponse>>,
    selectedPayment: PaymentMethod<PrePayResponse>,
    onOptionSelected: (PaymentMethod<PrePayResponse>) -> Unit,
) {
    val cardShape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
    Row(
        modifier = Modifier
            .selectableGroup()
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        paymentOptions.forEach { option ->
            val selected = selectedPayment.id == option.id
            Box(
                modifier = Modifier
                    .width(132.dp)
                    .clip(cardShape)
                    .selectable(
                        selected = selected,
                        onClick = { onOptionSelected(option) },
                        role = Role.RadioButton,
                    ),
            ) {
                if (option.iconIncludesLabel) {
                    // 品牌徽标按原比例铺满整个按钮, 边框与右上角对勾叠在图片上层
                    Image(
                        painter = painterResource(id = option.getIcon()),
                        contentDescription = option.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(PAY_BADGE_ASPECT_RATIO)
                            .background(Color.White),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(PAY_BADGE_ASPECT_RATIO)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                painter = painterResource(id = option.getIcon()),
                                contentDescription = null,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = option.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = cardShape,
                        ),
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(24.dp)
                            .background(MaterialTheme.colorScheme.onPrimaryContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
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
    priceList: List<PayPrice> = PayPrice.priceEntries,
    selectedPrice: PayPrice = priceList.firstOrNull() ?: PayPrice.WuMaoPrice,
    onPayPriceSelected: (PayPrice) -> Unit,
) {
    val screenWidth = LocalScreenSize.current.width

    val pageWidth = remember(screenWidth) {
        if (screenWidth > 0.dp) {
            (screenWidth - 32.dp) / 3f
        } else {
            100.dp
        }
    }

    if (priceList.isNotEmpty() && pageWidth > 0.dp) {
        key(priceList) {
            AnimatedViewPager(
                modifier = modifier,
                pageSize = pageWidth,
                priceList = priceList,
                selectedPrice = selectedPrice,
                onPayPriceSelected = onPayPriceSelected,
            )
        }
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
