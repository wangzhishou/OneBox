/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.productranking.presentation

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R as OneBoxRes
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShoppingCart
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTrendingUp
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.productranking.domain.model.ProductLink
import com.wanbaohe.productranking.domain.model.ProductRankingTab
import com.wanbaohe.productranking.presentation.components.ProductRankingPane
import com.wanbaohe.productranking.presentation.screenLogic.ProductRankingComponent

@Composable
fun ProductRankingContent(
    component: ProductRankingComponent,
) {
    val context = LocalContext.current
    val activeTab = component.activeTab
    val featuredLabel = stringResource(OneBoxRes.string.product_ranking_featured)
    val todayLabel = stringResource(OneBoxRes.string.product_ranking_today)
    val navItems = remember(featuredLabel, todayLabel) {
        listOf(
            BottomNavItem(
                id = ProductRankingTab.FEATURED.name,
                label = featuredLabel,
                icon = CoreIcons.Outlined.LineShoppingCart,
            ),
            BottomNavItem(
                id = ProductRankingTab.TODAY.name,
                label = todayLabel,
                icon = CoreIcons.Outlined.LineTrendingUp,
            ),
        )
    }
    LaunchedEffect(activeTab) {
        component.loadInitial(activeTab)
    }
    val searchFieldState = remember(activeTab) {
        TextFieldState(initialText = component.state(activeTab).keyword)
    }
    LaunchedEffect(activeTab) {
        val keyword = component.state(activeTab).keyword
        searchFieldState.edit { replace(0, length, keyword) }
    }
    val keyboardController = LocalSoftwareKeyboardController.current
    BaseScreen(
        modifier = Modifier.fillMaxSize(),
        title = stringResource(OneBoxRes.string.product_ranking),
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        actions = {
            GlassIconButton(onClick = { component.loadInitial(activeTab, forceRefresh = true) }) {
                Icon(
                    imageVector = CoreIcons.Outlined.Refresh,
                    contentDescription = stringResource(CoreRes.string.refresh),
                )
            }
        },
        bottomBar = {
            BottomNavigationBar(
                items = navItems,
                selectedItemId = activeTab.name,
                onItemClick = { item ->
                    component.selectTab(ProductRankingTab.valueOf(item.id))
                },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        GlassOutlinedTextField(
            state = searchFieldState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            placeholder = {
                Text(text = stringResource(OneBoxRes.string.product_ranking_search_hint))
            },
            leadingIcon = {
                IconButton(
                    onClick = {
                        component.search(activeTab, searchFieldState.text.toString())
                        keyboardController?.hide()
                    },
                ) {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineSearch,
                        contentDescription = stringResource(OneBoxRes.string.search),
                    )
                }
            },
            trailingIcon = {
                if (searchFieldState.text.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            searchFieldState.clearText()
                            component.search(activeTab, "")
                            keyboardController?.hide()
                        },
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineClose,
                            contentDescription = stringResource(OneBoxRes.string.clear),
                        )
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onKeyboardAction = {
                component.search(activeTab, searchFieldState.text.toString())
                keyboardController?.hide()
            },
            lineLimits = TextFieldLineLimits.SingleLine,
        )
        ProductRankingPane(
            tab = activeTab,
            state = component.state(activeTab),
            openingProductId = component.openingProductId,
            onRefresh = { component.loadInitial(activeTab, forceRefresh = true) },
            onLoadMore = { component.loadNextPage(activeTab) },
            onProductClick = { product ->
                component.openProduct(product) { link ->
                    if (!openProductLink(context, link)) {
                        AppToastHost.showFailureToast(OneBoxRes.string.product_ranking_open_failed)
                    }
                }
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
    }
}

private fun openProductLink(context: Context, link: ProductLink): Boolean {
    val deepLink = link.deepLink.trim().toUri()
    val deepLinkScheme = deepLink.scheme?.lowercase()
    if (deepLinkScheme != null && deepLinkScheme in link.provider.deepLinkSchemes &&
        context.openUri(deepLink.toString())
    ) {
        return true
    }
    val shareLink = link.shareLink.trim().toUri()
    if (!shareLink.scheme.equals("https", ignoreCase = true) || shareLink.host.isNullOrBlank()) {
        return false
    }
    return context.openUri(shareLink.toString())
}

private fun Context.openUri(uri: String): Boolean = runCatching {
    startActivity(
        Intent(Intent.ACTION_VIEW, uri.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    )
}.isSuccess
