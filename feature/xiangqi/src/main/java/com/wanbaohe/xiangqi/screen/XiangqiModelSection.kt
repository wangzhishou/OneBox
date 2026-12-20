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

package com.wanbaohe.xiangqi.screen

import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.shifenmiao.common.localmodel.BoardGameModelItem
import com.shifenmiao.common.localmodel.BoardGameModelCatalog
import com.wanbaohe.boardgame.engine.BoardEngines
import com.shifenmiao.common.localmodel.BoardGameModelSection
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownloadForOffline
import com.wanbaohe.boardgame.ui.accentTextButtonColors
import com.wanbaohe.boardgame.ui.dangerTextButtonColors
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.xiangqi.R
import com.wanbaohe.xiangqi.data.local.LocalXiangqiEngine
import com.wanbaohe.boardgame.engine.EngineWeights
import com.wanbaohe.xiangqi.data.local.XiangqiEngineWeights
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Module
@InstallIn(SingletonComponent::class)
interface XiangqiModelModule {
    @Binds
    fun bindModelSection(section: XiangqiModelSection): BoardGameModelCatalog
}

class XiangqiModelSection @Inject constructor(
    private val engine: LocalXiangqiEngine,
    private val weights: XiangqiEngineWeights,
    local: dagger.Lazy<BoardEngines>,
) : BoardGameModelCatalog {
    fun isPackaged() = engine.isPackaged()

    override val sections: List<BoardGameModelSection> by lazy {
        val engines = local.get()
        listOf(
            Section(R.string.xiangqi_library_title, "Fairy-Stockfish", weights, engine::isPackaged),
            section(CoreR.string.weiqi_title, engines.kataGo),
            section(CoreR.string.gomoku_title, engines.rapfi),
            section(CoreR.string.chess_title, engines.stockfish),
        )
    }

    private fun section(title: Int, model: BoardEngines.Engine) =
        Section(title, model.title, model.weights) { model.executable.isFile }

    private inner class Section(
        val title: Int, override val key: String, val data: EngineWeights, val packaged: () -> Boolean,
    ) : BoardGameModelSection {
        override val installed = flow<Boolean?> {
            if (packaged()) data.state.collect { emit(it is EngineWeights.InstallState.Installed) }
            else emit(null)
        }.distinctUntilChanged().flowOn(engine.ioDispatcher)

        @Composable
        override fun Content(item: @Composable (BoardGameModelItem) -> Unit) {
            EngineCard(title, data, key, item)
        }
    }

    @Composable
    internal fun EngineCard(
        @androidx.annotation.StringRes titleRes: Int,
        data: EngineWeights = weights,
        name: String = "Fairy-Stockfish",
        item: (@Composable (BoardGameModelItem) -> Unit)? = null,
    ) {
        val scope = rememberCoroutineScope()
        val packaged by produceState<Boolean?>(null, engine) {
            value = item != null || withContext(engine.ioDispatcher) { isPackaged() }
        }
        val localEngineState by data.state.collectAsState()
        var confirmingEngineDelete by remember { mutableStateOf(false) }

        EnhancedAlertDialog(
            visible = confirmingEngineDelete,
            onDismissRequest = { confirmingEngineDelete = false },
            title = { Text(text = stringResource(R.string.xiangqi_local_engine_delete_confirm_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.xiangqi_local_engine_delete_confirm_message,
                        formatEngineSize(data.bytes),
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingEngineDelete = false
                        scope.launch(engine.ioDispatcher) {
                            if (data === weights) engine.release()
                            data.deleteWeights()
                        }
                    },
                    colors = dangerTextButtonColors(),
                ) {
                    Text(text = stringResource(CoreR.string.button_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingEngineDelete = false }, colors = accentTextButtonColors()) {
                    Text(text = stringResource(CoreR.string.button_cancel))
                }
            },
        )

        if (packaged == null) return
        val download: () -> Unit = { scope.launch(engine.ioDispatcher) { data.startDownload() } }
        val cancel: () -> Unit = { scope.launch(engine.ioDispatcher) { data.cancelDownload() } }
        val delete = { confirmingEngineDelete = true }
        if (item != null) {
            val downloading = localEngineState as? EngineWeights.InstallState.Downloading
            item(
                BoardGameModelItem(
                    title = stringResource(titleRes),
                    badge = stringResource(R.string.xiangqi_ai_source_local_engine),
                    description = stringResource(R.string.xiangqi_ai_source_local_engine_desc, name),
                    size = formatEngineSize(data.bytes),
                    progress = downloading?.let {
                        (it.downloaded.toFloat() / it.total.coerceAtLeast(1L)).coerceIn(0f, 1f)
                    },
                    onDownload = download,
                    onCancel = cancel,
                    onDelete = delete,
                )
            )
            return
        }
        SettingsSection(
            title = stringResource(titleRes),
            subtitle = stringResource(R.string.xiangqi_settings_local_engine_subtitle),
            icon = { Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDownloadForOffline, contentDescription = null) },
        ) {
            LocalEngineRow(
                packaged = packaged == true,
                state = localEngineState,
                onDownload = download,
                onCancel = cancel,
                onDelete = delete,
            )
        }
    }
}
