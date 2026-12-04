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

package com.wanbaohe.profile.settingItem

import android.app.LocaleManager
import android.content.Context
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.storage.AppSharedStorage
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.Close
import com.t8rin.imagetoolbox.core.resources.icons.Language
import com.wanbaohe.core.ui.utils.helper.ContextUtils.getCurrentLocaleString
import com.wanbaohe.core.ui.utils.helper.ContextUtils.getLanguages
import com.wanbaohe.core.ui.utils.helper.ContextUtils.getSystemLocaleNativeName
import com.wanbaohe.core.ui.widget.enhanced.EnhancedBottomSheetDefaults
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.enhanced.EnhancedRadioButton
import com.wanbaohe.core.ui.widget.enhanced.enhancedVerticalScroll
import com.wanbaohe.core.ui.widget.glass.coloredGlass
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.preferences.PreferenceItemOverload
import com.wanbaohe.core.ui.widget.text.AutoSizeText
import com.wanbaohe.core.ui.widget.text.TitleItem
import com.t8rin.imagetoolbox.core.utils.LocaleSwitchWatcher
import java.util.Locale
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo

/**
 * 应用内语言选择底部弹窗（语言设置的唯一入口）。
 * 顶部带"切换后将重启"提醒横幅；选择语言后由 LocaleSwitchWatcher 冷重启进程，
 * 整体切换到该语言的 Room 分库与 MMKV 缓存。
 */
@Composable
fun ChangeLanguageSheet(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    // "切换语言后将重启"提醒是否已被勾选不再提醒（全局偏好，不随语言隔离）
    var noticeDismissed by remember { mutableStateOf(AppSharedStorage.loadLanguageSwitchNoticeDismissed()) }

    EnhancedModalBottomSheet(
        onDismiss = {
            if (!it) onDismiss()
        },
        title = stringResource(R.string.language),
        sheetContent = {
            // 国内渠道只保留「跟随系统/简体中文」: 国内包 localeFilters 虽仅 zh-rCN,
            // 但生成的 locale_config 会并入各 feature 模块资源里的全部 16 种语言,
            // 不过滤的话面板会把用户带向国内后端没有内容的语言界面(空首页)
            val entries = remember {
                context.getLanguages().let { all ->
                    if (FlavorType.fromName().isOverseas) {
                        all
                    } else {
                        all.filterKeys { it.isBlank() || it.equals("zh-CN", ignoreCase = true) }
                    }
                }
            }
            val selected = remember { context.getCurrentLocaleString() }
            // 每行标题已经是该语言的自称（不随应用语言翻译）；
            // 只有「跟随系统」行需要副标题，显示系统当前语言自己的写法
            val systemLanguageName = remember { context.getSystemLocaleNativeName() }
            // 列表直接铺到操作栏上沿：操作栏自带 16dp 内边距，滚动内容自带 12dp 内边距，
            // 滚动区不再预留额外空白（此前 64dp 会在列表与 Close 按钮之间留出一大条空档）。
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .enhancedVerticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                // 重启提醒横幅：切换语言会冷重启进程（数据源按语言隔离），
                // 进 sheet 即提醒；点关闭按钮后永久不再提示
                if (!noticeDismissed) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .coloredGlass(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.large
                            )
                            .padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineInfo,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = stringResource(R.string.language_switch_restart_message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        EnhancedIconButton(
                            onClick = {
                                AppSharedStorage.saveLanguageSwitchNoticeDismissed(true)
                                noticeDismissed = true
                            },
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineClose,
                                contentDescription = stringResource(R.string.close)
                            )
                        }
                    }
                }
                entries.entries.forEachIndexed { index, locale ->
                    val isSelected =
                        selected == locale.value || (selected.isEmpty() && index == 0)
                    PreferenceItemOverload(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            // 切换语言后由 LocaleSwitchWatcher 冷重启进程；
                            // 点当前已选中的语言不处理
                            if (!isSelected) {
                                context.setGlobalLocale(
                                    locale.key.takeIf { it.isNotBlank() }
                                        ?.let(Locale::forLanguageTag)
                                )
                            }
                        },
                        resultModifier = Modifier.padding(
                            start = 16.dp,
                            end = 8.dp,
                            top = 8.dp,
                            bottom = 8.dp
                        ),
                        color = animateColorAsState(
                            if (isSelected) MaterialTheme
                                .colorScheme
                                .secondaryContainer
                            else EnhancedBottomSheetDefaults.contentContainerColor
                        ).value,
                        shape = ShapeDefaults.byIndex(
                            index = index,
                            size = entries.size
                        ),
                        endIcon = {
                            EnhancedRadioButton(
                                selected = isSelected,
                                onClick = {
                                    if (!isSelected) {
                                        context.setGlobalLocale(
                                            locale.key.takeIf { it.isNotBlank() }
                                                ?.let(Locale::forLanguageTag)
                                        )
                                    }
                                }
                            )
                        },
                        title = locale.value,
                        subtitle = systemLanguageName.takeIf { locale.key.isEmpty() }
                    )
                }
            }
        },
        confirmButton = {
            EnhancedButton(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                onClick = onDismiss
            ) {
                AutoSizeText(stringResource(R.string.close))
            }
        },
        visible = visible
    )
}

@Suppress("DEPRECATION")
private fun Context.setGlobalLocale(locale: Locale?) {
    // 显式选择(含"跟随系统")即落标记: 英文兜底只对从未选择过的用户生效,
    // 避免"跟随系统"+非中文系统的用户每次冷启动被强制成英文
    AppSharedStorage.saveLanguageUserChosen(true)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getSystemService(LocaleManager::class.java).applicationLocales =
            locale?.let {
                LocaleList.forLanguageTags(it.toLanguageTag())
            } ?: LocaleList.getEmptyLocaleList()
    } else {
        val newLocale = locale ?: Resources.getSystem().configuration.locales[0]
        Locale.setDefault(newLocale)

        val configuration = resources.configuration
        configuration.setLocale(newLocale)

        resources.updateConfiguration(
            configuration,
            resources.displayMetrics
        )
    }

    AppCompatDelegate.setApplicationLocales(
        locale?.let {
            LocaleListCompat.forLanguageTags(it.toLanguageTag())
        } ?: LocaleListCompat.getEmptyLocaleList()
    )

    // API 33+：语言选择已被 LocaleManager 同步持久化，直接冷重启切到新语言数据源，
    // 不赌 onConfigurationChanged 回调（实测部分设备应用内改语言该回调不触发）。
    // 更低版本选择只在内存里（manifest 关闭了 autoStoreLocales 服务），杀进程会丢，
    // 仍走 LocaleSwitchWatcher 的回调路径兜底。
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val newTag = locale?.toLanguageTag()
            ?: Resources.getSystem().configuration.locales[0]?.toLanguageTag()
        LocaleSwitchWatcher.restartForLocaleSwitch(
            this,
            newTag?.takeIf { it.isNotBlank() } ?: "en-US"
        )
    }
}
