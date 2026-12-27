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

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.channel.ChannelConfig
import com.shifenmiao.base.entrypoint.ChannelConfigEntryPoint
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.BuildConfig
import com.shifenmiao.core.R
import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.interfaces.ads.AdsConsentEntryPoint
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.model.webview.WebViewParams
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.utils.LocaleUtils
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.glass.liquidGlassRegular
import com.wanbaohe.profile.components.AppTextInfo
import com.wanbaohe.profile.ui.AboutGlassCard
import com.wanbaohe.profile.ui.AboutGlassListItem
import com.wanbaohe.profile.ui.AboutSectionTitle
import com.t8rin.imagetoolbox.core.resources.icons.OpenInNew

private fun localizedLegalUrl(url: String): String {
    if (!FlavorType.fromName().isOverseas) return url
    return Uri.parse(url).buildUpon()
        .appendQueryParameter("lang", LocaleUtils.getCurrentLocaleTag())
        .build()
        .toString()
}

@Composable
fun AdditionalInfo(
    showAdditionalInfo: MutableState<Boolean>,
    appComponent: AppComponent,
) {
    if (!showAdditionalInfo.value) return

    val deviceInfo = remember { appComponent.getDeviceInfo() }
    AnimatedVisibility(
        visible = showAdditionalInfo.value,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        SelectionContainer {
            AboutGlassCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(vertical = 12.dp),
                ) {
                    Text(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        text = "VersionName: ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        text = "VersionCode: ${BuildConfig.VERSION_CODE}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        text = "DeviceInfo: ${deviceInfo.toString()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        text = "GitVersion: ${BuildConfig.GitVersion}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        text = "BuildType: ${BuildConfig.BUILD_TYPE}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        text = "Debug: ${BuildConfig.BUILD_TYPE}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (deviceInfo != null) {
                        Text(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            text = "Channel: ${deviceInfo.channel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        text = "Flavor: ${BuildConfig.FLAVOR}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun AboutUsScreen(
    appComponent: AppComponent,
    onGoBack: () -> Unit = {},
    showContactUs: Boolean = false,
) {
    if (showContactUs) {
        ContactUsScreen(appComponent, onGoBack)
    } else {
        AboutUsContainer(appComponent, onGoBack)
    }
}

@Composable
fun AboutUsContainer(
    appComponent: AppComponent,
    onGoBack: () -> Unit = {},
) {
    val context = LocalComponentActivity.current
    val channelConfig: ChannelConfig = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            ChannelConfigEntryPoint::class.java
        ).getChannelConfig()
    }
    val showAdditionalInfo = remember { mutableStateOf(false) }
    val adsConsent = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            AdsConsentEntryPoint::class.java,
        ).adsConsentService()
    }
    val consentAllowed by adsConsent.canRequestAdsFlow.collectAsState()
    var adsPrivacyTick by remember { mutableIntStateOf(0) }
    val showAdsPrivacyEntry = remember(consentAllowed, adsPrivacyTick) {
        adsConsent.isPrivacyOptionsRequired()
    }
    val coroutineScope = rememberCoroutineScope()

    val onNavigate = LocalOnNavigate.current

    BaseScreen(
        title = stringResource(id = R.string.profile_setting_about_us),
        onGoBack = onGoBack,
        supportGlassEffect = true
    ) {
        LazyColumn(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = AppTheme.dimens.pageHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "hero", contentType = "hero") {
                AboutHero(
                    showAdditionalInfo = showAdditionalInfo,
                    onOpenEasterEgg = { onNavigate(Screen.EasterEgg) },
                )
            }
            item(key = "additional_info", contentType = "card") {
                AdditionalInfo(showAdditionalInfo = showAdditionalInfo, appComponent = appComponent)
            }
            item(key = "app_info", contentType = "info") {
                AppTextInfo(modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
            }

            item(key = "about_model", contentType = "card") {
                AboutGlassCard {
                    AboutGlassListItem(
                        headlineText = stringResource(R.string.profile_item_about_model),
                        trailingText = "",
                        trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
                        onClick = { onNavigate(Screen.AboutAIModel) },
                    )
                }
            }

            item(key = "about_header", contentType = "header") {
                AboutSectionTitle(
                    text = stringResource(R.string.profile_group_about),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp),
                )
            }
            item(key = "about_card", contentType = "card") {
                AboutGlassCard {
                    AboutGlassListItem(
                        headlineText = stringResource(R.string.user_agreement),
                        trailingText = "",
                        trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
                        onClick = {
                            onNavigate(
                                Screen.WebView(
                                    WebViewParams(
                                        title = context.getString(R.string.user_agreement),
                                        url = localizedLegalUrl(channelConfig.userAgreementUrl),
                                    ),
                                ),
                            )
                        },
                    )
                    AboutGlassListItem(
                        headlineText = stringResource(R.string.privacy_title),
                        trailingText = "",
                        trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
                        onClick = {
                            onNavigate(
                                Screen.WebView(
                                    WebViewParams(
                                        title = context.getString(R.string.privacy_title),
                                        url = localizedLegalUrl(channelConfig.privacyPolicyUrl),
                                    ),
                                ),
                            )
                        },
                    )
                    // 仅 UMP 要求常驻隐私选项的地区（如 EEA）显示，非适用地区不占位
                    if (showAdsPrivacyEntry) {
                        AboutGlassListItem(
                            headlineText = stringResource(R.string.ads_privacy_options),
                            trailingText = "",
                            trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
                            onClick = {
                                coroutineScope.launch {
                                    adsConsent.showPrivacyOptions(context)
                                    adsPrivacyTick++
                                }
                            },
                        )
                    }
                    // ICP 备案入口仅国内渠道显示,海外渠道无此监管要求
                    if (UrlConstants.SHOW_BEI_AN_ENTRY) {
                            AboutGlassListItem(
                            headlineText = stringResource(R.string.profile_item_beian),
                            trailingText = UrlConstants.BEI_AN_NUMBER,
                            trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.OpenInNew,
                            onClick = {
                                Clipboard.copy(UrlConstants.BEI_AN_NUMBER)
                                onNavigate(
                                    Screen.WebView(
                                        WebViewParams(
                                            title = context.getString(R.string.profile_item_beian),
                                            url = UrlConstants.BEI_AN_QUERY,
                                        ),
                                    ),
                                )
                            },
                        )
                    }
                }
            }

            item(key = "support_header", contentType = "header") {
                AboutSectionTitle(
                    text = stringResource(R.string.profile_group_support),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp),
                )
            }
            item(key = "support_card", contentType = "card") {
                AboutGlassCard {
                    AboutGlassListItem(
                        headlineText = stringResource(R.string.contact_us),
                        trailingText = "",
                        trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
                        onClick = {
                            onNavigate(Screen.AboutUs(showContactUs = true))
                        },
                    )
                    AboutGlassListItem(
                        headlineText = stringResource(R.string.third_party),
                        trailingText = "",
                        trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
                        onClick = { onNavigate(Screen.LibrariesInfo) },
                    )
                }
            }

            item(key = "copyright", contentType = "footer") {
                Text(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth(),
                    text = stringResource(R.string.app_copyright),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item(key = "bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AboutHero(
    showAdditionalInfo: MutableState<Boolean>,
    onOpenEasterEgg: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { showAdditionalInfo.value = !showAdditionalInfo.value })
            },
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .size(100.dp)
                .liquidGlassRegular(
                    shape = ThemeCorners(28.dp),
                    borderWidth = 0.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.logo),
                contentDescription = stringResource(R.string.app_name),
                tint = Color.Unspecified,
                modifier = Modifier.size(72.dp),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmallEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .liquidGlassRegular(
                    shape = ThemeCorners(100.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    borderWidth = 0.dp,
                )
                .pointerInput(onOpenEasterEgg) {
                    detectTapGestures(onLongPress = { onOpenEasterEgg() })
                },
        ) {
            Text(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                text = "V${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}
