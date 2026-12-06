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

package com.wanbaohe.markuplayers.presentation.editor

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.aiImageProcessPointsCost
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.event.AppEventBus
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCompressionControl
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportMetadataPolicy
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.targetDimensions
import com.t8rin.imagetoolbox.core.filters.presentation.model.UiFilter
import com.t8rin.imagetoolbox.core.resources.Icons
import com.wanbaohe.core.ui.utils.helper.ProvideFilterPreview
import com.t8rin.imagetoolbox.core.resources.icons.ArrowBack
import com.t8rin.imagetoolbox.core.utils.fileSize
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.editor.AiStickerGeneration
import com.wanbaohe.core.ui.widget.editor.StickerToolSheet
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.export.ImageExportSection
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.transparencyChecker
import com.wanbaohe.core.ui.widget.preferences.PreferenceRowSwitch
import com.wanbaohe.markuplayers.R
import com.wanbaohe.markuplayers.domain.model.AiGenerationTarget
import com.wanbaohe.markuplayers.domain.model.AiImageOp
import com.wanbaohe.markuplayers.domain.model.LayerType
import com.wanbaohe.markuplayers.domain.model.MarkupLayer
import com.wanbaohe.markuplayers.domain.model.NormalizedRect
import com.wanbaohe.markuplayers.domain.model.ShapeKind
import com.wanbaohe.markuplayers.domain.model.ShapeSpec
import com.wanbaohe.markuplayers.presentation.components.LayersDockPanel
import com.wanbaohe.markuplayers.presentation.components.LayersSheet
import com.wanbaohe.markuplayers.presentation.components.SheetHeader
import com.wanbaohe.markuplayers.presentation.components.TextStylePanel
import com.wanbaohe.markuplayers.presentation.draw.BrushSettingsDialog
import com.wanbaohe.markuplayers.presentation.draw.DrawSessionState
import com.wanbaohe.markuplayers.presentation.export.ExportValidationError
import com.wanbaohe.markuplayers.presentation.export.toImageExportConfig
import com.wanbaohe.markuplayers.presentation.export.withImageExportConfig
import com.wanbaohe.markuplayers.presentation.recipe.RecipeBatchSheet
import com.wanbaohe.markuplayers.presentation.screenLogic.MarkupLayersComponent
import com.wanbaohe.markuplayers.presentation.tools.EditorTool
import com.wanbaohe.markuplayers.presentation.tools.EditorTools
import com.wanbaohe.markuplayers.presentation.tools.adjust.AdjustToolSheet
import com.wanbaohe.markuplayers.presentation.tools.ai.AiToolPanel
import com.wanbaohe.markuplayers.presentation.tools.crop.CropToolScreen
import com.wanbaohe.markuplayers.presentation.tools.effects.EffectsToolSheet
import com.wanbaohe.markuplayers.presentation.tools.filter.FilterPanel
import com.wanbaohe.markuplayers.presentation.tools.mask.EffectMaskSheet
import com.wanbaohe.markuplayers.presentation.tools.mask.MaskToolSheet
import com.wanbaohe.markuplayers.presentation.tools.shape.ShapeToolSheet
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft

/**
 * 主编辑界面(设计稿「图片创作」):基于 BaseScreen,背景槽为画布背景
 * (默认主题 surface 色,可切换纯色;底图自身透明区域由图片下的棋盘格标识),
 * 顶栏(返回/保存/更多菜单) + 画布区(顶部浮动控制条:缩放/撤销/重做/对比原图)
 * + 底部主 Tab 栏与保存按钮。
 *
 * 左侧工具栏与右侧图层面板均为浮动卡片,可垂直拖动;底部「基础工具」Tab
 * 切换左侧工具栏显隐,「图层」Tab 切换浮动图层面板显隐(完整图层 Sheet 由面板内展开)。
 * 更多菜单可进沉浸预览,沉浸下单击画布或返回键退出。
 *
 * 文字与画笔均为画布内模式,不跳全屏页:文字画布上就地编辑(对齐图文卡片,
 * 点选 → 再点进编辑,键盘完成/返回提交),样式走 [TextStylePanel] 非模态底部面板(会话式历史),
 * 画笔进入画布内绘制模式(画布右侧浮动竖条承载模式切换/撤销重做,
 * 画笔参数收进 [BrushSettingsDialog],底部 Tab 栏换成取消/完成操作条);
 * 裁剪是唯一保留的全屏工具页。
 */
@Composable
fun EditorScaffold(
    component: MarkupLayersComponent,
) {
    var showStickerSheet by rememberSaveable { mutableStateOf(false) }
    var showLayersSheet by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showShapeSheet by rememberSaveable { mutableStateOf(false) }
    var showEffectsSheet by rememberSaveable { mutableStateOf(false) }
    var showMaskSheet by rememberSaveable { mutableStateOf(false) }
    var editingEffectMaskIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var filterAppendMode by rememberSaveable { mutableStateOf(false) }
    var showCanvasBackgroundSheet by rememberSaveable { mutableStateOf(false) }
    var showRecipeSheet by rememberSaveable { mutableStateOf(false) }
    // 调色面板:左侧工具栏「调色」入口驱动(已不从底部 Tab 派生)
    var showAdjustSheet by rememberSaveable { mutableStateOf(false) }
    // 文字样式面板:进入文字编辑会话时打开;关闭面板不结束会话(画布上继续就地改字)
    var showTextStyleSheet by rememberSaveable { mutableStateOf(false) }
    // 图像修复框选模式:true 时画布叠加框选层(矩形相对底图归一化),底部换成取消/确认操作条
    var aiRectSelect by rememberSaveable { mutableStateOf(false) }
    var aiRect by remember { mutableStateOf(DEFAULT_AI_RECT) }
    // 文字/形状图层选滤镜的待确认项:图层 id + 待应用滤镜,确认后光栅化为图片图层再应用
    var pendingRasterize by remember { mutableStateOf<RasterizeRequest?>(null) }
    // 底部 Tab 单一工作态:任一时刻至多一个 Tab 高亮(高亮即「当前工作态」)。
    // basic=左侧工具栏、layers=浮动图层面板、filter=滤镜横滚面板、adjust/ai=对应 Sheet;
    // 再点当前 Tab 或 Sheet dismiss 即清除(同时收起对应面板/Sheet)
    var activeBottomTab by rememberSaveable {
        mutableStateOf<String?>(component.initialTab ?: EditorTools.ID_BASIC)
    }
    val wideLayout = LocalConfiguration.current.screenWidthDp >= 840
    val sideBarVisible = activeBottomTab == EditorTools.ID_BASIC
    val layersPanelVisible = wideLayout && activeBottomTab == EditorTools.ID_LAYERS
    val dockPanelVisible = when (activeBottomTab) {
        EditorTools.ID_FILTER,
        EditorTools.ID_AI -> true
        EditorTools.ID_TEXT_STYLE -> showTextStyleSheet && component.editSessionLayerId != null
        EditorTools.ID_LAYERS -> !wideLayout
        else -> false
    }
    // 「下一个新形状」的默认样式,由形状面板维护,关闭面板后保留
    var shapeDefaultSpec by remember { mutableStateOf(ShapeSpec.default(ShapeKind.Rectangle)) }
    val immersiveModeState = rememberImmersiveModeState()

    // 「文字设置」调起:只作用于当前选中的文字图层。
    val openTextStylePanel: () -> Boolean = {
        val target = component.selectedLayer
            ?.takeIf { it.type is LayerType.Text && !it.transform.locked }
        if (target == null) {
            AppToastHost.showToast(message = R.string.markup_select_text_first)
            false
        } else {
            if (component.editSessionLayerId != target.id) {
                component.beginTextEditSession(target.id, inPlaceEdit = false)
            }
            showTextStyleSheet = true
            activeBottomTab = EditorTools.ID_TEXT_STYLE
            true
        }
    }

    val onToolClick: (EditorTool) -> Unit = { tool ->
        when {
            // 底部 Tab 互斥:已是当前 → 清除;否则设为当前(显隐/开关由 activeBottomTab 派生)
            tool.placement == EditorTool.Placement.BottomTab -> {
                val leavingTextStyle = activeBottomTab == EditorTools.ID_TEXT_STYLE && tool.id != EditorTools.ID_TEXT_STYLE
                if (leavingTextStyle && !component.editSessionInPlace && component.editSessionLayerId != null) {
                    component.commitLayerEditSession()
                    component.setActiveTool(null)
                    showTextStyleSheet = false
                }
                when {
                    // 「文字设置」Tab:再点当前 Tab = 提交会话并收起
                    tool.id == EditorTools.ID_TEXT_STYLE -> {
                        if (activeBottomTab == tool.id) {
                            if (!component.editSessionInPlace) {
                                component.commitLayerEditSession()
                                component.setActiveTool(null)
                            }
                            showTextStyleSheet = false
                            activeBottomTab = null
                        } else {
                            openTextStylePanel()
                        }
                    }

                    else -> {
                        activeBottomTab = if (activeBottomTab == tool.id) null else tool.id
                    }
                }
            }

            else -> {
                component.setActiveTool(tool.id)
                when (tool.id) {
                    EditorTools.ID_SELECT -> component.selectLayer(null)
                    // 侧栏「文字」= 纯新增(编辑入口:再点文字就地编辑/底部「文字设置」Tab/顶部 Aa)
                    EditorTools.ID_TEXT -> component.beginTextEditSession()
                    // 画笔为画布内绘制模式:取消图层选中,避免选中框手势与绘制冲突
                    EditorTools.ID_DRAW -> component.selectLayer(null)
                    EditorTools.ID_STICKER -> showStickerSheet = true
                    EditorTools.ID_SHAPE -> showShapeSheet = true
                    EditorTools.ID_MASK -> showMaskSheet = true
                    EditorTools.ID_EFFECTS -> showEffectsSheet = true
                    // 调色已从底部 Tab 移到左侧工具栏
                    EditorTools.ID_ADJUST -> showAdjustSheet = true
                    // AI 生成图片走底部「AI 处理」面板的生成卡,不在侧栏
                    // FullScreen 工具(裁剪)由 activeToolId 驱动,下方直接切换全屏页
                }
            }
        }
    }

    val imageLayerPicker = rememberImagePicker { uri: Uri ->
        component.addLayer(
            MarkupLayer(type = LayerType.Image(imageData = uri))
        )
    }
    val replaceImagePicker = rememberImagePicker { uri: Uri ->
        component.selectedLayerId?.let { id ->
            component.replaceImageLayerAsset(id, uri)
        }
    }

    // 批处理选图:多选相册图片,uri 列表交给 Component 暂存
    val batchImagePicker = rememberImagePicker(
        picker = Picker.Multiple,
        onSuccess = { uris: List<Uri> -> component.setBatchImages(uris) }
    )

    // 画笔画布内绘制模式:会话随模式进出创建/销毁,完成时才落成 Draw 图层
    val isDrawMode = component.activeToolId == EditorTools.ID_DRAW
    val drawSession = remember(isDrawMode) { if (isDrawMode) DrawSessionState() else null }
    // 画笔参数 Dialog 开关,随绘制模式进出复位
    var showBrushSettings by remember(isDrawMode) { mutableStateOf(false) }
    val onDrawConfirm: () -> Unit = {
        drawSession?.let { session ->
            if (session.strokes.isNotEmpty()) {
                component.addLayer(
                    MarkupLayer(type = LayerType.Draw(strokes = session.strokes))
                )
            }
        }
        component.setActiveTool(null)
    }
    val onDrawCancel: () -> Unit = { component.setActiveTool(null) }

    // AI 入口积分不足:拉起全局「积分不足」弹层(免费积分/打赏入口),不再叠加 toast
    val onAiPointsFailure: () -> Unit = {
        AppEventBus.emit(
            MainClickEvent(
                from = MainClickEventFrom.MARKUP_AI,
                type = MainShowType.BUY_COFFEE,
            )
        )
    }

    val startAiOp: (AiImageOp) -> Unit = { op ->
        val cost = aiImageProcessPointsCost()
        ActionUtils.ensureLoginAndCheckPoints(
            source = AI_POINTS_SOURCE,
            point = cost,
            onPointsFailure = onAiPointsFailure,
        ) {
            if (op.needsRect) {
                aiRect = DEFAULT_AI_RECT
                if (component.selectedLayer != null) component.prepareMaskTarget()
                aiRectSelect = true
            } else {
                component.processAiImage(op, pointsCost = cost)
            }
        }
    }

    // 首页快捷任务:等图片加载完再执行,避免处理请求撞上加载中的 isBusy
    LaunchedEffect(component.pendingAiOp, component.hasImage, component.isImageLoading) {
        val op = component.pendingAiOp ?: return@LaunchedEffect
        if (!component.hasImage || component.isImageLoading) return@LaunchedEffect
        component.consumePendingAiOp()
        startAiOp(op)
    }
    LaunchedEffect(component.pendingLocalCutout, component.hasImage, component.isImageLoading) {
        if (!component.pendingLocalCutout || !component.hasImage || component.isImageLoading) return@LaunchedEffect
        component.consumePendingLocalCutout()
        component.processLocalCutout()
    }

    // 框选/绘制模式下返回先取消当前模式;接力模式直接返回发起页,普通编辑保持原逻辑
    val onBack = {
        when {
            aiRectSelect -> aiRectSelect = false
            isDrawMode -> onDrawCancel()
            component.isBackgroundHandoff -> component.onGoBack()
            else -> component.closeProject()
        }
    }

    // 全屏工具页(仅裁剪):覆盖主编辑界面,关闭时由工具页自行 setActiveTool(null)
    val fullScreenTool = component.activeToolId
        ?.let(EditorTools::byId)
        ?.takeIf { it.mode == EditorTool.Mode.FullScreen }
    when (fullScreenTool?.id) {
        EditorTools.ID_CROP -> {
            CropToolScreen(component = component)
            return
        }
    }

    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }
    BaseScreen(
        modifier = Modifier.fillMaxSize().padding(bottom = keyboardBottomPadding),
        title = {
            Column {
                Text(
                    text = component.projectName.ifBlank { stringResource(R.string.markup_editor_title) },
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Text(
                    text = component.taskLabel ?: stringResource(
                        when {
                            component.isProjectSaving -> R.string.studio_project_saving
                            component.projectSaveError != null -> R.string.studio_project_save_failed_title
                            else -> R.string.studio_project_status
                        }
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (component.projectSaveError != null) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        },
        onGoBack = onBack,
        backgroundImage = {
            // 操作台背景:默认透出主题 surface 底色,可切换纯色(画布背景设置)
            when (val bg = component.canvasBackground) {
                CanvasBackground.Default -> Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface)
                )

                is CanvasBackground.Solid -> Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(bg.color))
                )
            }
        },
        navigationIcon = {
            GlassIconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Outlined.LineChevronLeft,
                    contentDescription = stringResource(R.string.markup_back)
                )
            }
        },
        actions = {
            EditorTopBarActions(
                component = component,
                immersiveModeState = immersiveModeState,
                onOpenCanvasBackground = { showCanvasBackgroundSheet = true },
                onOpenEffects = { showEffectsSheet = true },
                onOpenMask = { showMaskSheet = true },
                onOpenBatch = { showRecipeSheet = true }
            )
        },
        // 底部 Tab 栏自带 navigationBarsPadding,避免叠加
        showNavigationBarsPadding = false,
        // 顶栏不跟随全局玻璃效果,保持不透明 surface 底色,避免透出画布背景
        supportGlassEffect = false,
        immersiveModeState = immersiveModeState,
        content = {
            EditorCanvas(
                component = component,
                immersiveModeState = immersiveModeState,
                drawSession = drawSession,
                sideBarVisible = sideBarVisible && !aiRectSelect,
                layersPanelVisible = layersPanelVisible && !aiRectSelect,
                bottomPanelVisible = dockPanelVisible && !aiRectSelect,
                aiRectSelect = aiRectSelect,
                aiRect = aiRect,
                onAiRectChange = { aiRect = it },
                onEditTextLayer = { layerId ->
                    // 再点已选中文字 = 就地编辑(纯面板会话升级为弹键盘)
                    component.beginTextEditSession(layerId, inPlaceEdit = true)
                },
                onToolClick = onToolClick,
                onOpenBrushSettings = { showBrushSettings = true },
                onAddImageLayer = { imageLayerPicker.pickImage() },
                onExpandLayers = { showLayersSheet = true },
                onOpenMask = { showMaskSheet = true },
                onReplaceImageLayer = { replaceImagePicker.pickImage() },
                onOpenTextStyle = { openTextStylePanel() },
                onReopenTextStyle = {
                    showTextStyleSheet = true
                    activeBottomTab = EditorTools.ID_TEXT_STYLE
                },
                textStyleSheetVisible = showTextStyleSheet && activeBottomTab == EditorTools.ID_TEXT_STYLE,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
            AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
                when {
                    // 图像修复框选模式:底部 Tab 栏换成取消/确认操作条
                    aiRectSelect -> {
                        AiRectActionBar(
                            onCancel = { aiRectSelect = false },
                            onConfirm = {
                                component.processAiImage(
                                    op = AiImageOp.Inpainting,
                                    rect = aiRect,
                                    pointsCost = aiImageProcessPointsCost()
                                )
                                aiRectSelect = false
                                aiRect = DEFAULT_AI_RECT
                            }
                        )
                    }

                    drawSession != null -> {
                        // 绘制模式:底部 Tab 栏换成取消/完成操作条,画笔操作由画布右侧浮动竖条承载
                        DrawModeActionBar(
                            onCancel = onDrawCancel,
                            onConfirm = onDrawConfirm
                        )
                    }

                    else -> {
                        EditorBottomBar(
                            component = component,
                            activeBottomTab = activeBottomTab,
                            panelVisible = dockPanelVisible && !component.isComparing,
                            onToolClick = onToolClick,
                            onExportClick = { showExportSheet = true },
                            panelContent = { tabId ->
                                when (tabId) {
                                    EditorTools.ID_FILTER -> FilterPanel(
                                        component = component,
                                        appendMode = filterAppendMode,
                                        onAppendModeChange = { filterAppendMode = it },
                                        onOpenEffects = { showEffectsSheet = true },
                                        onOpenEffectMask = { idx -> editingEffectMaskIndex = idx },
                                        onRequestRasterize = { layerId, filters, append ->
                                            pendingRasterize = RasterizeRequest(layerId, filters, append = append)
                                        },
                                    )

                                    EditorTools.ID_AI -> AiToolPanel(
                                        component = component,
                                        pointsCost = aiImageProcessPointsCost(),
                                        onLocalCutoutClick = {
                                            activeBottomTab = null
                                            component.processLocalCutout()
                                        },
                                        onOpClick = {
                                            activeBottomTab = null
                                            startAiOp(it)
                                        },
                                        onGenerateSubmit = { prompt, edit ->
                                            if (edit && !component.canAiEdit) {
                                                AppToastHost.showFailureToast(R.string.studio_ai_edit_unsupported)
                                                return@AiToolPanel
                                            }
                                            ActionUtils.ensureLoginAndCheckPoints(
                                                source = AI_POINTS_SOURCE,
                                                point = aiImageProcessPointsCost(),
                                                onPointsFailure = onAiPointsFailure,
                                            ) {
                                                component.setAiGenerationTarget(
                                                    if (edit) AiGenerationTarget.SelectedLayer else AiGenerationTarget.NewLayer
                                                )
                                                component.generateImageLayer(prompt)
                                                activeBottomTab = null
                                            }
                                        },
                                    )

                                    EditorTools.ID_TEXT_STYLE -> TextStylePanel(
                                        component = component,
                                        onConfirm = {
                                            component.commitLayerEditSession()
                                            component.setActiveTool(null)
                                            showTextStyleSheet = false
                                            if (activeBottomTab == EditorTools.ID_TEXT_STYLE) {
                                                activeBottomTab = null
                                            }
                                        },
                                        onCancel = {
                                            component.cancelLayerEditSession()
                                            component.setActiveTool(null)
                                            showTextStyleSheet = false
                                            if (activeBottomTab == EditorTools.ID_TEXT_STYLE) {
                                                activeBottomTab = null
                                            }
                                        },
                                    )

                                    EditorTools.ID_LAYERS -> LayersDockPanel(
                                        component = component,
                                        onAddText = {
                                            activeBottomTab = null
                                            component.beginTextEditSession()
                                            component.setActiveTool(EditorTools.ID_TEXT)
                                        },
                                        onAddSticker = {
                                            activeBottomTab = null
                                            showStickerSheet = true
                                        },
                                        onAddImage = {
                                            activeBottomTab = null
                                            imageLayerPicker.pickImage()
                                        },
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    )

    // 贴纸共享弹层:AI 生成贴纸 tab 由宿主注入(登录+积分预检通过后组件生成,
    // 成功落 Sticker 图层并关弹层)
    StickerToolSheet(
        visible = showStickerSheet,
        onDismiss = { showStickerSheet = false },
        onStickerClick = { source ->
            component.addLayer(MarkupLayer(type = LayerType.Sticker(source)))
        },
        aiGeneration = AiStickerGeneration(
            isGenerating = component.isGeneratingSticker,
            pointsCost = aiImageProcessPointsCost(),
            onGenerate = { prompt ->
                ActionUtils.ensureLoginAndCheckPoints(
                    source = AI_POINTS_SOURCE,
                    point = aiImageProcessPointsCost(),
                    onPointsFailure = onAiPointsFailure,
                ) {
                    component.generateSticker(
                        prompt = prompt,
                        onSuccess = { showStickerSheet = false }
                    )
                }
            }
        )
    )

    LayersSheet(
        visible = showLayersSheet,
        component = component,
        onDismiss = { showLayersSheet = false },
        onAddText = {
            showLayersSheet = false
            component.beginTextEditSession()
            component.setActiveTool(EditorTools.ID_TEXT)
        },
        onAddSticker = {
            showLayersSheet = false
            showStickerSheet = true
        },
        onAddImage = {
            showLayersSheet = false
            imageLayerPicker.pickImage()
        }
    )

    ShapeToolSheet(
        visible = showShapeSheet,
        component = component,
        defaultSpec = shapeDefaultSpec,
        onDefaultSpecChange = { shapeDefaultSpec = it },
        onDismiss = { showShapeSheet = false }
    )

    AdjustToolSheet(
        visible = showAdjustSheet,
        component = component,
        // Sheet dismiss(下滑/点外侧)时清工具高亮
        onDismiss = {
            showAdjustSheet = false
            if (component.activeToolId == EditorTools.ID_ADJUST) component.setActiveTool(null)
        }
    )

    EffectsToolSheet(
        visible = showEffectsSheet,
        component = component,
        onDismiss = { showEffectsSheet = false },
        onAddEffect = {
            showEffectsSheet = false
            filterAppendMode = true
            activeBottomTab = EditorTools.ID_FILTER
        },
        onEditEffectMask = { idx ->
            showEffectsSheet = false
            editingEffectMaskIndex = idx
        }
    )
    MaskToolSheet(
        visible = showMaskSheet,
        component = component,
        onDismiss = {
            showMaskSheet = false
            if (component.activeToolId == EditorTools.ID_MASK) component.setActiveTool(null)
        }
    )
    editingEffectMaskIndex?.let { effectIdx ->
        EffectMaskSheet(
            visible = true,
            effectIndex = effectIdx,
            component = component,
            onDismiss = { editingEffectMaskIndex = null }
        )
    }
    ProvideFilterPreview(component.bitmap)



    // 文字/形状图层选滤镜的光栅化确认:确定 = 光栅化为图片图层(可撤销)并应用滤镜;取消 = 零副作用
    EnhancedAlertDialog(
        visible = pendingRasterize != null,
        onDismissRequest = { pendingRasterize = null },
        title = { Text(stringResource(R.string.markup_rasterize_title)) },
        text = { Text(stringResource(R.string.markup_rasterize_message)) },
        dismissButton = {
            CancelButton(
                text = stringResource(R.string.markup_cancel),
                onClick = { pendingRasterize = null }
            )
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.markup_confirm),
                onClick = {
                    val request = pendingRasterize ?: return@ConfirmButton
                    pendingRasterize = null
                    component.rasterizeLayer(request.layerId) {
                        if (request.append) {
                            component.addEffects(request.filters)
                            showEffectsSheet = true
                        } else {
                            request.filters.firstOrNull()?.let { component.selectFilter(it) }
                        }
                    }
                }
            )
        }
    )

    AiResultSheet(component = component)

    CanvasBackgroundSheet(
        visible = showCanvasBackgroundSheet,
        background = component.canvasBackground,
        onBackgroundChange = component::setCanvasBackground,
        onDismiss = { showCanvasBackgroundSheet = false }
    )

    val exportConfig = component.exportSettings.toImageExportConfig(component.saveExif)
    val exportBitmap = component.compositePreviewBitmap ?: component.displayBitmap ?: component.bitmap
    val exportDimensions = component.sourceSize?.let { size ->
        exportConfig.targetDimensions(size.width, size.height)
    }
    val exportValidationError = component.sourceSize.let { size ->
        if (size == null) {
            ExportValidationError.InvalidSourceSize
        } else {
            component.exportSettings.validationError(size.width, size.height)
        }
    }
    val targetSizeMissing = exportConfig.compressionControl ==
        ImageExportCompressionControl.TargetFileSize && exportConfig.maxFileSizeBytes == null
    ImageExportSheet(
        visible = showExportSheet,
        config = exportConfig,
        capabilities = ImageExportCapabilities(
            supportsResize = true,
            supportsTargetFileSize = true,
            supportsBackgroundColor = exportBitmap?.hasAlpha() == true,
            metadataPolicies = listOf(
                ImageExportMetadataPolicy.RemoveAll,
                ImageExportMetadataPolicy.KeepAll,
            ),
        ),
        summary = ImageExportSummary(
            width = exportDimensions?.first,
            height = exportDimensions?.second,
            sourceSizeBytes = component.uri?.fileSize(),
        ),
        estimateBitmap = exportBitmap,
        onConfigChange = { updated ->
            component.updateExportSettings(component.exportSettings.withImageExportConfig(updated))
            val saveExif = updated.metadataPolicy != ImageExportMetadataPolicy.RemoveAll
            if (saveExif != component.saveExif) component.setSaveExif(saveExif)
        },
        onDismiss = { showExportSheet = false },
        onSave = {
            showExportSheet = false
            component.saveBitmap(
                oneTimeSaveLocationUri = null,
                onComplete = component::parseSaveResult,
            )
        },
        onShare = {
            showExportSheet = false
            component.shareBitmap(AppToastHost::showConfetti)
        },
        saveEnabled = exportValidationError == null && !targetSizeMissing && !component.isSaving,
        shareEnabled = exportValidationError == null && !targetSizeMissing && !component.isSaving,
        blockingMessage = when {
            targetSizeMissing -> stringResource(
                com.t8rin.imagetoolbox.core.resources.R.string.image_export_target_size_required
            )
            exportValidationError != null -> stringResource(
                when (exportValidationError) {
                    ExportValidationError.InvalidSourceSize -> R.string.studio_export_invalid_source
                    ExportValidationError.InvalidCustomSize -> R.string.studio_export_invalid_dimensions
                    ExportValidationError.InvalidQuality -> R.string.studio_export_invalid_quality
                    ExportValidationError.UnsupportedFormat -> R.string.studio_export_invalid_format
                    ExportValidationError.TransparentJpegBackground -> R.string.studio_export_opaque_background
                    ExportValidationError.FileSizeTooSmall -> R.string.studio_export_size_too_small
                }
            )
            else -> null
        },
        advancedContent = {
            if (component.canOverwriteOriginal) {
                ImageExportSection(title = null) {
                    PreferenceRowSwitch(
                        title = stringResource(R.string.studio_export_save_copy),
                        subtitle = stringResource(
                            if (component.exportSettings.saveCopy) {
                                R.string.studio_export_save_copy_hint
                            } else {
                                R.string.studio_export_overwrite_warning
                            }
                        ),
                        checked = component.exportSettings.saveCopy,
                        onClick = { saveCopy ->
                            component.updateExportSettings(
                                component.exportSettings.copy(saveCopy = saveCopy)
                            )
                        },
                        drawContainer = false,
                    )
                }
            }
        },
    )

    // 打开导出面板时先触发一次合成预览,体积估算基于含图层的合成图而非裸底图
    LaunchedEffect(showExportSheet) {
        if (showExportSheet) component.prepareExportPreview()
    }

    RecipeBatchSheet(
        visible = showRecipeSheet,
        recipes = component.recipes,
        onDismiss = { showRecipeSheet = false },
        onSaveCurrentRecipe = component::saveRecipeFromCurrent,
        onApplyRecipe = { recipe ->
            component.applyRecipe(recipe)
            showRecipeSheet = false
        },
        onPickBatchImages = { batchImagePicker.pickImage() },
        onRunBatch = component::runBatch,
        onCancelBatch = component::cancelBatch,
        selectedImageCount = component.batchImageCount,
        progress = component.batchProgress,
        report = component.batchReport,
        error = component.recipeError,
        canSaveCurrentRecipe = component.hasImage,
        onDeleteRecipe = component::deleteRecipe
    )

    // 文字编辑:画布就地输入 + 样式底部面板(对齐图文卡片);会话驱动
    val textEditLayerId = component.editSessionLayerId
    LaunchedEffect(textEditLayerId) {
        // 进入就地编辑(再点文字)不自动弹整块样式面板:选中文字后走浮动选区工具条;
        // 完整样式面板由底部「文字设置」Tab 或画布顶部的「Aa」按钮主动打开。
        // 会话结束(提交/取消)时收起面板并清掉 Tab 高亮。
        if (textEditLayerId == null) {
            showTextStyleSheet = false
            if (activeBottomTab == EditorTools.ID_TEXT_STYLE) {
                activeBottomTab = null
            }
        }
    }
    // 就地编辑态返回键 = 提交退出(优先于页面返回,同图文卡片)
    androidx.activity.compose.BackHandler(enabled = textEditLayerId != null) {
        component.commitLayerEditSession()
        component.setActiveTool(null)
        showTextStyleSheet = false
    }


    // 画笔参数 Dialog:即改即生效,取消/确认均只关窗
    drawSession?.let { session ->
        BrushSettingsDialog(
            visible = showBrushSettings,
            session = session,
            onDismiss = { showBrushSettings = false }
        )
    }

}

private data class RasterizeRequest(
    val layerId: String,
    val filters: List<UiFilter<*>>,
    val append: Boolean,
)

@Composable
private fun AiResultSheet(component: MarkupLayersComponent) {
    val result = component.pendingAiResult ?: return
    val enabled = !component.isAiProcessing && !component.isImageLoading
    EnhancedModalBottomSheet(
        visible = true,
        dragHandle = {},
        onDismiss = { component.discardAiResult() },
        sheetContent = {
            SheetHeader(
                title = stringResource(R.string.studio_ai_result_title, result.title),
                onClose = component::discardAiResult
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .navigationBarsPadding().padding(16.dp)
            ) {
                Picture(
                    model = result.imagePath,
                    contentDescription = stringResource(R.string.studio_ai_result_preview),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(280.dp).transparencyChecker()
                )
                Text(
                    text = stringResource(R.string.studio_ai_result_keep_editable),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (result.pointsCost > 0) {
                    Text(
                        text = stringResource(R.string.studio_ai_result_points, result.pointsCost),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (result.replaceBackground || result.targetLayerId != null) {
                    ConfirmButton(
                        text = stringResource(R.string.studio_ai_result_replace),
                        enabled = enabled,
                        onClick = { component.acceptAiResult(asNewLayer = false) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    )
                }
                ConfirmButton(
                    text = stringResource(R.string.studio_ai_result_new_layer),
                    enabled = enabled,
                    onClick = { component.acceptAiResult(asNewLayer = true) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                )
                CancelButton(
                    text = stringResource(R.string.markup_cancel),
                    onClick = component::discardAiResult,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                )
            }
        }
    )
}

/** 框选模式初始矩形:居中 50% 区域 */
private val DEFAULT_AI_RECT = NormalizedRect(0.25f, 0.25f, 0.75f, 0.75f)

/** AI 图像处理登录/积分预检的来源标识 */
private const val AI_POINTS_SOURCE = "markup_ai"
