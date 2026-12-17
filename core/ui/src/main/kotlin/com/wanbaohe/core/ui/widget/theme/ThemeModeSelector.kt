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

package com.wanbaohe.core.ui.widget.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.settings.domain.SettingsManager
import com.t8rin.imagetoolbox.core.settings.domain.model.NightMode
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsManager
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import kotlinx.coroutines.launch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDarkMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLightMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettingsSuggest

/**
 * 日夜间模式（暗色 / 亮色 / 跟随系统）——顶栏弹窗、抽屉、显示设置页共用这一份实现。
 *
 * 早先弹窗和设置页各写了一遍，弹窗那份写死了 `height(40.dp)` 又给文字加了
 * 上下各 10dp 内边距，系统字号放大后文字只剩十几 dp 高，字形被压扁截断，
 * 和设置页那一行对不上。现在统一：
 * - 行高交给 [GlassSegmentedButtonRow] 自带的 `defaultMinSize(minHeight = 40.dp)`，
 *   字号多大行就多高，不再把人挤扁；
 * - 分组标题颜色与其它设置分组一致（`onSurfaceVariant`）；
 * - 形状走组件默认，和「启动入口」「排版方式」保持同一套圆角。
 */
@Composable
fun ThemeModeSelector(
    modifier: Modifier = Modifier,
    settingsManager: SettingsManager = LocalSettingsManager.current,
) {
    val scope = rememberCoroutineScope()
    val settingsState by settingsManager.settingsState.collectAsStateWithLifecycle()
    val nightMode = settingsState.nightMode

    val options = listOf(
        Triple(
            stringResource(com.t8rin.imagetoolbox.core.resources.R.string.dark),
            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDarkMode,
            NightMode.Dark
        ),
        Triple(
            stringResource(com.t8rin.imagetoolbox.core.resources.R.string.light),
            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLightMode,
            NightMode.Light
        ),
        Triple(
            stringResource(com.t8rin.imagetoolbox.core.resources.R.string.system),
            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettingsSuggest,
            NightMode.System
        ),
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDarkMode,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.profile_item_day_night_mode),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        GlassSegmentedButtonRow(
            options = options,
            // 选中态由 nightMode 派生,切换主题预设改写 NIGHT_MODE 后能即时联动
            selectedOption = options.firstOrNull { it.third == nightMode } ?: options.last(),
            onOptionSelected = { triple ->
                if (triple.third != nightMode) {
                    scope.launch {
                        settingsManager.setNightMode(triple.third)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { option ->
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = option.second,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = option.first,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        )
    }
}
