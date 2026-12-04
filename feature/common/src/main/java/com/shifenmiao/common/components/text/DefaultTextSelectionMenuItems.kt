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

package com.shifenmiao.common.components.text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import com.shifenmiao.base.provider.LocalDataDraftHelper
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.core.R
import com.shifenmiao.model.ListItemType
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.NoteAdd
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.navigation.Screen
import kotlinx.coroutines.launch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare

/**
 * 选中文字后的标准四项动作:复制、分享、图片、笔记。
 * AI 聊天、AI 互聊、博客详情、笔记详情共用同一套全局工具条。
 * 标签尽量复用已有全语言译文(copy / share_url / button_export_image)，
 * 只有「笔记」没有合适的短词，单独补了 key 并做全语言本地化。
 *
 * [includeSearch] 打开后追加「搜索」(见 [searchTextSelectionMenuItem])。默认关闭，
 * 让不需要搜索的页面保持原有四项；需要时显式传 true。
 */
@Composable
fun defaultTextSelectionMenuItems(
    appComponent: AppComponent,
    onNavigate: (Screen) -> Unit,
    includeSearch: Boolean = false,
): List<TextSelectionMenuItem> {
    val dataDraftHelper = LocalDataDraftHelper.current
    val scope = rememberCoroutineScope()

    return buildList {
        add(
            TextSelectionMenuItem(
                key = "copy",
                label = stringResource(R.string.copy),
                icon = Icons.Outlined.ContentCopy,
                onSelected = { text -> Clipboard.copy(text) },
            )
        )
        add(
            TextSelectionMenuItem(
                key = "share",
                label = stringResource(R.string.share_url),
                icon = Icons.Outlined.LineShare,
                onSelected = { text -> appComponent.shareText(text) },
            )
        )
        add(
            TextSelectionMenuItem(
                key = "image",
                label = stringResource(R.string.button_export_image),
                icon = Icons.Outlined.LineImage,
                onSelected = { text ->
                    onNavigate(Screen.TextCard(initialText = text))
                },
            )
        )
        add(
            TextSelectionMenuItem(
                key = "note",
                label = stringResource(R.string.text_selection_action_note),
                icon = Icons.Outlined.NoteAdd,
                onSelected = { text ->
                    scope.launch {
                        val draftId = dataDraftHelper.createDraft(
                            draftType = ListItemType.NOTE.id,
                            data = text,
                        )
                        onNavigate(Screen.CreateNote(draftId = draftId))
                    }
                },
            )
        )
        if (includeSearch) add(searchTextSelectionMenuItem(onNavigate = onNavigate))
    }
}

/**
 * 「搜索」:把选中的文字交给应用内浏览器，按用户在浏览器设置里选的搜索引擎搜。
 *
 * 走 [Screen.WebBrowser] 的 `searchQuery` 而不是把文字塞进 `url`：选中内容里带点又没空格
 * （如 `feature/online.core`）会被地址栏的「含点即域名」规则误判成网址。
 */
@Composable
fun searchTextSelectionMenuItem(
    onNavigate: (Screen) -> Unit,
): TextSelectionMenuItem = TextSelectionMenuItem(
    key = "search",
    label = stringResource(R.string.search),
    icon = Icons.Outlined.LineSearch,
    onSelected = { text -> onNavigate(Screen.WebBrowser(searchQuery = text)) },
)
